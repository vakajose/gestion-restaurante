package com.restaurant.app.modules.inventory.internal.replenishment.application;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.CounterPlan;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.CounterStockLevels;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.InitialStockMode;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.PlanLine;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.ProposalCandidate;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.ReplenishmentProposal;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.ReplenishmentRun;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.SourceStock;
import com.restaurant.app.modules.inventory.internal.replenishment.domain.StockSnapshot;
import com.restaurant.app.modules.inventory.internal.warehouse.application.SalesCounters;
import com.restaurant.app.modules.inventory.internal.warehouse.application.StockPlaces;
import com.restaurant.app.modules.inventory.internal.warehouse.application.WarehouseService;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.StoredProduct;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.TransferLine;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.Warehouse;
import com.restaurant.app.modules.inventory.internal.warehouse.domain.WarehouseType;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reposición del mostrador al abrir la jornada (ADR-0045 §4.5). */
@Service
@Transactional
public class ReplenishmentService {

    private static final Duration SALES_WINDOW = Duration.ofDays(30);

    public record Line(ProductDirectory.Product product, PlanLine plan) {}

    public record Counter(UUID counterId, String name, List<Line> lines) {}

    public record Preview(InitialStockMode mode, int summaryThreshold, List<Counter> counters) {}

    /** {@code target} vacío: el producto se puede agregar a la configuración. */
    public record ConfigLine(
        ProductDirectory.Product product, BigDecimal target, BigDecimal onCounter, BigDecimal inStorage
    ) {}

    public record Config(boolean saved, List<ConfigLine> lines) {}

    private final ReplenishmentStore store;
    private final ProductDirectory products;
    private final ReplenishmentSettings settings;
    private final SessionDirectory sessions;
    private final WarehouseService warehouses;
    private final SalesCounters salesCounters;
    private final StockPlaces stock;

    ReplenishmentService(
        ReplenishmentStore store,
        ProductDirectory products,
        ReplenishmentSettings settings,
        SessionDirectory sessions,
        WarehouseService warehouses,
        SalesCounters salesCounters,
        StockPlaces stock
    ) {
        this.store = store;
        this.products = products;
        this.settings = settings;
        this.sessions = sessions;
        this.warehouses = warehouses;
        this.salesCounters = salesCounters;
        this.stock = stock;
    }

    public Preview preview(UUID tenantId, UUID branchId) {
        List<Warehouse> places = activePlaces(tenantId, branchId);
        Map<UUID, ProductDirectory.Product> directory = directory(tenantId);
        Map<UUID, String> names = places.stream().collect(Collectors.toMap(Warehouse::id, Warehouse::name));

        List<Counter> counters = plan(tenantId, branchId, places).stream()
            .map(counter -> new Counter(
                counter.counterId(),
                names.get(counter.counterId()),
                counter.lines().stream()
                    .filter(line -> directory.containsKey(line.itemId()))
                    .map(line -> new Line(directory.get(line.itemId()), line))
                    .sorted(Comparator.comparing(line -> line.product().name(), String.CASE_INSENSITIVE_ORDER))
                    .toList()))
            .toList();
        return new Preview(
            settings.mode(tenantId, branchId), settings.summaryThreshold(tenantId, branchId), counters);
    }

    public Config config(UUID tenantId, UUID counterId) {
        Warehouse counter = counter(tenantId, counterId);
        UUID branchId = counter.branchId();
        Map<UUID, BigDecimal> saved = store.targetsOf(tenantId, counterId);
        Map<UUID, BigDecimal> onCounter = quantities(counter);
        Map<UUID, BigDecimal> inStorage = new LinkedHashMap<>();
        activePlaces(tenantId, branchId).stream()
            .filter(place -> place.type() == WarehouseType.STORAGE)
            .forEach(place -> quantities(place).forEach((item, quantity) ->
                inStorage.merge(item, quantity.max(BigDecimal.ZERO), BigDecimal::add)));

        List<ProductDirectory.Product> all = products.allOf(tenantId);
        Map<UUID, BigDecimal> targets = saved.isEmpty()
            ? proposal(tenantId, branchId, all, onCounter, inStorage)
            : saved;

        return new Config(!saved.isEmpty(), all.stream()
            .map(product -> new ConfigLine(
                product,
                targets.get(product.id()),
                onCounter.getOrDefault(product.id(), BigDecimal.ZERO),
                inStorage.getOrDefault(product.id(), BigDecimal.ZERO)))
            .sorted(Comparator.comparing(line -> line.product().name(), String.CASE_INSENSITIVE_ORDER))
            .toList());
    }

    /** Lo que llegue sin cantidad o en cero sale de la configuración. */
    public void saveConfig(UUID tenantId, UUID counterId, Map<UUID, BigDecimal> targets) {
        Warehouse counter = counter(tenantId, counterId);
        Map<UUID, ProductDirectory.Product> directory = directory(tenantId);
        Map<UUID, BigDecimal> kept = new LinkedHashMap<>();
        targets.forEach((item, target) -> {
            if (!directory.containsKey(item)) {
                throw new EntityNotFoundException("Producto", item);
            }
            if (target != null && target.signum() < 0) {
                throw new ValidationException("La cantidad no puede ser negativa");
            }
            if (target != null && target.signum() > 0) {
                kept.put(item, target);
            }
        });
        store.replaceTargets(tenantId, counter.branchId(), counterId, kept);
    }

    @Transactional(readOnly = true)
    public Optional<ReplenishmentRun> runOf(UUID tenantId, UUID serviceSessionId) {
        return store.runOf(tenantId, serviceSessionId);
    }

    /** Traslada lo que falta; repetirlo en la misma jornada no vuelve a mover. */
    public ReplenishmentRun confirm(UUID tenantId, UUID branchId, UUID serviceSessionId, UUID userId) {
        Optional<ReplenishmentRun> previous = openRun(tenantId, branchId, serviceSessionId);
        if (previous.filter(ReplenishmentRun::isDone).isPresent()) {
            return previous.get();
        }
        int moved = 0;
        BigDecimal units = BigDecimal.ZERO;
        for (CounterPlan counter : plan(tenantId, branchId, activePlaces(tenantId, branchId))) {
            Map<UUID, List<TransferLine>> bySource = new LinkedHashMap<>();
            for (PlanLine line : counter.lines()) {
                line.takes().forEach(take -> bySource
                    .computeIfAbsent(take.sourceId(), source -> new ArrayList<>())
                    .add(new TransferLine(line.itemId(), take.quantity())));
                if (line.toMove().signum() > 0) {
                    moved++;
                    units = units.add(line.toMove());
                }
            }
            bySource.forEach((source, lines) -> {
                UUID requestId = requestId(serviceSessionId, source, counter.counterId());
                warehouses.transfer(tenantId, userId, requestId, source, counter.counterId(), lines,
                    "Reposición al abrir la jornada");
                stock.markAutomatic(tenantId, requestId);
            });
        }
        return record(tenantId, branchId, serviceSessionId, ReplenishmentRun.Status.DONE, userId, moved, units);
    }

    public ReplenishmentRun skip(UUID tenantId, UUID branchId, UUID serviceSessionId, UUID userId) {
        Optional<ReplenishmentRun> previous = openRun(tenantId, branchId, serviceSessionId);
        if (previous.filter(ReplenishmentRun::isDone).isPresent()) {
            return previous.get();
        }
        return record(
            tenantId, branchId, serviceSessionId, ReplenishmentRun.Status.SKIPPED, userId, 0, BigDecimal.ZERO);
    }

    private Optional<ReplenishmentRun> openRun(UUID tenantId, UUID branchId, UUID serviceSessionId) {
        if (!sessions.isOpen(tenantId, branchId, serviceSessionId)) {
            throw new EntityNotFoundException("Jornada abierta", serviceSessionId);
        }
        return store.runOf(tenantId, serviceSessionId);
    }

    private ReplenishmentRun record(
        UUID tenantId, UUID branchId, UUID serviceSessionId, ReplenishmentRun.Status status,
        UUID userId, int moved, BigDecimal units
    ) {
        ReplenishmentRun run = new ReplenishmentRun(
            tenantId, branchId, serviceSessionId, status, userId, Instant.now(Clock.systemUTC()), moved, units);
        store.save(run);
        return run;
    }

    private List<CounterPlan> plan(UUID tenantId, UUID branchId, List<Warehouse> places) {
        UUID salesCounter = salesCounters.salesPointOf(tenantId, branchId);
        List<CounterStockLevels> counters = places.stream()
            .filter(place -> place.type() == WarehouseType.COUNTER)
            .sorted(Comparator.comparing((Warehouse place) -> !place.id().equals(salesCounter))
                .thenComparing(Warehouse::name, String.CASE_INSENSITIVE_ORDER))
            .map(place -> new CounterStockLevels(
                place.id(), quantities(place), store.targetsOf(tenantId, place.id())))
            .toList();
        List<SourceStock> sources = places.stream()
            .filter(place -> place.type() == WarehouseType.STORAGE)
            .map(place -> new SourceStock(place.id(), quantities(place)))
            .toList();
        return settings.mode(tenantId, branchId).plan(new StockSnapshot(salesCounter, counters, sources));
    }

    private Map<UUID, BigDecimal> proposal(
        UUID tenantId, UUID branchId, List<ProductDirectory.Product> all,
        Map<UUID, BigDecimal> onCounter, Map<UUID, BigDecimal> inStorage
    ) {
        Map<UUID, BigDecimal> sold = products.soldSince(tenantId, branchId, Instant.now().minus(SALES_WINDOW));
        return ReplenishmentProposal.of(all.stream()
            .map(product -> new ProposalCandidate(
                product.id(),
                product.name(),
                sold.getOrDefault(product.id(), BigDecimal.ZERO),
                onCounter.getOrDefault(product.id(), BigDecimal.ZERO),
                inStorage.getOrDefault(product.id(), BigDecimal.ZERO)))
            .toList());
    }

    private Warehouse counter(UUID tenantId, UUID counterId) {
        Warehouse counter = warehouses.get(tenantId, counterId);
        if (counter.type() != WarehouseType.COUNTER) {
            throw new BusinessRuleException("La reposición se configura en un mostrador");
        }
        return counter;
    }

    private List<Warehouse> activePlaces(UUID tenantId, UUID branchId) {
        return warehouses.list(tenantId, branchId).stream().filter(Warehouse::active).toList();
    }

    private Map<UUID, ProductDirectory.Product> directory(UUID tenantId) {
        return products.allOf(tenantId).stream()
            .collect(Collectors.toMap(ProductDirectory.Product::id, Function.identity()));
    }

    private Map<UUID, BigDecimal> quantities(Warehouse place) {
        return stock.productsIn(place.tenantId(), place.branchId(), place.id()).stream()
            .collect(Collectors.toMap(StoredProduct::inventoryItemId, StoredProduct::quantity));
    }

    private static UUID requestId(UUID session, UUID source, UUID counter) {
        return UUID.nameUUIDFromBytes(
            ("replenishment:" + session + ":" + source + ":" + counter).getBytes(StandardCharsets.UTF_8));
    }
}

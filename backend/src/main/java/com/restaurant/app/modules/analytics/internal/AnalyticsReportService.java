package com.restaurant.app.modules.analytics.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.analytics.api.AccessReportDto;
import com.restaurant.app.modules.analytics.api.CoachCommissionsReportDto;
import com.restaurant.app.modules.analytics.api.StockReportDto;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.compensation.api.CompensationPublicApi;
import com.restaurant.app.modules.compensation.api.CompensationReportSnapshotDto;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import com.restaurant.app.modules.inventory.api.InventoryLotReportDto;
import com.restaurant.app.modules.inventory.api.InventoryLotStatus;
import com.restaurant.app.modules.inventory.api.InventoryMovementReportDto;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.MovementReason;
import com.restaurant.app.modules.inventory.api.StockBalanceDto;
import com.restaurant.app.modules.subscriptions.api.AccessAnalyticsSnapshotDto;
import com.restaurant.app.modules.subscriptions.api.AccessDecision;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPublicApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class AnalyticsReportService {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";

    private final SubscriptionPublicApi subscriptionPublicApi;
    private final CompensationPublicApi compensationPublicApi;
    private final InventoryPublicApi inventoryPublicApi;
    private final BranchPublicApi branchPublicApi;

    AnalyticsReportService(
        SubscriptionPublicApi subscriptionPublicApi,
        CompensationPublicApi compensationPublicApi,
        InventoryPublicApi inventoryPublicApi,
        BranchPublicApi branchPublicApi
    ) {
        this.subscriptionPublicApi = subscriptionPublicApi;
        this.compensationPublicApi = compensationPublicApi;
        this.inventoryPublicApi = inventoryPublicApi;
        this.branchPublicApi = branchPublicApi;
    }

    @Transactional(readOnly = true)
    public AccessReportDto getAccessReport(UUID branchId, LocalDate from, LocalDate to) {
        return getAccessReport(branchId, from, to, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public AccessReportDto getAccessReport(
        UUID branchId,
        LocalDate from,
        LocalDate to,
        UUID customerId,
        Integer fromHour,
        Integer toHour,
        AccessDecision decision
    ) {
        validateHourRange(fromHour, toHour);
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = resolveBranchId(tenantId, branchId);
        String timezone = resolveBranchTimezone(effectiveBranchId);
        ZoneId zone = toZoneId(timezone);

        LocalDate today = LocalDate.now(zone);
        LocalDate effectiveTo = to != null ? to : today;
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(13);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la fecha final.");
        }

        Instant fromInstant = effectiveFrom.atStartOfDay(zone).toInstant();
        Instant toExclusive = effectiveTo.plusDays(1).atStartOfDay(zone).toInstant();

        AccessAnalyticsSnapshotDto snap = subscriptionPublicApi.getAccessAnalytics(
            tenantId, effectiveBranchId, fromInstant, toExclusive, timezone, customerId, fromHour, toHour, decision
        );

        return new AccessReportDto(
            effectiveFrom,
            effectiveTo,
            timezone,
            snap.totalCheckIns(),
            snap.grantedCount(),
            snap.graceCount(),
            snap.deniedCount(),
            snap.offlineCount(),
            snap.uniqueMembers(),
            snap.dailySeries(),
            snap.hourlyDistribution(),
            snap.recentLogs()
        );
    }

    private void validateHourRange(Integer fromHour, Integer toHour) {
        if (fromHour != null && (fromHour < 0 || fromHour > 23)) {
            throw new ValidationException("La hora inicial debe estar entre 0 y 23.");
        }
        if (toHour != null && (toHour < 0 || toHour > 23)) {
            throw new ValidationException("La hora final debe estar entre 0 y 23.");
        }
        if (fromHour != null && toHour != null && fromHour > toHour) {
            throw new ValidationException("La hora inicial no puede ser mayor que la hora final.");
        }
    }

    @Transactional(readOnly = true)
    public CoachCommissionsReportDto getCoachCommissionsReport(
        UUID branchId,
        UUID coachId,
        LocalDate from,
        LocalDate to
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId;
        if (effectiveBranchId != null) {
            branchPublicApi.getBranchById(tenantId, effectiveBranchId);
        }

        ZoneId zone = toZoneId(effectiveBranchId != null ? resolveBranchTimezone(effectiveBranchId) : DEFAULT_TIMEZONE);
        LocalDate today = LocalDate.now(zone);
        LocalDate effectiveTo = to != null ? to : today;
        LocalDate effectiveFrom = from != null ? from : effectiveTo.withDayOfMonth(1);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la fecha final.");
        }

        CompensationReportSnapshotDto snap = compensationPublicApi.getCompensationReport(
            tenantId, effectiveBranchId, effectiveFrom, effectiveTo, coachId
        );

        List<CoachCommissionsReportDto.CoachSummaryRow> byStaff = snap.byStaff().stream()
            .map(row -> new CoachCommissionsReportDto.CoachSummaryRow(
                row.staffMemberId(),
                row.staffMemberName(),
                row.specialty(),
                row.appliedModeLabel(),
                row.batchesCount(),
                row.shiftsCoveredCount(),
                row.hoursWorked(),
                row.validAttendancesCount(),
                snap.totalCalculatedAmount(),
                row.totalAmount(),
                row.pendingAmount().add(row.approvedAmount()),
                row.paidAmount()
            ))
            .toList();

        return new CoachCommissionsReportDto(
            effectiveFrom,
            effectiveTo,
            snap.totalEntries(),
            snap.totalCalculatedAmount(),
            snap.totalFinalAmount(),
            snap.pendingAmount(),
            snap.paidAmount(),
            byStaff,
            snap.batches()
        );
    }

    @Transactional(readOnly = true)
    public StockReportDto getStockReport(UUID branchId, boolean lowStockOnly) {
        return getStockReport(branchId, null, null, lowStockOnly, false);
    }

    @Transactional(readOnly = true)
    public StockReportDto getStockReport(
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        boolean lowStockOnly,
        boolean consolidated
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = consolidated ? null : resolveBranchId(tenantId, branchId);
        if (!consolidated && effectiveBranchId == null) {
            return new StockReportDto(
                null, 0, 0, 0, 0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), List.of(), false, List.of(), List.of()
            );
        }

        List<StockBalanceDto> all = inventoryPublicApi.getStockSummary(
            tenantId, effectiveBranchId, categoryId, itemNature, false, consolidated
        );
        long outOfStock = 0;
        long lowStock = 0;
        long healthy = 0;
        BigDecimal totalValue = BigDecimal.ZERO;

        Map<InventoryItemNature, long[]> natureCounts = new EnumMap<>(InventoryItemNature.class);
        Map<InventoryItemNature, BigDecimal> natureValues = new EnumMap<>(InventoryItemNature.class);
        Map<String, StockReportDto.CategoryValuationSummary> catMap = new LinkedHashMap<>();

        for (StockBalanceDto row : all) {
            BigDecimal qty = row.currentQuantity() != null ? row.currentQuantity() : BigDecimal.ZERO;
            BigDecimal val = row.totalValue() != null ? row.totalValue() : BigDecimal.ZERO;
            totalValue = totalValue.add(val);
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                outOfStock++;
            } else if (row.isLowStock()) {
                lowStock++;
            } else {
                healthy++;
            }

            if (row.itemNature() != null) {
                natureCounts.computeIfAbsent(row.itemNature(), k -> new long[1])[0]++;
                natureValues.merge(row.itemNature(), val, BigDecimal::add);
            }

            String catKey = row.categoryId() != null ? row.categoryId().toString() : "NONE";
            String catName = row.categoryName() != null ? row.categoryName() : "Sin categoría";
            StockReportDto.CategoryValuationSummary prev = catMap.get(catKey);
            if (prev == null) {
                catMap.put(catKey, new StockReportDto.CategoryValuationSummary(row.categoryId(), catName, 1, val));
            } else {
                catMap.put(catKey, new StockReportDto.CategoryValuationSummary(
                    row.categoryId(), catName, prev.itemsCount() + 1, prev.totalValue().add(val)
                ));
            }
        }

        List<StockReportDto.NatureValuationSummary> byNature = new ArrayList<>();
        for (Map.Entry<InventoryItemNature, long[]> e : natureCounts.entrySet()) {
            byNature.add(new StockReportDto.NatureValuationSummary(
                e.getKey(),
                e.getValue()[0],
                natureValues.getOrDefault(e.getKey(), BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
            ));
        }

        List<StockReportDto.CategoryValuationSummary> byCategory = catMap.values().stream()
            .map(c -> new StockReportDto.CategoryValuationSummary(
                c.categoryId(), c.categoryName(), c.itemsCount(), c.totalValue().setScale(2, RoundingMode.HALF_UP)
            ))
            .toList();

        List<StockBalanceDto> filtered = lowStockOnly
            ? all.stream().filter(r -> r.isLowStock() || (r.currentQuantity() != null && r.currentQuantity().compareTo(BigDecimal.ZERO) <= 0)).toList()
            : all;

        return new StockReportDto(
            effectiveBranchId,
            all.size(),
            healthy,
            lowStock,
            outOfStock,
            totalValue.setScale(2, RoundingMode.HALF_UP),
            filtered,
            consolidated,
            byNature,
            byCategory
        );
    }

    @Transactional(readOnly = true)
    public InventoryLotReportDto getInventoryLotsReport(
        UUID branchId,
        UUID categoryId,
        InventoryItemNature itemNature,
        InventoryLotStatus status,
        Integer expiringWithinDays,
        boolean expiredOnly
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = resolveBranchId(tenantId, branchId);
        if (effectiveBranchId == null) {
            return new InventoryLotReportDto(
                null, 0, 0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                List.of()
            );
        }
        return inventoryPublicApi.getInventoryLotsReport(
            tenantId, effectiveBranchId, categoryId, itemNature, status, expiringWithinDays, expiredOnly
        );
    }

    @Transactional(readOnly = true)
    public InventoryMovementReportDto getInventoryMovementsReport(
        UUID branchId,
        LocalDate from,
        LocalDate to,
        UUID categoryId,
        InventoryItemNature itemNature,
        String movementType,
        MovementReason movementReason
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = resolveBranchId(tenantId, branchId);
        String timezone = resolveBranchTimezone(effectiveBranchId);
        ZoneId zone = toZoneId(timezone);

        LocalDate today = LocalDate.now(zone);
        LocalDate effectiveTo = to != null ? to : today;
        LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(29);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la fecha final.");
        }

        Instant fromInstant = effectiveFrom.atStartOfDay(zone).toInstant();
        Instant toExclusive = effectiveTo.plusDays(1).atStartOfDay(zone).toInstant();

        return inventoryPublicApi.getInventoryMovementsReport(
            tenantId, effectiveBranchId, fromInstant, toExclusive, categoryId, itemNature, movementType, movementReason
        );
    }

    private UUID resolveBranchId(UUID tenantId, UUID requestedBranchId) {
        if (requestedBranchId != null) {
            branchPublicApi.getBranchById(tenantId, requestedBranchId);
            return requestedBranchId;
        }
        UUID ctxBranch = TenantContextHolder.getBranchId();
        if (ctxBranch != null) {
            return ctxBranch;
        }
        List<BranchDto> branches = branchPublicApi.getBranchesByTenant(tenantId);
        return branches.isEmpty() ? null : branches.getFirst().id();
    }

    private String resolveBranchTimezone(UUID branchId) {
        if (branchId == null) {
            return DEFAULT_TIMEZONE;
        }
        try {
            String tz = branchPublicApi.getBranchTimezone(branchId);
            return tz != null && !tz.isBlank() ? tz.trim() : DEFAULT_TIMEZONE;
        } catch (Exception _) {
            return DEFAULT_TIMEZONE;
        }
    }

    private ZoneId toZoneId(String timezone) {
        try {
            return ZoneId.of(timezone != null && !timezone.isBlank() ? timezone : DEFAULT_TIMEZONE);
        } catch (Exception _) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }
}

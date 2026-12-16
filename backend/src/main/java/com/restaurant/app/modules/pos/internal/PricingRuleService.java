package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.pos.api.CreatePricingRuleRequest;
import com.restaurant.app.modules.pos.api.EvaluatePricingRequest;
import com.restaurant.app.modules.pos.api.PricingEvaluationResultDto;
import com.restaurant.app.modules.pos.api.PricingRuleConditionsDto;
import com.restaurant.app.modules.pos.api.PricingRuleDto;
import com.restaurant.app.modules.pos.api.UpdatePricingRuleRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class PricingRuleService {

    private static final Logger log = LoggerFactory.getLogger(PricingRuleService.class);
    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    private static final Set<String> VALID_RULE_TYPES = Set.of(
        "PRODUCT_COMBINATION", "QUANTITY_THRESHOLD", "ORDER_SUBTOTAL_THRESHOLD"
    );
    private static final Set<String> VALID_DISCOUNT_TYPES = Set.of(
        "FIXED", "PERCENTAGE", "SPECIAL_PRICE"
    );
    private static final Set<String> VALID_TARGET_SCOPES = Set.of(
        "ORDER", "MATCHED_ITEMS"
    );

    private final PricingRuleRepository pricingRuleRepository;
    private final BranchPublicApi branchPublicApi;
    private final ObjectMapper objectMapper;

    public PricingRuleService(
        PricingRuleRepository pricingRuleRepository,
        BranchPublicApi branchPublicApi
    ) {
        this.pricingRuleRepository = pricingRuleRepository;
        this.branchPublicApi = branchPublicApi;
        this.objectMapper = new ObjectMapper();
    }

    public PricingRuleDto createRule(UUID tenantId, CreatePricingRuleRequest request) {
        validateRuleRequest(request.ruleType(), request.discountType(), request.targetScope(), request.conditionsJson(), request.discountValue());

        PricingRule rule = new PricingRule(
            tenantId,
            request.branchId(),
            request.name().trim(),
            request.description() != null ? request.description().trim() : null,
            request.ruleType().trim().toUpperCase(),
            request.conditionsJson().trim(),
            request.startDate(),
            request.endDate(),
            request.startTime(),
            request.endTime(),
            request.discountType().trim().toUpperCase(),
            request.discountValue(),
            request.targetScope() != null ? request.targetScope().trim().toUpperCase() : "ORDER",
            Boolean.TRUE.equals(request.autoApply()),
            request.isActive() == null || Boolean.TRUE.equals(request.isActive())
        );

        PricingRule saved = pricingRuleRepository.save(rule);
        return toDto(saved);
    }

    public PricingRuleDto updateRule(UUID tenantId, UUID ruleId, UpdatePricingRuleRequest request) {
        validateRuleRequest(request.ruleType(), request.discountType(), request.targetScope(), request.conditionsJson(), request.discountValue());

        PricingRule rule = pricingRuleRepository.findByIdAndTenantIdAndDeletedAtIsNull(ruleId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));

        rule.setBranchId(request.branchId());
        rule.setName(request.name().trim());
        rule.setDescription(request.description() != null ? request.description().trim() : null);
        rule.setRuleType(request.ruleType().trim().toUpperCase());
        rule.setConditionsJson(request.conditionsJson().trim());
        rule.setStartDate(request.startDate());
        rule.setEndDate(request.endDate());
        rule.setStartTime(request.startTime());
        rule.setEndTime(request.endTime());
        rule.setDiscountType(request.discountType().trim().toUpperCase());
        rule.setDiscountValue(request.discountValue());
        rule.setTargetScope(request.targetScope() != null ? request.targetScope().trim().toUpperCase() : "ORDER");
        rule.setAutoApply(Boolean.TRUE.equals(request.autoApply()));
        if (request.isActive() != null) {
            rule.setActive(request.isActive());
        }

        PricingRule updated = pricingRuleRepository.save(rule);
        return toDto(updated);
    }

    @Transactional(readOnly = true)
    public List<PricingRuleDto> getRules(UUID tenantId, UUID branchId) {
        List<PricingRule> rules = pricingRuleRepository.findByTenantIdAndOptionalBranchId(tenantId, branchId);
        return rules.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public PricingRuleDto getRuleById(UUID tenantId, UUID ruleId) {
        return pricingRuleRepository.findByIdAndTenantIdAndDeletedAtIsNull(ruleId, tenantId)
            .map(this::toDto)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateImpact(UUID tenantId, UUID ruleId, LifecycleAction action) {
        PricingRule rule = pricingRuleRepository.findByIdAndTenantIdAndDeletedAtIsNull(ruleId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.PRICING_RULE,
            rule.getId(),
            rule.getName(),
            action
        );
        if (rule.isActive()) {
            String timezone = getBranchTimezone(tenantId, rule.getBranchId());
            if (isRuleActiveNow(rule, Instant.now(), timezone)) {
                acc.addWarning(
                    "Esta regla de precios está vigente y aplicándose actualmente en POS; "
                        + (action == LifecycleAction.DELETE ? "al archivarla" : "al pausarla")
                        + " dejará de aplicarse en nuevos pedidos (los pedidos históricos conservan su snapshot)."
                );
            }
        }
        return acc.build();
    }

    public void deleteRule(UUID tenantId, UUID ruleId) {
        deleteRule(tenantId, ruleId, null);
    }

    public void deleteRule(UUID tenantId, UUID ruleId, UUID actorUserId) {
        PricingRule rule = pricingRuleRepository.findByIdAndTenantIdAndDeletedAtIsNull(ruleId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));
        rule.markDeleted(actorUserId);
        pricingRuleRepository.save(rule);
    }

    public PricingRuleDto toggleActive(UUID tenantId, UUID ruleId) {
        PricingRule rule = pricingRuleRepository.findByIdAndTenantIdAndDeletedAtIsNull(ruleId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));
        rule.setActive(!rule.isActive());
        return toDto(pricingRuleRepository.save(rule));
    }

    public PricingRuleDto updateStatus(UUID tenantId, UUID ruleId, boolean active) {
        PricingRule rule = pricingRuleRepository.findByIdAndTenantIdAndDeletedAtIsNull(ruleId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));
        rule.setActive(active);
        return toDto(pricingRuleRepository.save(rule));
    }

    @Transactional(readOnly = true)
    List<PricingRule> listArchived(UUID tenantId) {
        return pricingRuleRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    public void restoreRule(UUID tenantId, UUID ruleId) {
        PricingRule rule = pricingRuleRepository.findByIdAndTenantId(ruleId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Regla de Precios", ruleId));
        if (!rule.isDeleted()) {
            return;
        }
        rule.restorePaused();
        pricingRuleRepository.save(rule);
    }

    @Transactional(readOnly = true)
    public PricingEvaluationResultDto evaluateRules(UUID tenantId, UUID branchId, EvaluatePricingRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty()) {
            return new PricingEvaluationResultDto(List.of(), BigDecimal.ZERO);
        }

        String timezone = getBranchTimezone(tenantId, branchId);
        Instant now = Instant.now();

        List<PricingRule> activeRules = pricingRuleRepository.findActiveRulesForBranch(tenantId, branchId);
        List<PricingEvaluationResultDto.ApplicableRuleDto> applicable = new ArrayList<>();
        BigDecimal totalDiscount = BigDecimal.ZERO;

        BigDecimal orderSubtotal = request.subtotal() != null
            ? request.subtotal()
            : request.items().stream()
                .map(i -> i.subtotal() != null ? i.subtotal() : i.unitPrice().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        for (PricingRule rule : activeRules) {
            if (!isRuleActiveNow(rule, now, timezone)) {
                continue;
            }

            PricingRuleConditionsDto conditions = parseConditions(rule.getConditionsJson());
            if (conditions == null) {
                continue;
            }

            boolean matches = false;
            List<UUID> matchedDishIds = new ArrayList<>();
            BigDecimal matchedItemsTotal = BigDecimal.ZERO;

            switch (rule.getRuleType()) {
                case "PRODUCT_COMBINATION" -> {
                    Set<UUID> requiredProductIds = new HashSet<>(conditions.productIds());
                    Set<UUID> requiredCategoryIds = new HashSet<>(conditions.categoryIds());

                    Set<UUID> foundProducts = new HashSet<>();
                    Set<UUID> foundCategories = new HashSet<>();

                    for (EvaluatePricingRequest.ItemToEvaluate item : request.items()) {
                        if (item.dishId() != null && requiredProductIds.contains(item.dishId())) {
                            foundProducts.add(item.dishId());
                            matchedDishIds.add(item.dishId());
                            BigDecimal itemSub = item.subtotal() != null ? item.subtotal() : item.unitPrice().multiply(BigDecimal.valueOf(item.quantity()));
                            matchedItemsTotal = matchedItemsTotal.add(itemSub);
                        }
                        if (item.categoryId() != null && requiredCategoryIds.contains(item.categoryId())) {
                            foundCategories.add(item.categoryId());
                            if (item.dishId() != null && !matchedDishIds.contains(item.dishId())) {
                                matchedDishIds.add(item.dishId());
                            }
                            BigDecimal itemSub = item.subtotal() != null ? item.subtotal() : item.unitPrice().multiply(BigDecimal.valueOf(item.quantity()));
                            matchedItemsTotal = matchedItemsTotal.add(itemSub);
                        }
                    }

                    boolean productsSatisfied = requiredProductIds.isEmpty() || foundProducts.containsAll(requiredProductIds);
                    boolean categoriesSatisfied = requiredCategoryIds.isEmpty() || foundCategories.containsAll(requiredCategoryIds);
                    matches = (!requiredProductIds.isEmpty() || !requiredCategoryIds.isEmpty()) && productsSatisfied && categoriesSatisfied;
                }

                case "QUANTITY_THRESHOLD" -> {
                    int minQty = conditions.minQuantity() != null ? conditions.minQuantity() : 1;
                    Set<UUID> targetProducts = new HashSet<>(conditions.productIds());
                    Set<UUID> targetCategories = new HashSet<>(conditions.categoryIds());
                    int totalQty = 0;

                    for (EvaluatePricingRequest.ItemToEvaluate item : request.items()) {
                        boolean qualifies = (targetProducts.isEmpty() && targetCategories.isEmpty())
                            || (item.dishId() != null && targetProducts.contains(item.dishId()))
                            || (item.categoryId() != null && targetCategories.contains(item.categoryId()));

                        if (qualifies) {
                            totalQty += item.quantity();
                            if (item.dishId() != null) {
                                matchedDishIds.add(item.dishId());
                            }
                            BigDecimal itemSub = item.subtotal() != null ? item.subtotal() : item.unitPrice().multiply(BigDecimal.valueOf(item.quantity()));
                            matchedItemsTotal = matchedItemsTotal.add(itemSub);
                        }
                    }
                    matches = totalQty >= minQty;
                }

                case "ORDER_SUBTOTAL_THRESHOLD" -> {
                    BigDecimal minSub = conditions.minSubtotal() != null ? conditions.minSubtotal() : BigDecimal.ZERO;
                    matches = orderSubtotal.compareTo(minSub) >= 0;
                    matchedItemsTotal = orderSubtotal;
                }

                default -> {
                }
            }

            if (matches) {
                BigDecimal baseAmountForDiscount = "MATCHED_ITEMS".equalsIgnoreCase(rule.getTargetScope())
                    ? matchedItemsTotal
                    : orderSubtotal;

                BigDecimal calculatedDiscount = BigDecimal.ZERO;
                if ("PERCENTAGE".equalsIgnoreCase(rule.getDiscountType())) {
                    BigDecimal rate = rule.getDiscountValue().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
                    calculatedDiscount = baseAmountForDiscount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
                } else if ("FIXED".equalsIgnoreCase(rule.getDiscountType())) {
                    calculatedDiscount = rule.getDiscountValue().min(baseAmountForDiscount).setScale(2, RoundingMode.HALF_UP);
                } else if ("SPECIAL_PRICE".equalsIgnoreCase(rule.getDiscountType())) {
                    if (baseAmountForDiscount.compareTo(rule.getDiscountValue()) > 0) {
                        calculatedDiscount = baseAmountForDiscount.subtract(rule.getDiscountValue()).setScale(2, RoundingMode.HALF_UP);
                    }
                }

                String msg = "Regla '" + rule.getName() + "' aplicada (" +
                    (rule.isAutoApply() ? "automática" : "opcional") + "): ahorro sugerido Bs " + calculatedDiscount;

                applicable.add(new PricingEvaluationResultDto.ApplicableRuleDto(
                    rule.getId(),
                    rule.getName(),
                    rule.getRuleType(),
                    rule.getTargetScope(),
                    rule.isAutoApply(),
                    rule.getDiscountType(),
                    rule.getDiscountValue(),
                    calculatedDiscount,
                    msg,
                    matchedDishIds
                ));

                if (rule.isAutoApply()) {
                    totalDiscount = totalDiscount.add(calculatedDiscount);
                }
            }
        }

        totalDiscount = totalDiscount.min(orderSubtotal).setScale(2, RoundingMode.HALF_UP);
        return new PricingEvaluationResultDto(applicable, totalDiscount);
    }

    public boolean isRuleActiveNow(PricingRule rule, Instant instant, String branchTimezone) {
        if (!rule.isActive()) {
            return false;
        }

        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(branchTimezone != null && !branchTimezone.isBlank() ? branchTimezone : DEFAULT_TIMEZONE);
        } catch (Exception e) {
            zoneId = ZoneId.of(DEFAULT_TIMEZONE);
        }

        ZonedDateTime localZdt = (instant != null ? instant : Instant.now()).atZone(zoneId);
        LocalDate localDate = localZdt.toLocalDate();
        LocalTime localTime = localZdt.toLocalTime();

        if (rule.getStartDate() != null && localDate.isBefore(rule.getStartDate())) {
            return false;
        }
        if (rule.getEndDate() != null && localDate.isAfter(rule.getEndDate())) {
            return false;
        }

        if (rule.getStartTime() != null && rule.getEndTime() != null) {
            LocalTime start = rule.getStartTime();
            LocalTime end = rule.getEndTime();
            if (!start.isAfter(end)) {
                if (localTime.isBefore(start) || localTime.isAfter(end)) {
                    return false;
                }
            } else {
                if (localTime.isBefore(start) && localTime.isAfter(end)) {
                    return false;
                }
            }
        }

        return true;
    }

    private PricingRuleConditionsDto parseConditions(String conditionsJson) {
        if (conditionsJson == null || conditionsJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(conditionsJson, PricingRuleConditionsDto.class);
        } catch (Exception e) {
            log.warn("Error parseando conditions_json: {}", conditionsJson, e);
            return null;
        }
    }

    private String getBranchTimezone(UUID tenantId, UUID branchId) {
        if (branchId == null) {
            return DEFAULT_TIMEZONE;
        }
        try {
            return branchPublicApi.getBranchById(tenantId, branchId).timezone();
        } catch (Exception e) {
            return DEFAULT_TIMEZONE;
        }
    }

    private void validateRuleRequest(
        String ruleType,
        String discountType,
        String targetScope,
        String conditionsJson,
        BigDecimal discountValue
    ) {
        if (ruleType == null || !VALID_RULE_TYPES.contains(ruleType.trim().toUpperCase())) {
            throw new ValidationException("Tipo de regla inválido: " + ruleType + ". Valores: " + VALID_RULE_TYPES);
        }
        if (discountType == null || !VALID_DISCOUNT_TYPES.contains(discountType.trim().toUpperCase())) {
            throw new ValidationException("Tipo de descuento inválido: " + discountType + ". Valores: " + VALID_DISCOUNT_TYPES);
        }
        if (targetScope != null && !VALID_TARGET_SCOPES.contains(targetScope.trim().toUpperCase())) {
            throw new ValidationException("Alcance de descuento inválido: " + targetScope + ". Valores: " + VALID_TARGET_SCOPES);
        }
        if (discountValue == null || discountValue.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El valor de descuento no puede ser negativo");
        }
        if (conditionsJson == null || conditionsJson.isBlank()) {
            throw new ValidationException("Las condiciones de la regla son obligatorias en formato JSON");
        }
        try {
            objectMapper.readTree(conditionsJson);
        } catch (Exception e) {
            throw new ValidationException("El campo conditions_json no contiene un JSON válido: " + e.getMessage());
        }
    }

    private PricingRuleDto toDto(PricingRule r) {
        return new PricingRuleDto(
            r.getId(),
            r.getTenantId(),
            r.getBranchId(),
            r.getName(),
            r.getDescription(),
            r.getRuleType(),
            r.getConditionsJson(),
            r.getStartDate(),
            r.getEndDate(),
            r.getStartTime(),
            r.getEndTime(),
            r.getDiscountType(),
            r.getDiscountValue(),
            r.getTargetScope(),
            r.isAutoApply(),
            r.isActive(),
            r.getCreatedAt(),
            r.getVersion()
        );
    }
}

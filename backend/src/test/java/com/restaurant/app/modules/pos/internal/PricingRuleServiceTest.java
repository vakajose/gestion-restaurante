package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.pos.api.CreatePricingRuleRequest;
import com.restaurant.app.modules.pos.api.EvaluatePricingRequest;
import com.restaurant.app.modules.pos.api.PricingEvaluationResultDto;
import com.restaurant.app.modules.pos.api.PricingRuleDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricingRuleServiceTest {

    @Mock
    private PricingRuleRepository pricingRuleRepository;

    @Mock
    private BranchPublicApi branchPublicApi;

    private PricingRuleService pricingRuleService;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        pricingRuleService = new PricingRuleService(pricingRuleRepository, branchPublicApi);
    }

    @Test
    @DisplayName("Creación exitosa de regla de precio condicional con JSON válido")
    void shouldCreatePricingRuleSuccessfully() {
        CreatePricingRuleRequest request = new CreatePricingRuleRequest(
            branchId,
            "Combo Hamburguesa + Bebida",
            "Descuento de 5 Bs al comprar hamburguesa con soda",
            "PRODUCT_COMBINATION",
            "{\"productIds\":[\"" + UUID.randomUUID() + "\",\"" + UUID.randomUUID() + "\"]}",
            LocalDate.now().minusDays(1),
            LocalDate.now().plusDays(10),
            LocalTime.of(12, 0),
            LocalTime.of(15, 0),
            "FIXED",
            new BigDecimal("5.00"),
            "ORDER",
            true,
            true
        );

        when(pricingRuleRepository.save(any(PricingRule.class))).thenAnswer(invocation -> {
            PricingRule r = invocation.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        PricingRuleDto created = pricingRuleService.createRule(tenantId, request);

        assertThat(created).isNotNull();
        assertThat(created.name()).isEqualTo("Combo Hamburguesa + Bebida");
        assertThat(created.ruleType()).isEqualTo("PRODUCT_COMBINATION");
        assertThat(created.discountValue()).isEqualByComparingTo(new BigDecimal("5.00"));
        assertThat(created.autoApply()).isTrue();
        verify(pricingRuleRepository).save(any(PricingRule.class));
    }

    @Test
    @DisplayName("Evaluación de regla PRODUCT_COMBINATION: activa y aplicable genera descuento automático")
    void shouldEvaluateProductCombinationRuleAndApplyDiscount() {
        UUID dish1 = UUID.randomUUID();
        UUID dish2 = UUID.randomUUID();

        PricingRule rule = new PricingRule(
            tenantId,
            branchId,
            "Dúo Promo",
            "10% de descuento en la orden por llevar ambos platos",
            "PRODUCT_COMBINATION",
            "{\"productIds\":[\"" + dish1 + "\",\"" + dish2 + "\"]}",
            LocalDate.now().minusDays(2),
            LocalDate.now().plusDays(5),
            LocalTime.MIN,
            LocalTime.MAX,
            "PERCENTAGE",
            new BigDecimal("10.00"),
            "ORDER",
            true,
            true
        );
        rule.setId(UUID.randomUUID());

        when(branchPublicApi.getBranchById(tenantId, branchId)).thenReturn(
            new BranchDto(branchId, tenantId, "Central", "Direccion", "12345", "America/La_Paz", true, Instant.now())
        );
        when(pricingRuleRepository.findActiveRulesForBranch(tenantId, branchId)).thenReturn(List.of(rule));

        EvaluatePricingRequest request = new EvaluatePricingRequest(
            branchId,
            List.of(
                new EvaluatePricingRequest.ItemToEvaluate(dish1, null, 1, new BigDecimal("40.00"), new BigDecimal("40.00")),
                new EvaluatePricingRequest.ItemToEvaluate(dish2, null, 1, new BigDecimal("60.00"), new BigDecimal("60.00"))
            ),
            new BigDecimal("100.00")
        );

        PricingEvaluationResultDto result = pricingRuleService.evaluateRules(tenantId, branchId, request);

        assertThat(result.applicableRules()).hasSize(1);
        PricingEvaluationResultDto.ApplicableRuleDto app = result.applicableRules().get(0);
        assertThat(app.ruleName()).isEqualTo("Dúo Promo");
        assertThat(app.autoApply()).isTrue();
        assertThat(app.calculatedDiscountAmount()).isEqualByComparingTo(new BigDecimal("10.00"));
        assertThat(result.totalSuggestedDiscount()).isEqualByComparingTo(new BigDecimal("10.00"));
    }

    @Test
    @DisplayName("Evaluación de regla QUANTITY_THRESHOLD no invasiva (autoApply = false): genera sugerencia opcional")
    void shouldEvaluateQuantityThresholdAsOptionalWhenAutoApplyFalse() {
        UUID dishId = UUID.randomUUID();

        PricingRule rule = new PricingRule(
            tenantId,
            branchId,
            "Lleva 3 o más",
            "Descuento fijo de 15 Bs a partir de 3 unidades",
            "QUANTITY_THRESHOLD",
            "{\"productIds\":[\"" + dishId + "\"],\"minQuantity\":3}",
            null,
            null,
            null,
            null,
            "FIXED",
            new BigDecimal("15.00"),
            "ORDER",
            false,
            true
        );
        rule.setId(UUID.randomUUID());

        when(branchPublicApi.getBranchById(tenantId, branchId)).thenReturn(
            new BranchDto(branchId, tenantId, "Central", "Direccion", "12345", "America/La_Paz", true, Instant.now())
        );
        when(pricingRuleRepository.findActiveRulesForBranch(tenantId, branchId)).thenReturn(List.of(rule));

        EvaluatePricingRequest request = new EvaluatePricingRequest(
            branchId,
            List.of(
                new EvaluatePricingRequest.ItemToEvaluate(dishId, null, 4, new BigDecimal("25.00"), new BigDecimal("100.00"))
            ),
            new BigDecimal("100.00")
        );

        PricingEvaluationResultDto result = pricingRuleService.evaluateRules(tenantId, branchId, request);

        assertThat(result.applicableRules()).hasSize(1);
        PricingEvaluationResultDto.ApplicableRuleDto app = result.applicableRules().get(0);
        assertThat(app.autoApply()).isFalse();
        assertThat(app.calculatedDiscountAmount()).isEqualByComparingTo(new BigDecimal("15.00"));
        // Al ser opcional (autoApply = false), el totalDiscount automático permanece en 0 para que el usuario confirme
        assertThat(result.totalSuggestedDiscount()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Validación temporal estricta: regla fuera de rango de horario no debe aplicar (ADR-0006)")
    void shouldRespectTimeWindowsInBranchTimezone() {
        PricingRule rule = new PricingRule(
            tenantId,
            branchId,
            "Almuerzo Ejecutivo",
            "Válido solo de 12:00 a 14:00",
            "ORDER_SUBTOTAL_THRESHOLD",
            "{\"minSubtotal\":50}",
            LocalDate.of(2026, 11, 20),
            LocalDate.of(2026, 11, 20),
            LocalTime.of(12, 0),
            LocalTime.of(14, 0),
            "PERCENTAGE",
            new BigDecimal("10.00"),
            "ORDER",
            true,
            true
        );

        ZoneId zone = ZoneId.of("America/La_Paz");
        // Simular las 18:30 (fuera de ventana)
        Instant evening = ZonedDateTime.of(LocalDate.of(2026, 11, 20), LocalTime.of(18, 30), zone).toInstant();
        assertThat(pricingRuleService.isRuleActiveNow(rule, evening, "America/La_Paz")).isFalse();

        // Simular las 12:45 (dentro de ventana)
        Instant noon = ZonedDateTime.of(LocalDate.of(2026, 11, 20), LocalTime.of(12, 45), zone).toInstant();
        assertThat(pricingRuleService.isRuleActiveNow(rule, noon, "America/La_Paz")).isTrue();
    }
}

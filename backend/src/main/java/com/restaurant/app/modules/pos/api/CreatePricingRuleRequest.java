package com.restaurant.app.modules.pos.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record CreatePricingRuleRequest(
    UUID branchId,
    @NotBlank(message = "El nombre de la regla es obligatorio")
    @Size(max = 120, message = "El nombre no puede superar 120 caracteres")
    String name,
    String description,
    @NotBlank(message = "El tipo de regla es obligatorio")
    String ruleType,
    @NotBlank(message = "Las condiciones JSON son obligatorias")
    String conditionsJson,
    LocalDate startDate,
    LocalDate endDate,
    LocalTime startTime,
    LocalTime endTime,
    @NotBlank(message = "El tipo de descuento es obligatorio")
    String discountType,
    @NotNull(message = "El valor del descuento es obligatorio")
    @PositiveOrZero(message = "El valor del descuento no puede ser negativo")
    BigDecimal discountValue,
    String targetScope,
    Boolean autoApply,
    Boolean isActive
) {
}

package com.restaurant.app.modules.pos.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CreateOrderItemRequest(
    UUID dishId,

    @Min(value = 1, message = "La cantidad debe ser mayor a 0")
    int quantity,

    @NotNull(message = "El precio unitario es obligatorio")
    @DecimalMin(value = "0.0", inclusive = true, message = "El precio unitario no puede ser negativo")
    BigDecimal unitPrice,

    String notes,

    UUID comboId,

    List<UUID> componentDishIds,

    List<@Valid SelectedModifierRequest> selectedModifiers,

    UUID dailyMenuId,

    List<@Valid OrderItemSelectionRequest> selections,

    BigDecimal originalUnitPrice,

    String discountType,

    BigDecimal discountValue,

    BigDecimal discountAmount,

    Boolean priceOverridden,

    UUID appliedRuleId
) {
    public CreateOrderItemRequest {
        componentDishIds = componentDishIds != null ? List.copyOf(componentDishIds) : List.of();
        selectedModifiers = selectedModifiers != null ? List.copyOf(selectedModifiers) : List.of();
        selections = selections != null ? List.copyOf(selections) : List.of();
        discountType = discountType != null ? discountType : "NONE";
        discountValue = discountValue != null ? discountValue : BigDecimal.ZERO;
        discountAmount = discountAmount != null ? discountAmount : BigDecimal.ZERO;
        priceOverridden = Boolean.TRUE.equals(priceOverridden);
    }

    public CreateOrderItemRequest(
        UUID dishId,
        int quantity,
        BigDecimal unitPrice,
        String notes,
        UUID comboId,
        List<UUID> componentDishIds,
        List<SelectedModifierRequest> selectedModifiers,
        UUID dailyMenuId,
        List<OrderItemSelectionRequest> selections
    ) {
        this(dishId, quantity, unitPrice, notes, comboId, componentDishIds, selectedModifiers, dailyMenuId, selections, unitPrice, "NONE", BigDecimal.ZERO, BigDecimal.ZERO, false, null);
    }

    public CreateOrderItemRequest(UUID dishId, int quantity, BigDecimal unitPrice, String notes) {
        this(dishId, quantity, unitPrice, notes, null, List.of(), List.of(), null, List.of());
    }

    public CreateOrderItemRequest(UUID dishId, int quantity, BigDecimal unitPrice, String notes, UUID comboId) {
        this(dishId, quantity, unitPrice, notes, comboId, List.of(), List.of(), null, List.of());
    }

    public CreateOrderItemRequest(UUID dishId, int quantity, BigDecimal unitPrice, String notes, UUID comboId, List<UUID> componentDishIds) {
        this(dishId, quantity, unitPrice, notes, comboId, componentDishIds, List.of(), null, List.of());
    }

    public CreateOrderItemRequest(UUID dishId, int quantity, BigDecimal unitPrice, String notes, UUID comboId, List<UUID> componentDishIds, List<SelectedModifierRequest> selectedModifiers) {
        this(dishId, quantity, unitPrice, notes, comboId, componentDishIds, selectedModifiers, null, List.of());
    }
}

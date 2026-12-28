package com.restaurant.app.modules.compensation.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CreateSettlementBatchRequest(
    @NotNull(message = "La sucursal es obligatoria.")
    UUID branchId,
    @NotNull(message = "El colaborador es obligatorio.")
    UUID staffMemberId,
    @NotNull(message = "La fecha inicial es obligatoria.")
    LocalDate periodFrom,
    @NotNull(message = "La fecha final es obligatoria.")
    LocalDate periodTo,
    UUID disciplineId,
    BigDecimal manualAdjustment,
    String notes,
    Boolean markAsPaid,
    List<@Valid SettlementManualLineRequest> manualLines
) {
    public CreateSettlementBatchRequest {
        manualLines = manualLines != null ? List.copyOf(manualLines) : List.of();
    }

    public CreateSettlementBatchRequest(
        UUID branchId,
        UUID staffMemberId,
        LocalDate periodFrom,
        LocalDate periodTo,
        UUID disciplineId,
        BigDecimal manualAdjustment,
        String notes
    ) {
        this(branchId, staffMemberId, periodFrom, periodTo, disciplineId, manualAdjustment, notes, null, List.of());
    }
}

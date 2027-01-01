package com.restaurant.app.modules.inventory.internal.extraction.infrastructure;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.finance.api.AuthorizationApprovedEvent;
import com.restaurant.app.modules.finance.api.CreateShiftAuthorizationRequest;
import com.restaurant.app.modules.finance.api.ShiftCounterAccess;
import com.restaurant.app.modules.finance.api.ShiftForCounterDto;
import com.restaurant.app.modules.finance.api.ShiftRequestType;
import com.restaurant.app.modules.inventory.internal.extraction.application.ExtractionService;
import com.restaurant.app.modules.inventory.internal.extraction.domain.ExtractionOrder;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Conecta la extracción con el motor de autorizaciones de Caja. */
@Component
class WarehouseExtractionRequestType implements ShiftRequestType {

    static final String TYPE = "WAREHOUSE_EXTRACTION";

    private final ExtractionService extractions;
    /** Diferido: Caja construye sus tipos de solicitud antes de que exista quien los consulta. */
    private final ObjectProvider<ShiftCounterAccess> shifts;

    WarehouseExtractionRequestType(ExtractionService extractions, ObjectProvider<ShiftCounterAccess> shifts) {
        this.extractions = extractions;
        this.shifts = shifts;
    }

    @Override
    public String requestType() {
        return TYPE;
    }

    @Override
    public String label() {
        return "Extracción de almacén";
    }

    @Override
    public Map<String, Object> prepare(UUID tenantId, CreateShiftAuthorizationRequest request) {
        requirePermission();
        if (request.cashShiftId() == null) {
            throw new ValidationException("La extracción se pide desde un turno abierto");
        }
        ShiftForCounterDto shift = shifts.getObject().accessTo(request.cashShiftId());
        if (!"OPEN".equals(shift.status()) || !shift.branchId().equals(request.branchId())) {
            throw new BusinessRuleException("La extracción se pide desde un turno abierto de la sucursal");
        }
        Map<String, Object> data = request.payload() == null ? Map.of() : request.payload();
        return extractions
            .prepare(tenantId, request.branchId(), sourceOf(data), linesOf(data))
            .toData();
    }

    /** Dentro de la transacción de la aprobación: si no hay stock, la aprobación se revierte. */
    @EventListener
    void onApproved(AuthorizationApprovedEvent event) {
        if (!TYPE.equals(event.requestType())) {
            return;
        }
        extractions.execute(
            event.tenantId(),
            event.branchId(),
            ExtractionOrder.fromData(event.payload()),
            event.cashShiftId(),
            shifts.getObject().accessTo(event.cashShiftId()).counterId(),
            event.authorizationId(),
            event.approvedBy());
    }

    private static void requirePermission() {
        boolean allowed = TenantContextHolder.getContext()
            .map(context -> "ADMIN_TENANT".equalsIgnoreCase(context.role())
                || "SUPERADMIN".equalsIgnoreCase(context.role())
                || context.hasPermission(SystemPermissions.INVENTORY_EXTRACTION_REQUEST))
            .orElse(false);
        if (!allowed) {
            throw new UnauthorizedOperationException("No tienes permiso para pedir extracciones del almacén");
        }
    }

    private static UUID sourceOf(Map<String, Object> data) {
        try {
            return UUID.fromString(String.valueOf(data.get("sourceWarehouseId")));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Indica el almacén de origen");
        }
    }

    private static Map<UUID, BigDecimal> linesOf(Map<String, Object> data) {
        Map<UUID, BigDecimal> wanted = new LinkedHashMap<>();
        if (data.get("lines") instanceof List<?> lines) {
            for (Object entry : lines) {
                try {
                    Map<?, ?> line = (Map<?, ?>) entry;
                    wanted.merge(
                        UUID.fromString(String.valueOf(line.get("itemId"))),
                        new BigDecimal(String.valueOf(line.get("quantity"))),
                        BigDecimal::add);
                } catch (ClassCastException | IllegalArgumentException e) {
                    throw new ValidationException("Revisa los productos y sus cantidades");
                }
            }
        }
        return wanted;
    }
}

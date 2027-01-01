package com.restaurant.app.modules.inventory.internal.warehouse.domain;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;

import java.util.UUID;

/**
 * Lugar físico de una sucursal que guarda stock. El mostrador principal es donde venden las cajas:
 * siempre existe y no se puede desactivar.
 */
public final class Warehouse {

    private static final int MAX_NAME = 80;

    private final UUID id;
    private final UUID tenantId;
    private final UUID branchId;
    private final WarehouseType type;
    private final boolean defaultSalesPoint;
    private String name;
    private boolean active;

    public Warehouse(
        UUID id,
        UUID tenantId,
        UUID branchId,
        String name,
        WarehouseType type,
        boolean defaultSalesPoint,
        boolean active
    ) {
        if (type == null) {
            throw new ValidationException("Indica si es un mostrador o un almacén");
        }
        this.id = id;
        this.tenantId = tenantId;
        this.branchId = branchId;
        this.name = validName(name);
        this.type = type;
        this.defaultSalesPoint = defaultSalesPoint;
        this.active = active;
    }

    public static Warehouse create(UUID tenantId, UUID branchId, String name, WarehouseType type) {
        return new Warehouse(null, tenantId, branchId, name, type, false, true);
    }

    public void rename(String newName) {
        this.name = validName(newName);
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate(boolean holdsStock) {
        if (defaultSalesPoint) {
            throw new BusinessRuleException("El mostrador principal no se puede desactivar: desde él se vende");
        }
        if (holdsStock) {
            throw new BusinessRuleException("Traslada el stock de '" + name + "' antes de desactivarlo");
        }
        this.active = false;
    }

    private static String validName(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME) {
            throw new ValidationException("El nombre es obligatorio y no puede superar " + MAX_NAME + " caracteres");
        }
        return trimmed;
    }

    public UUID id() {
        return id;
    }

    public UUID tenantId() {
        return tenantId;
    }

    public UUID branchId() {
        return branchId;
    }

    public String name() {
        return name;
    }

    public WarehouseType type() {
        return type;
    }

    public boolean defaultSalesPoint() {
        return defaultSalesPoint;
    }

    public boolean active() {
        return active;
    }
}

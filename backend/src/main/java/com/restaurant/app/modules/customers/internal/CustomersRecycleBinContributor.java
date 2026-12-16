package com.restaurant.app.modules.customers.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Component
class CustomersRecycleBinContributor implements RecycleBinContributor {

    private static final Set<LifecycleEntityType> SUPPORTED_TYPES = EnumSet.of(LifecycleEntityType.CUSTOMER);

    private final CustomerServiceImpl customerService;

    CustomersRecycleBinContributor(CustomerServiceImpl customerService) {
        this.customerService = customerService;
    }

    @Override
    public RecycleBinModule module() {
        return RecycleBinModule.CUSTOMERS;
    }

    @Override
    public Set<LifecycleEntityType> supportedTypes() {
        return SUPPORTED_TYPES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecycleBinItemDto> listArchived(UUID tenantId, LifecycleEntityType typeFilter, String query) {
        if (typeFilter != null && !SUPPORTED_TYPES.contains(typeFilter)) {
            return List.of();
        }
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        return customerService.listArchived(tenantId).stream()
            .filter(c -> q.isEmpty()
                || (c.getFullName() != null && c.getFullName().toLowerCase(Locale.ROOT).contains(q))
                || (c.getDocumentNumber() != null && c.getDocumentNumber().toLowerCase(Locale.ROOT).contains(q)))
            .map(c -> {
                Optional<String> conflict = customerService.findRestoreConflictReason(tenantId, c.getId());
                return new RecycleBinItemDto(
                    RecycleBinModule.CUSTOMERS,
                    RecycleBinModule.CUSTOMERS.displayName(),
                    LifecycleEntityType.CUSTOMER,
                    "Socio / Cliente",
                    c.getId(),
                    c.getDocumentNumber(),
                    c.getFullName(),
                    c.getPhone() != null ? c.getPhone() : c.getEmail(),
                    c.getDeletedAt(),
                    c.getDeletedBy(),
                    null,
                    conflict.isEmpty(),
                    conflict.orElse(null)
                );
            })
            .toList();
    }

    @Override
    @Transactional
    public void restore(UUID tenantId, UUID actorId, String actorUsername, LifecycleEntityType entityType, UUID entityId) {
        if (entityType != LifecycleEntityType.CUSTOMER) {
            throw new IllegalArgumentException("Tipo no soportado en Papelera de Clientes: " + entityType);
        }
        customerService.restoreCustomer(tenantId, entityId);
    }
}

package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.inventory.api.CreateInventoryPackagingRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemPackagingDto;
import com.restaurant.app.modules.inventory.api.UpdateInventoryPackagingRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
class InventoryItemPackagingService {

    private final InventoryItemRepository itemRepository;
    private final InventoryItemPackagingRepository packagingRepository;

    InventoryItemPackagingService(
        InventoryItemRepository itemRepository,
        InventoryItemPackagingRepository packagingRepository
    ) {
        this.itemRepository = itemRepository;
        this.packagingRepository = packagingRepository;
    }

    @Transactional(readOnly = true)
    public List<InventoryItemPackagingDto> listPackagings(UUID tenantId, UUID itemId) {
        assertItemExists(tenantId, itemId);
        return packagingRepository.findByTenantIdAndInventoryItemIdOrderByNameAsc(tenantId, itemId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    public InventoryItemPackagingDto createPackaging(
        UUID tenantId,
        UUID itemId,
        CreateInventoryPackagingRequest request
    ) {
        assertItemExists(tenantId, itemId);
        if (request == null) {
            throw new ValidationException("Los datos de la presentación son obligatorios");
        }
        String name = truncate(request.name().trim(), 80);
        if (packagingRepository.existsByInventoryItemIdAndNameIgnoreCase(itemId, name)) {
            throw new ResourceConflictException("Ya existe una presentación con el nombre '" + name + "' para este artículo");
        }
        BigDecimal factor = validateFactor(request.factorToBase());
        String barcode = trimToNull(request.barcode(), 80);
        boolean active = request.isActive() != null ? request.isActive() : true;
        if (barcode != null && active) {
            assertBarcodeUnique(tenantId, barcode, null);
        }

        boolean defaultPurchase = Boolean.TRUE.equals(request.isDefaultPurchase());
        if (defaultPurchase) {
            clearDefaultPurchaseFlag(tenantId, itemId);
        }

        InventoryItemPackaging entity = new InventoryItemPackaging(
            tenantId,
            itemId,
            name,
            factor,
            barcode,
            defaultPurchase,
            active
        );
        return toDto(packagingRepository.save(entity));
    }

    public InventoryItemPackagingDto updatePackaging(
        UUID tenantId,
        UUID itemId,
        UUID packagingId,
        UpdateInventoryPackagingRequest request
    ) {
        assertItemExists(tenantId, itemId);
        if (request == null) {
            throw new ValidationException("Los datos de actualización son obligatorios");
        }
        InventoryItemPackaging entity = packagingRepository
            .findByIdAndTenantIdAndInventoryItemId(packagingId, tenantId, itemId)
            .orElseThrow(() -> new EntityNotFoundException("Presentación de inventario", packagingId));

        String name = truncate(request.name().trim(), 80);
        if (packagingRepository.existsByInventoryItemIdAndNameIgnoreCaseAndIdNot(itemId, name, packagingId)) {
            throw new ResourceConflictException("Ya existe otra presentación con el nombre '" + name + "' para este artículo");
        }
        BigDecimal factor = validateFactor(request.factorToBase());
        String barcode = trimToNull(request.barcode(), 80);
        boolean active = request.isActive() != null ? request.isActive() : entity.isActive();
        if (barcode != null && active) {
            assertBarcodeUnique(tenantId, barcode, packagingId);
        }

        boolean defaultPurchase = request.isDefaultPurchase() != null
            ? request.isDefaultPurchase()
            : entity.isDefaultPurchase();
        if (defaultPurchase && !entity.isDefaultPurchase()) {
            clearDefaultPurchaseFlag(tenantId, itemId);
        }

        entity.setName(name);
        entity.setFactorToBase(factor);
        entity.setBarcode(barcode);
        entity.setDefaultPurchase(defaultPurchase);
        entity.setActive(active);
        return toDto(packagingRepository.save(entity));
    }

    public void deletePackaging(UUID tenantId, UUID itemId, UUID packagingId) {
        assertItemExists(tenantId, itemId);
        InventoryItemPackaging entity = packagingRepository
            .findByIdAndTenantIdAndInventoryItemId(packagingId, tenantId, itemId)
            .orElseThrow(() -> new EntityNotFoundException("Presentación de inventario", packagingId));
        packagingRepository.delete(entity);
    }

    private void assertItemExists(UUID tenantId, UUID itemId) {
        itemRepository.findByIdAndTenantId(itemId, tenantId)
            .filter(i -> !i.isDeleted())
            .orElseThrow(() -> new EntityNotFoundException("Ítem de inventario", itemId));
    }

    private void assertBarcodeUnique(UUID tenantId, String barcode, UUID excludePackagingId) {
        if (itemRepository.existsByTenantIdAndBarcodeIgnoreCaseAndDeletedAtIsNull(tenantId, barcode)) {
            throw new ResourceConflictException("El código de barras '" + barcode + "' ya pertenece a otro artículo de inventario");
        }
        boolean packagingCollision = excludePackagingId == null
            ? packagingRepository.existsByTenantIdAndBarcodeIgnoreCaseAndIsActiveTrue(tenantId, barcode)
            : packagingRepository.existsByTenantIdAndBarcodeIgnoreCaseAndIsActiveTrueAndIdNot(tenantId, barcode, excludePackagingId);
        if (packagingCollision) {
            throw new ResourceConflictException("El código de barras '" + barcode + "' ya pertenece a otra presentación activa");
        }
    }

    private void clearDefaultPurchaseFlag(UUID tenantId, UUID itemId) {
        List<InventoryItemPackaging> existing = packagingRepository
            .findByTenantIdAndInventoryItemIdOrderByNameAsc(tenantId, itemId);
        for (InventoryItemPackaging p : existing) {
            if (p.isDefaultPurchase()) {
                p.setDefaultPurchase(false);
                packagingRepository.save(p);
            }
        }
    }

    private BigDecimal validateFactor(BigDecimal factor) {
        if (factor == null || factor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("El factor de conversión debe ser mayor a 0");
        }
        return factor.setScale(4, RoundingMode.HALF_UP);
    }

    private String trimToNull(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return truncate(raw.trim(), maxLen);
    }

    private String truncate(String val, int maxLen) {
        return val.length() > maxLen ? val.substring(0, maxLen) : val;
    }

    private InventoryItemPackagingDto toDto(InventoryItemPackaging p) {
        return new InventoryItemPackagingDto(
            p.getId(),
            p.getTenantId(),
            p.getInventoryItemId(),
            p.getName(),
            p.getFactorToBase(),
            p.getBarcode(),
            p.isDefaultPurchase(),
            p.isActive(),
            p.getCreatedAt(),
            p.getUpdatedAt()
        );
    }
}

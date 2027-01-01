package com.restaurant.app.modules.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface DailyMenuPublicApi {

    DailyMenuDto createMenu(UUID tenantId, CreateDailyMenuRequest request);

    DailyMenuDto updateMenu(UUID tenantId, UUID menuId, CreateDailyMenuRequest request);

    void deleteMenu(UUID tenantId, UUID menuId);

    DailyMenuDto cloneMenu(UUID tenantId, UUID menuId, UUID targetBranchId, String newName);

    default DailyMenuDto duplicateMenu(UUID tenantId, UUID menuId, UUID targetBranchId, String newName) {
        return cloneMenu(tenantId, menuId, targetBranchId, newName);
    }

    List<DailyMenuDto> findMenus(UUID tenantId, UUID branchId, Boolean templateOnly);

    DailyMenuDto getMenuById(UUID menuId);

    DailyMenuDto ensureFullCatalogMenu(UUID tenantId, UUID branchId);

    SuggestedMenuResponse getSuggestedMenuForToday(UUID tenantId, UUID branchId);

    BranchServiceSessionDto configureServiceSession(UUID tenantId, UUID userId, ConfigureServiceSessionRequest request);

    Optional<BranchServiceSessionDto> getActiveServiceSession(UUID tenantId, UUID branchId);

    BranchServiceSessionDto attachCashShiftToServiceSession(
        UUID tenantId,
        UUID branchId,
        UUID cashShiftId,
        UUID menuTemplateId,
        Map<UUID, Integer> customQuotas,
        UUID openedBy,
        boolean allowAutoFullCatalog
    );

    Optional<BranchServiceSessionDto> findServiceSession(UUID tenantId, UUID sessionId);

    BranchServiceSessionDto closeServiceSession(UUID tenantId, UUID sessionId);

    default List<BranchServiceSessionDto> listServiceSessions(UUID tenantId, UUID branchId, int limit) {
        return List.of();
    }

    ShiftMenuDto instantiateTemplateForShift(UUID tenantId, UUID branchId, UUID cashShiftId, UUID menuTemplateId, Map<UUID, Integer> customQuotas, UUID assignedBy);

    Optional<ShiftMenuDto> getShiftMenu(UUID cashShiftId);

    ShiftMenuItemDto adjustQuota(UUID shiftId, UUID itemId, int quantityDelta, String reason, UUID supervisorId);

    void enforceAndDecrementQuota(UUID cashShiftId, UUID dishId, int quantity);

    default void enforceAndDecrementQuota(UUID branchId, UUID cashShiftId, UUID dishId, int quantity) {
        enforceAndDecrementQuota(cashShiftId, dishId, quantity);
    }

    Optional<ShiftMenuItemDto> findShiftMenuItem(UUID cashShiftId, UUID dishId);

    /** Rechaza una venta con cupo que pida más de lo que hay en el mostrador (ADR-0045 §4.2). */
    default void assertWithinCounter(UUID branchId, UUID cashShiftId, UUID dishId, int quantity) {
    }

    default Optional<BigDecimal> findActiveDailyMenuOverridePrice(
        UUID tenantId,
        UUID branchId,
        UUID cashShiftId,
        UUID dishId
    ) {
        return Optional.empty();
    }
}

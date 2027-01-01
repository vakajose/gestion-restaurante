package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DailyMenuServiceUnlimitedQuotaTest {

    private final ShiftMenuItemRepository shiftMenuItemRepository = mock(ShiftMenuItemRepository.class);

    private final DailyMenuServiceImpl service = new DailyMenuServiceImpl(
        mock(DailyMenuRepository.class),
        mock(DishRepository.class),
        mock(ComboRepository.class),
        mock(CategoryRepository.class),
        mock(BranchDishRepository.class),
        mock(ShiftMenuAssignmentRepository.class),
        shiftMenuItemRepository,
        mock(ShiftMenuQuotaAdjustmentRepository.class),
        mock(BranchServiceSessionRepository.class),
        mock(BranchPublicApi.class),
        mock(JdbcClient.class),
        (ObjectProvider<PlatformTransactionManager>) null,
        null
    );

    @Test
    @DisplayName("Ítem ilimitado no falla por contención @Version concurrente ni usa decrementQuota optimista")
    void unlimitedItemSkipsOptimisticVersionLockContention() {
        UUID branchId = UUID.randomUUID();
        UUID cashShiftId = UUID.randomUUID();
        UUID dishId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        Dish dish = new Dish();
        dish.setId(dishId);
        dish.setName("Plato Stress Test");

        ShiftMenuItem item = new ShiftMenuItem(
            new ShiftMenuAssignment(),
            dish,
            CourseType.MAIN,
            0,
            0,
            10,
            new BigDecimal("25.00"),
            false
        );
        item.setId(itemId);
        item.setUnlimited(true);
        item.setVersion(5L);

        when(shiftMenuItemRepository.findByCashShiftIdAndDishId(cashShiftId, dishId)).thenReturn(Optional.of(item));
        when(shiftMenuItemRepository.incrementUnlimitedSoldCount(itemId, 2)).thenReturn(1);
        // Simula versión obsoleta por checkout concurrente previo si equivocadamente llama decrementQuota
        when(shiftMenuItemRepository.decrementQuota(eq(itemId), anyInt(), anyLong())).thenReturn(0);

        assertThatCode(() -> service.enforceAndDecrementQuota(branchId, cashShiftId, dishId, 2))
            .doesNotThrowAnyException();

        verify(shiftMenuItemRepository).incrementUnlimitedSoldCount(itemId, 2);
        verify(shiftMenuItemRepository, never()).decrementQuota(eq(itemId), anyInt(), anyLong());
    }

    @Test
    @DisplayName("Ítem con cupo limitado mantiene decrementQuota optimista y lanza ResourceConflictException en colisión")
    void limitedItemStillEnforcesOptimisticVersionCheck() {
        UUID branchId = UUID.randomUUID();
        UUID cashShiftId = UUID.randomUUID();
        UUID dishId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();

        Dish dish = new Dish();
        dish.setId(dishId);
        dish.setName("Silpancho Limitado");

        ShiftMenuItem item = new ShiftMenuItem(
            new ShiftMenuAssignment(),
            dish,
            CourseType.MAIN,
            10,
            8,
            2,
            new BigDecimal("35.00"),
            false
        );
        item.setId(itemId);
        item.setUnlimited(false);
        item.setVersion(3L);

        when(shiftMenuItemRepository.findByCashShiftIdAndDishId(cashShiftId, dishId)).thenReturn(Optional.of(item));
        when(shiftMenuItemRepository.decrementQuota(itemId, 1, 3L)).thenReturn(0);
        when(shiftMenuItemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> service.enforceAndDecrementQuota(branchId, cashShiftId, dishId, 1))
            .isInstanceOf(ResourceConflictException.class)
            .hasMessageContaining("Conflicto concurrente al decrementar cupo");
    }
}

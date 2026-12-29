package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.BranchOverrideRequest;
import com.restaurant.app.modules.catalog.api.ConfigureServiceSessionRequest;
import com.restaurant.app.modules.catalog.api.CourseType;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DailyMenuPublicApi;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishPriceDto;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.ShiftMenuItemDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Wave1LifecycleLeakTest {

    @Autowired
    private CatalogServiceImpl catalogService;

    @Autowired
    private DailyMenuPublicApi dailyMenuPublicApi;

    @Autowired
    private DishRepository dishRepository;

    @Autowired
    private ShiftMenuItemRepository shiftMenuItemRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    private UUID tenantId;
    private UUID branchId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        Tenant tenant = tenantRepository.save(new Tenant("Wave1 Leak Tenant", "w1-leak-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Principal", "America/La_Paz"));
        branchId = branch.getId();
        userId = UUID.randomUUID();

        TenantContextHolder.set(new TenantContext(tenantId, branchId, userId, "admin_w1", "ADMIN_TENANT"));
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("TASK-1025: DishPriceDto debe distinguir isActive (maestro) de isAvailable (sucursal)")
    void dishPriceDtoShouldDistinguishIsActiveFromBranchAvailability() {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Bebidas", "cup", 1));
        DishDto globalDish = catalogService.createDish(new CreateDishRequest(
            cat.id(), null, "BEB-10", "Jugo Natural", "Naranja", new BigDecimal("12.00"), true, List.of()
        ));

        catalogService.setBranchOverride(globalDish.id(), new BranchOverrideRequest(branchId, false, null));

        List<DishPriceDto> items = catalogService.getCatalogDishesForBranch(tenantId, branchId, true);
        DishPriceDto dto = items.stream()
            .filter(d -> d.dishId().equals(globalDish.id()))
            .findFirst()
            .orElseThrow();

        assertThat(dto.isActive()).isTrue();
        assertThat(dto.isAvailable()).isFalse();
    }

    @Test
    @DisplayName("TASK-1025: Desactivar plato debe sincronizar sesión abierta con menú manual INCLUDE sin reglas")
    void deactivatingDishShouldSyncOpenManualIncludeSession() {
        var cat = catalogService.createCategory(new CreateCategoryRequest("Platos", "utensils", 1));
        DishDto dish1 = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PLA-1", "Pique Macho", "Clásico", new BigDecimal("55.00"), true, List.of()
        ));
        DishDto dish2 = catalogService.createDish(new CreateDishRequest(
            cat.id(), branchId, "PLA-2", "Silpancho", "Con huevo", new BigDecimal("40.00"), true, List.of()
        ));

        DailyMenuDto manualMenu = dailyMenuPublicApi.createMenu(tenantId, new CreateDailyMenuRequest(
            branchId,
            "Menú Almuerzo Manual",
            "Lista INCLUDE sin reglas",
            "MONDAY",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(
                new CreateDailyMenuItemRequest(dish1.id(), CourseType.MAIN, 10, null, false, 1),
                new CreateDailyMenuItemRequest(dish2.id(), CourseType.MAIN, 15, null, false, 2)
            )
        ));

        var session = dailyMenuPublicApi.configureServiceSession(tenantId, userId, new ConfigureServiceSessionRequest(
            branchId,
            "DAILY_MENU",
            manualMenu.id(),
            null,
            List.of(),
            "Sesión manual"
        ));

        // Desactivar dish1
        catalogService.updateDish(dish1.id(), new CreateDishRequest(
            cat.id(), branchId, "PLA-1", "Pique Macho", "Clásico", new BigDecimal("55.00"), false, List.of()
        ));

        ShiftMenuItem item1 = shiftMenuItemRepository.findByServiceSessionIdAndDishId(session.id(), dish1.id())
            .orElseThrow();
        assertThat(item1.isSoldOut()).isTrue();
        assertThat(item1.getCurrentQuota()).isZero();
        assertThat(item1.isUnlimited()).isFalse();

        // El menú activo para POS tampoco debe reportar dish1 como disponible
        List<DishPriceDto> activePosDishes = catalogService.getActiveMenuForBranch(tenantId, branchId);
        assertThat(activePosDishes.stream().filter(d -> d.dishId().equals(dish1.id())).findFirst())
            .isPresent()
            .get()
            .satisfies(d -> assertThat(d.isAvailable()).isFalse());
    }

    @Test
    @DisplayName("TASK-1025: getDishes() y deleteCategory() deben ignorar vendibles con deletedAt != null")
    void softDeletedDishShouldBeExcludedFromGetDishesAndNotBlockCategoryDeletion() {
        catalogService.createCategory(new CreateCategoryRequest("General", "box", 1));
        var tempCat = catalogService.createCategory(new CreateCategoryRequest("Temporal", "tag", 2));
        DishDto tempDish = catalogService.createDish(new CreateDishRequest(
            tempCat.id(), branchId, "TMP-1", "Plato Temporal", "Baja", new BigDecimal("20.00"), true, List.of()
        ));

        Dish entity = dishRepository.findByIdAndTenantId(tempDish.id(), tenantId).orElseThrow();
        entity.markDeleted(userId);
        dishRepository.saveAndFlush(entity);

        assertThat(catalogService.getDishes()).noneMatch(d -> d.id().equals(tempDish.id()));
        assertThatCode(() -> catalogService.deleteCategory(tempCat.id())).doesNotThrowAnyException();
    }
}

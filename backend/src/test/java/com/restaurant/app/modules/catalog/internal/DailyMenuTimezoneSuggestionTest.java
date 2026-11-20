package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuItemRequest;
import com.restaurant.app.modules.catalog.api.CreateDailyMenuRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.DailyMenuDto;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.PriceMode;
import com.restaurant.app.modules.catalog.api.SuggestedMenuResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DailyMenuTimezoneSuggestionTest {

    @Autowired
    private DailyMenuServiceImpl dailyMenuService;

    @Autowired
    private CatalogServiceImpl catalogService;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    private UUID tenantId;
    private UUID laPazBranchId;
    private UUID tokyoBranchId;
    private UUID dishId;

    @BeforeEach
    void setUp() {
        Tenant tenant = tenantRepository.save(new Tenant("Timezone Menus Tenant", "tz-menus-" + UUID.randomUUID()));
        tenantId = tenant.getId();

        Branch laPaz = branchRepository.save(new Branch(tenantId, "Sucursal La Paz", "America/La_Paz"));
        Branch tokyo = branchRepository.save(new Branch(tenantId, "Sucursal Tokyo", "Asia/Tokyo"));
        laPazBranchId = laPaz.getId();
        tokyoBranchId = tokyo.getId();

        TenantContextHolder.set(new TenantContext(tenantId, laPazBranchId, UUID.randomUUID(), "admin", "ADMIN_TENANT"));
        var cat = catalogService.createCategory(new CreateCategoryRequest("Platos", "utensils", 1, "PLT"));
        DishDto dish = catalogService.createDish(new CreateDishRequest(
            cat.id(), null, "PLT-1", "Plato Base", null, new BigDecimal("30.00"), true, List.of()
        ));
        dishId = dish.id();
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("ADR-0006: Sugiere el menú predeterminado según branches.timezone en el cruce de medianoche UTC")
    void shouldSuggestDefaultMenuRespectingBranchTimezone() {
        // Menú viernes en La Paz (usando alias español VIERNES -> normalized FRIDAY)
        DailyMenuDto fridayMenu = dailyMenuService.createMenu(tenantId, new CreateDailyMenuRequest(
            laPazBranchId,
            "Menú Viernes La Paz",
            "Especial viernes",
            "VIERNES",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dishId, null, 10, new BigDecimal("25.00"), false, 1)),
            List.of(),
            "VIERNES"
        ));
        assertThat(fridayMenu.defaultDayOfWeek()).isEqualTo("FRIDAY");

        // Menú sábado en Tokyo (usando SATURDAY)
        DailyMenuDto saturdayMenu = dailyMenuService.createMenu(tenantId, new CreateDailyMenuRequest(
            tokyoBranchId,
            "Menú Sábado Tokyo",
            "Especial sábado",
            "SATURDAY",
            PriceMode.INDIVIDUAL_ITEMS,
            null,
            true,
            List.of(new CreateDailyMenuItemRequest(dishId, null, 10, new BigDecimal("28.00"), false, 1)),
            List.of(),
            "SATURDAY"
        ));
        assertThat(saturdayMenu.defaultDayOfWeek()).isEqualTo("SATURDAY");

        // Instante 2026-11-21T02:00:00Z:
        // - En America/La_Paz (UTC-4) es 2026-11-20 22:00 (FRIDAY)
        // - En Asia/Tokyo (UTC+9) es 2026-11-21 11:00 (SATURDAY)
        Instant crossMidnightUtc = Instant.parse("2026-11-21T02:00:00Z");

        SuggestedMenuResponse laPazSuggested = dailyMenuService.getSuggestedMenuForToday(tenantId, laPazBranchId, crossMidnightUtc);
        assertThat(laPazSuggested.branchTimezone()).isEqualTo("America/La_Paz");
        assertThat(laPazSuggested.serviceDate()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(laPazSuggested.dayOfWeek()).isEqualTo("FRIDAY");
        assertThat(laPazSuggested.hasDefaultForToday()).isTrue();
        assertThat(laPazSuggested.suggestedMenu()).isNotNull();
        assertThat(laPazSuggested.suggestedMenu().id()).isEqualTo(fridayMenu.id());
        assertThat(laPazSuggested.fallbackFullCatalogMenu()).isNotNull();
        assertThat(laPazSuggested.fallbackFullCatalogMenu().isFullCatalog()).isTrue();

        SuggestedMenuResponse tokyoSuggested = dailyMenuService.getSuggestedMenuForToday(tenantId, tokyoBranchId, crossMidnightUtc);
        assertThat(tokyoSuggested.branchTimezone()).isEqualTo("Asia/Tokyo");
        assertThat(tokyoSuggested.serviceDate()).isEqualTo(LocalDate.of(2026, 11, 21));
        assertThat(tokyoSuggested.dayOfWeek()).isEqualTo("SATURDAY");
        assertThat(tokyoSuggested.hasDefaultForToday()).isTrue();
        assertThat(tokyoSuggested.suggestedMenu()).isNotNull();
        assertThat(tokyoSuggested.suggestedMenu().id()).isEqualTo(saturdayMenu.id());
    }
}

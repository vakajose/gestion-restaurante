package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.company.api.BusinessVertical;
import com.restaurant.app.modules.company.api.VerticalMenuChildDto;
import com.restaurant.app.modules.company.api.VerticalMenuItemDto;
import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VerticalProfileMenuContractTest {

    @Test
    void allDefaultVerticalMenuIconsAndPermissionsShouldBeValidAcrossEveryVertical() {
        VerticalProfileCatalog catalog = new VerticalProfileCatalog();

        for (BusinessVertical vertical : BusinessVertical.values()) {
            VerticalProfileDto profile = catalog.resolve(vertical.name());
            assertThat(profile.menuSections()).isNotEmpty();

            for (VerticalMenuSectionDto section : profile.menuSections()) {
                for (VerticalMenuItemDto item : section.items()) {
                    assertThat(VerticalProfileCatalog.VALID_SOLAR_ICONS)
                        .as("Invalid icon '%s' on item '%s' in vertical %s", item.icon(), item.id(), vertical)
                        .contains(item.icon());
                    assertValidPermissions(item.permissions(), vertical, item.id());
                    assertValidPermissions(item.anyPermissions(), vertical, item.id());

                    for (VerticalMenuChildDto child : item.children()) {
                        assertValidPermissions(child.permissions(), vertical, child.id());
                        assertValidPermissions(child.anyPermissions(), vertical, child.id());
                    }
                }
            }
        }
    }

    @Test
    void adminSectionShouldConsolidateCompanyTabsAndAvoidNestedConfigGroups() {
        VerticalProfileCatalog catalog = new VerticalProfileCatalog();

        for (BusinessVertical vertical : BusinessVertical.values()) {
            VerticalProfileDto profile = catalog.resolve(vertical.name());
            List<VerticalMenuItemDto> allItems = profile.menuSections().stream()
                .flatMap(s -> s.items().stream())
                .toList();

            assertThat(allItems.stream().map(VerticalMenuItemDto::id))
                .doesNotContain("team-security", "system-config");

            VerticalMenuItemDto companyItem = allItems.stream()
                .filter(i -> "company".equals(i.id()))
                .findFirst()
                .orElseThrow();
            assertThat(companyItem.children().stream().map(c -> c.queryParams().get("tab")))
                .containsExactly("company", "branches", "users", "roles", "trash");

            assertThat(allItems.stream().map(VerticalMenuItemDto::id))
                .contains("parameters", "reporting", "help-wiki")
                .doesNotContain("catalog-ingredients");
            assertThat(allItems.stream().map(VerticalMenuItemDto::testId))
                .doesNotContain("nav-catalog-ingredients");
            assertThat(allItems.stream()
                .flatMap(item -> item.children() != null ? item.children().stream() : java.util.stream.Stream.empty())
                .map(c -> c.id()))
                .doesNotContain("catalog-ingredients");
            assertThat(allItems.stream()
                .flatMap(item -> item.children() != null ? item.children().stream() : java.util.stream.Stream.empty())
                .map(c -> c.testId()))
                .doesNotContain("nav-catalog-ingredients");
            if (profile.capabilities().hasRecipes()) {
                assertThat(ProgramRegistryService.defaultProgramsForVertical(vertical))
                    .contains("CATALOG_RECIPES");
            }
        }

        assertThat(SystemPermissions.ALL_PERMISSIONS).contains(SystemPermissions.COMPANY_RECYCLE_BIN);
        assertThat(SystemPermissions.getDefaultPermissionsForRole("ADMIN_TENANT"))
            .contains(SystemPermissions.COMPANY_RECYCLE_BIN);
        assertThat(SystemPermissions.getDefaultPermissionsForRole("BRANCH_MANAGER"))
            .doesNotContain(SystemPermissions.COMPANY_RECYCLE_BIN);
    }

    @Test
    void gymDefaultProfileAndProgramsShouldIncludeAllSevenCatalogFeatures() {
        VerticalProfileCatalog catalog = new VerticalProfileCatalog();
        VerticalProfileDto gym = catalog.resolve(BusinessVertical.GYM.name());
        List<String> gymDefaults = ProgramRegistryService.defaultProgramsForVertical(BusinessVertical.GYM);

        assertThat(gymDefaults).contains(
            "CATALOG_ITEMS", "CATALOG_MENUS", "CATALOG_COMBOS",
            "CATALOG_MODIFIERS", "CATALOG_CATEGORIES", "CATALOG_RECIPES", "CATALOG_RULES",
            "STAFF_MANAGEMENT", "SCHEDULING_CALENDAR"
        );
        assertThat(gym.menuSections().stream().map(VerticalMenuSectionDto::caption))
            .contains("EQUIPO Y HORARIOS");
        assertThat(gym.capabilities().hasDailyMenus()).isTrue();
        assertThat(gym.capabilities().hasModifiers()).isTrue();
        assertThat(gym.capabilities().hasRecipes()).isTrue();
        assertThat(gym.defaultPinnedApps())
            .containsExactly("gym-reception", "gym-kiosk", "customers", "pos", "cash-control", "gym-plans");
    }

    private void assertValidPermissions(List<String> permissions, BusinessVertical vertical, String entryId) {
        if (permissions == null) {
            return;
        }
        for (String perm : permissions) {
            assertThat(SystemPermissions.ALL_PERMISSIONS)
                .as("Invalid permission '%s' on '%s' in vertical %s", perm, entryId, vertical)
                .contains(perm);
        }
    }
}

package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.CatalogPublicApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogBaseCostsTest {

    @Mock
    private CatalogPublicApi catalogPublicApi;

    private PosCatalogBaseCostController controller;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID branchId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new PosCatalogBaseCostController(catalogPublicApi);
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.set(null);
    }

    @Test
    @DisplayName("Endpoint /api/v1/pos/catalog-base-costs retorna costos unitarios de platos vinculados")
    void shouldReturnBaseCostsForDishes() {
        TenantContext context = new TenantContext(tenantId, branchId, UUID.randomUUID(), "manager", "BRANCH_MANAGER", "slug", Set.of("pos:price_override"));
        TenantContextHolder.set(context);

        UUID dish1 = UUID.randomUUID();
        UUID dish2 = UUID.randomUUID();
        Map<UUID, BigDecimal> expectedCosts = Map.of(
            dish1, new BigDecimal("14.50"),
            dish2, new BigDecimal("22.00")
        );

        when(catalogPublicApi.getCatalogBaseCosts(tenantId, branchId)).thenReturn(expectedCosts);

        ResponseEntity<Map<UUID, BigDecimal>> response = controller.getCatalogBaseCosts(branchId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsEntry(dish1, new BigDecimal("14.50"));
        assertThat(response.getBody()).containsEntry(dish2, new BigDecimal("22.00"));
    }
}

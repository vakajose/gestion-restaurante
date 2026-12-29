package com.restaurant.app.modules.inventory;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.inventory.api.InventoryPublicApi;
import com.restaurant.app.modules.inventory.api.KardexMovementDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryItemAndPackagingIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private InventoryPublicApi inventoryPublicApi;

    private MockMvc mockMvc;
    private UUID tenantId;
    private UUID branchId;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Tenant tenant = tenantRepository.save(new Tenant("Item Pack Tenant", "item-pack-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Central", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_item_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.item@test.com",
            "hash",
            "ADMIN_TENANT"
        );
        admin = appUserRepository.save(admin);

        adminToken = "Bearer " + jwtService.generateToken(
            admin.getId(),
            admin.getUsername(),
            "ADMIN_TENANT",
            tenantId,
            branchId,
            tenant.getSlug(),
            List.copyOf(SystemPermissions.ALL_PERMISSIONS)
        );
    }

    @Test
    @DisplayName("Soporta 4 naturalezas, herencia de categoría, código de barras único entre ítems/presentaciones y CRUD de presentaciones")
    void shouldSupportFourNaturesInheritanceBarcodeUniquenessAndPackagings() throws Exception {
        // Obtener categoría raíz 20 y crear subcategoría con lotes/vencimiento por defecto
        MvcResult catsRes = mockMvc.perform(get("/api/v1/inventory/categories")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andReturn();
        UUID root20Id = null;
        for (JsonNode n : objectMapper.readTree(catsRes.getResponse().getContentAsString())) {
            if ("20".equals(n.get("code").asText())) {
                root20Id = UUID.fromString(n.get("id").asText());
            }
        }
        assertThat(root20Id).isNotNull();

        MvcResult subCatRes = mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "parentId": "%s",
                        "code": "20-BEB",
                        "name": "Bebidas Envasadas",
                        "defaultItemNature": "MERCHANDISE",
                        "defaultTrackLots": true,
                        "defaultTrackExpiration": true,
                        "defaultExpiryAlertDays": 45
                    }
                    """, root20Id)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID bevCatId = UUID.fromString(objectMapper.readTree(subCatRes.getResponse().getContentAsString()).get("id").asText());

        // 1. Crear artículo heredando naturaleza, lotes, vencimiento y FEFO automático
        MvcResult beerRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "categoryId": "%s",
                        "code": "BEB-001",
                        "barcode": "7771002003001",
                        "name": "Cerveza Artesanal 330ml",
                        "unit": "UND",
                        "baseUnitCost": 8.00,
                        "currentStock": 24,
                        "minStock": 12
                    }
                    """, branchId, bevCatId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.itemNature").value("MERCHANDISE"))
            .andExpect(jsonPath("$.trackLots").value(true))
            .andExpect(jsonPath("$.trackExpiration").value(true))
            .andExpect(jsonPath("$.rotationPolicy").value("FEFO"))
            .andExpect(jsonPath("$.expiryAlertDays").value(45))
            .andExpect(jsonPath("$.barcode").value("7771002003001"))
            .andReturn();
        UUID beerId = UUID.fromString(objectMapper.readTree(beerRes.getResponse().getContentAsString()).get("id").asText());

        // Verificar que currentStock=24 en POST creó movimiento INITIAL_STOCK en Kardex
        List<KardexMovementDto> movements = inventoryPublicApi.getKardexMovements(tenantId, branchId, null);
        assertThat(movements).anyMatch(m -> "INITIAL_STOCK".equals(m.movementType())
            && "Cerveza Artesanal 330ml".equals(m.ingredientName())
            && m.quantity().compareTo(new java.math.BigDecimal("24.0000")) == 0);

        // 2. Crear ítems con las otras 3 naturalezas
        mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "EMP-001",
                        "name": "Caja Cartón Pizza 30cm",
                        "unit": "UND",
                        "itemNature": "PACKAGING",
                        "minStock": 50
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.itemNature").value("PACKAGING"));

        mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "SUM-001",
                        "name": "Detergente Industrial 5L",
                        "unit": "UND",
                        "itemNature": "OPERATIONAL_SUPPLY",
                        "minStock": 2
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.itemNature").value("OPERATIONAL_SUPPLY"));

        // Filtrar por itemNature=PACKAGING
        mockMvc.perform(get("/api/v1/inventory/items")
                .param("itemNature", "PACKAGING")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].code").value("EMP-001"));

        // 3. Crear presentación Caja x 24 con barcode propio
        MvcResult packRes = mockMvc.perform(post("/api/v1/inventory/items/" + beerId + "/packagings")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Caja x 24",
                        "factorToBase": 24,
                        "barcode": "7771002003024",
                        "isDefaultPurchase": true
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Caja x 24"))
            .andExpect(jsonPath("$.factorToBase").value(24.0))
            .andExpect(jsonPath("$.isDefaultPurchase").value(true))
            .andReturn();
        UUID packId = UUID.fromString(objectMapper.readTree(packRes.getResponse().getContentAsString()).get("id").asText());

        // 4. Colisión de barcode entre item y presentación -> 409 Conflict
        mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "COL-001",
                        "barcode": "7771002003024",
                        "name": "Colisión con Barcode de Caja",
                        "unit": "UND"
                    }
                    """))
            .andExpect(status().isConflict());

        // Colisión de barcode de presentación con barcode de ítem -> 409 Conflict
        mockMvc.perform(post("/api/v1/inventory/items/" + beerId + "/packagings")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Pack x 6",
                        "factorToBase": 6,
                        "barcode": "7771002003001"
                    }
                    """))
            .andExpect(status().isConflict());

        // Listar presentaciones, actualizar y eliminar
        mockMvc.perform(get("/api/v1/inventory/items/" + beerId + "/packagings")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(packId.toString())));

        mockMvc.perform(put("/api/v1/inventory/items/" + beerId + "/packagings/" + packId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Caja Máster x 24",
                        "factorToBase": 24,
                        "barcode": "7771002003024",
                        "isDefaultPurchase": true,
                        "isActive": true
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Caja Máster x 24"));

        mockMvc.perform(delete("/api/v1/inventory/items/" + beerId + "/packagings/" + packId)
                .header("Authorization", adminToken))
            .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Prohíbe editar currentStock en PUT (400) y bloquea cambio de unidad tras movimiento en Kardex (422)")
    void shouldForbidCurrentStockEditInPutAndLockUnitAfterKardexMovement() throws Exception {
        // 1. Ítem SIN movimientos en Kardex -> permite cambiar unit
        MvcResult cleanRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "NOMOV-01",
                        "name": "Especia Sin Movimientos",
                        "unit": "GRAM",
                        "currentStock": 0
                    }
                    """))
            .andExpect(status().isCreated())
            .andReturn();
        UUID cleanId = UUID.fromString(objectMapper.readTree(cleanRes.getResponse().getContentAsString()).get("id").asText());

        mockMvc.perform(put("/api/v1/inventory/items/" + cleanId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "NOMOV-01",
                        "name": "Especia Sin Movimientos",
                        "unit": "KG"
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unit").value("KG"));

        // 2. Ítem CON movimiento INITIAL_STOCK en Kardex -> prohíbe editar currentStock (400) y cambiar unit (422)
        MvcResult withMovRes = mockMvc.perform(post("/api/v1/inventory/items")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "code": "WITHMOV-01",
                        "name": "Aceite Oliva",
                        "unit": "LITER",
                        "baseUnitCost": 40.00,
                        "currentStock": 5
                    }
                    """, branchId)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID withMovId = UUID.fromString(objectMapper.readTree(withMovRes.getResponse().getContentAsString()).get("id").asText());

        // PUT con currentStock -> 400 Bad Request
        mockMvc.perform(put("/api/v1/inventory/items/" + withMovId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "WITHMOV-01",
                        "name": "Aceite Oliva",
                        "unit": "LITER",
                        "currentStock": 999
                    }
                    """))
            .andExpect(status().isBadRequest());

        // PUT cambiando unit -> 422 Unprocessable Entity
        mockMvc.perform(put("/api/v1/inventory/items/" + withMovId)
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "WITHMOV-01",
                        "name": "Aceite Oliva",
                        "unit": "ML"
                    }
                    """))
            .andExpect(status().isUnprocessableEntity());
    }
}

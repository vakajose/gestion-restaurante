package com.restaurant.app.modules.inventory;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BulkOnboardingIntegrationTest {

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

        Tenant tenant = tenantRepository.save(new Tenant("Bulk Tenant", "bulk-" + UUID.randomUUID()));
        tenantId = tenant.getId();
        Branch branch = branchRepository.save(new Branch(tenantId, "Sucursal Bulk", "America/La_Paz"));
        branchId = branch.getId();

        AppUser admin = new AppUser(
            tenantId,
            branchId,
            "admin_bulk_" + UUID.randomUUID().toString().substring(0, 6),
            "admin.bulk@test.com",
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
    @DisplayName("Descarga plantilla .xlsx con categorías reales del tenant y .csv con BOM")
    void shouldDownloadLiveXlsxAndCsvTemplates() throws Exception {
        // Crear una categoría personalizada primero
        mockMvc.perform(post("/api/v1/inventory/categories")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "code": "CAT-LIVE",
                        "name": "Categoría Real Tenant"
                    }
                    """))
            .andExpect(status().isCreated());

        MvcResult xlsxRes = mockMvc.perform(get("/api/v1/inventory/bulk-onboarding/template")
                .param("format", "xlsx")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".xlsx")))
            .andReturn();

        byte[] xlsxBytes = xlsxRes.getResponse().getContentAsByteArray();
        try (ReadableWorkbook wb = new ReadableWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            var ref = wb.findSheet("Referencia_Sistema").orElseThrow();
            var rows = ref.read();
            assertThat(rows).anyMatch(r -> r.getCellCount() >= 2 && "CAT-LIVE".equals(r.getCellText(0)));
        }

        MvcResult csvRes = mockMvc.perform(get("/api/v1/inventory/bulk-onboarding/template")
                .param("format", "csv")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".csv")))
            .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("SKU,Codigo_Barras,Nombre");
    }

    @Test
    @DisplayName("Dry-Run validate detecta duplicados intra-lote y valida multipart .xlsx + JSON; commit es idempotente por clientBatchId")
    void shouldValidateMultipartAndJsonWithIntraBatchDuplicatesAndCommitIdempotently() throws Exception {
        // 1. Validate JSON con duplicado intra-lote
        mockMvc.perform(post("/api/v1/inventory/bulk-onboarding/validate")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "branchId": "%s",
                        "rows": [
                            {
                                "rowNumber": 1,
                                "code": "DUP-SKU",
                                "barcode": "777001",
                                "name": "Item Uno",
                                "categoryCode": "10",
                                "itemNature": "MERCHANDISE",
                                "unit": "UND",
                                "initialStock": 10,
                                "unitCost": 5.00
                            },
                            {
                                "rowNumber": 2,
                                "code": "DUP-SKU",
                                "barcode": "777001",
                                "name": "Item Duplicado",
                                "categoryCode": "NO-EXISTE",
                                "unit": "UND"
                            }
                        ]
                    }
                    """, branchId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalRows").value(2))
            .andExpect(jsonPath("$.validRows").value(1))
            .andExpect(jsonPath("$.invalidRows").value(1))
            .andExpect(jsonPath("$.canCommit").value(false))
            .andExpect(jsonPath("$.rows[1].valid").value(false));

        // 2. Validate multipart .xlsx
        byte[] xlsxPayload;
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             Workbook wb = new Workbook(out, "Test", "1.0")) {
            Worksheet ws = wb.newWorksheet("Articulos");
            String[] cols = {
                "SKU", "Codigo_Barras", "Nombre", "Categoria_Codigo", "Naturaleza",
                "Unidad_Base", "Controla_Lotes", "Controla_Vencimiento", "Dias_Alerta_Vencimiento",
                "Stock_Minimo", "Stock_Inicial", "Costo_Unitario", "Codigo_Lote",
                "Fecha_Vencimiento", "Nombre_Presentacion", "Factor_Presentacion", "Barcode_Presentacion"
            };
            for (int i = 0; i < cols.length; i++) {
                ws.value(0, i, cols[i]);
            }
            ws.value(1, 0, "BLK-001");
            ws.value(1, 1, "777888001");
            ws.value(1, 2, "Gaseosa 500ml");
            ws.value(1, 3, "10");
            ws.value(1, 4, "MERCHANDISE");
            ws.value(1, 5, "UND");
            ws.value(1, 6, "SI");
            ws.value(1, 7, "SI");
            ws.value(1, 8, 30);
            ws.value(1, 9, 12);
            ws.value(1, 10, 48);
            ws.value(1, 11, 4.50);
            ws.value(1, 12, "LOT-GAS-01");
            ws.value(1, 13, "2027-08-15");
            ws.value(1, 14, "Paquete x 12");
            ws.value(1, 15, 12);
            ws.value(1, 16, "777888001-P");
            wb.finish();
            xlsxPayload = out.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "carga.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxPayload
        );
        mockMvc.perform(multipart("/api/v1/inventory/bulk-onboarding/validate")
                .file(file)
                .param("branchId", branchId.toString())
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.canCommit").value(true))
            .andExpect(jsonPath("$.validRows").value(1));

        // 3. Commit idempotente con clientBatchId
        UUID clientBatchId = UUID.randomUUID();
        String commitPayload = String.format("""
            {
                "clientBatchId": "%s",
                "branchId": "%s",
                "rows": [
                    {
                        "rowNumber": 1,
                        "code": "BLK-001",
                        "barcode": "777888001",
                        "name": "Gaseosa 500ml",
                        "categoryCode": "10",
                        "itemNature": "MERCHANDISE",
                        "unit": "UND",
                        "trackLots": true,
                        "trackExpiration": true,
                        "expiryAlertDays": 30,
                        "minStock": 12,
                        "initialStock": 48,
                        "unitCost": 4.50,
                        "lotCode": "LOT-GAS-01",
                        "expirationDate": "2027-08-15",
                        "packagingName": "Paquete x 12",
                        "packagingFactor": 12,
                        "packagingBarcode": "777888001-P"
                    }
                ]
            }
            """, clientBatchId, branchId);

        MvcResult commit1 = mockMvc.perform(post("/api/v1/inventory/bulk-onboarding/commit")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(commitPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.alreadyProcessed").value(false))
            .andExpect(jsonPath("$.createdItemsCount").value(1))
            .andExpect(jsonPath("$.createdPackagingsCount").value(1))
            .andExpect(jsonPath("$.stockInitializedCount").value(1))
            .andReturn();

        JsonNode c1Json = objectMapper.readTree(commit1.getResponse().getContentAsString());
        UUID createdItemId = UUID.fromString(c1Json.get("createdItemIds").get(0).asText());

        // Segundo commit con el mismo clientBatchId -> idempotente (alreadyProcessed = true)
        mockMvc.perform(post("/api/v1/inventory/bulk-onboarding/commit")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(commitPayload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.alreadyProcessed").value(true));

        // Verificar item, packaging y lote creados
        mockMvc.perform(get("/api/v1/inventory/items/" + createdItemId)
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.currentStock").value(48.0));

        mockMvc.perform(get("/api/v1/inventory/items/" + createdItemId + "/packagings")
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].name").value("Paquete x 12"));

        mockMvc.perform(get("/api/v1/inventory/lots")
                .param("branchId", branchId.toString())
                .param("inventoryItemId", createdItemId.toString())
                .header("Authorization", adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].lotCode").value("LOT-GAS-01"));
    }
}

package com.restaurant.app.modules.customers;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.modules.customers.api.CustomerCreatedEvent;
import com.restaurant.app.modules.customers.api.CustomerDirectoryItemDto;
import com.restaurant.app.modules.customers.api.CustomerDto;
import com.restaurant.app.modules.customers.api.CustomerPublicApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@RecordApplicationEvents
@Transactional
class CustomerIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationEvents applicationEvents;

    @Autowired
    private CustomerPublicApi customerPublicApi;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;
    private String jwtToken;
    private String otherTenantJwt;
    private UUID tenantId;
    private UUID branchId;

    @BeforeEach
    void setUp() throws Exception {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        String loginJson = """
            {
                "login": "admin",
                "password": "admin123"
            }
            """;
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson))
            .andExpect(status().isOk())
            .andReturn();
        this.jwtToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        Tenant tenant = tenantRepository.findByNitOrTaxId("12345678").orElseThrow();
        this.tenantId = tenant.getId();
        this.branchId = branchRepository.findByTenantId(tenantId).getFirst().getId();

        Tenant secondTenant = tenantRepository.save(new Tenant("Otro Gimnasio", "99887766", "otro-gym-" + UUID.randomUUID().toString().substring(0, 5)));
        Branch secondBranch = branchRepository.save(new Branch(secondTenant.getId(), "Sede B", "America/La_Paz"));
        AppUser secondAdmin = appUserRepository.save(new AppUser(
            secondTenant.getId(),
            secondBranch.getId(),
            "admin_otro_" + UUID.randomUUID().toString().substring(0, 5),
            "otro@gym.com",
            passwordEncoder.encode("secret123"),
            "ADMIN_TENANT"
        ));
        this.otherTenantJwt = jwtService.generateToken(
            secondAdmin.getId(),
            secondAdmin.getUsername(),
            "ADMIN_TENANT",
            secondTenant.getId(),
            secondBranch.getId(),
            secondTenant.getSlug(),
            SystemPermissions.ALL_PERMISSIONS,
            Set.of(secondBranch.getId())
        );
    }

    @Test
    @DisplayName("Debe crear socio con perfil fitness, emitir CustomerCreatedEvent, impedir CI duplicado solo en el mismo tenant y servir foto")
    void shouldCreateCustomerPublishEventEnforceTenantUniquenessAndServePhoto() throws Exception {
        String createPayload = String.format("""
            {
                "homeBranchId": "%s",
                "documentType": "CI",
                "documentNumber": " 7894561-LP ",
                "fullName": "Lucía Fernández",
                "phone": "+591 70011223",
                "email": "lucia@example.com",
                "birthDate": "1996-05-14",
                "notes": "Turno mañana",
                "fitnessProfile": {
                    "emergencyContactName": "Jorge Fernández",
                    "emergencyContactPhone": "+591 71122334",
                    "medicalNotes": "Apto cardio",
                    "medicalClearanceUntil": "2027-01-31"
                }
            }
            """, branchId);

        MvcResult createResult = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fullName").value("Lucía Fernández"))
            .andExpect(jsonPath("$.documentNumber").value("7894561-LP"))
            .andExpect(jsonPath("$.fitnessProfile.emergencyContactName").value("Jorge Fernández"))
            .andReturn();

        CustomerDto created = objectMapper.readValue(createResult.getResponse().getContentAsString(), CustomerDto.class);

        CustomerCreatedEvent createdEvent = applicationEvents.stream(CustomerCreatedEvent.class)
            .filter(e -> e.customerId().equals(created.id()))
            .findFirst()
            .orElseThrow();
        assertThat(createdEvent.tenantId()).isEqualTo(tenantId);
        assertThat(createdEvent.fullName()).isEqualTo("Lucía Fernández");

        // Documento duplicado en mismo tenant -> 409 Conflict
        mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "documentType": "CI",
                        "documentNumber": "7894561-lp",
                        "fullName": "Duplicado"
                    }
                    """))
            .andExpect(status().isConflict());

        // Mismo documento en otro tenant -> 201 Created (aislamiento multi-tenant)
        mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + otherTenantJwt)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "documentType": "CI",
                        "documentNumber": "7894561-LP",
                        "fullName": "Lucía En Otro Tenant"
                    }
                    """))
            .andExpect(status().isCreated());

        // Subir fotografía WebP válida -> sirve /uploads/customers/**
        MockMultipartFile webpPhoto = new MockMultipartFile(
            "file",
            "socio.webp",
            "image/webp",
            new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 0, 0 }
        );
        MvcResult photoRes = mockMvc.perform(multipart("/api/v1/customers/{id}/photo", created.id())
                .file(webpPhoto)
                .header("Authorization", "Bearer " + jwtToken))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode photoJson = objectMapper.readTree(photoRes.getResponse().getContentAsString());
        String photoUrl = photoJson.get("photoUrl").asText();
        assertThat(photoUrl).startsWith("/uploads/customers/customer_");

        mockMvc.perform(get(photoUrl))
            .andExpect(status().isOk());

        // Directorio activo lo incluye y al desactivar desaparece del directorio
        List<CustomerDirectoryItemDto> directory = customerPublicApi.listActiveDirectory(tenantId);
        assertThat(directory).anyMatch(d -> d.id().equals(created.id()));

        mockMvc.perform(patch("/api/v1/customers/{id}/status", created.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"status": "INACTIVE"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("INACTIVE"));

        assertThat(customerPublicApi.listActiveDirectory(tenantId))
            .noneMatch(d -> d.id().equals(created.id()));
    }

    @Test
    @DisplayName("Debe persistir y actualizar address opcional, validar longitud max 255 y preservar ceros iniciales en CI")
    void shouldPersistUpdateAddressAndPreserveLeadingZeroDocumentNumber() throws Exception {
        String createPayload = String.format("""
            {
                "homeBranchId": "%s",
                "documentType": "CI",
                "documentNumber": "0066676",
                "fullName": "Carol Reis",
                "address": "  Av. Banzer 4to Anillo #120  "
            }
            """, branchId);

        MvcResult createResult = mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.documentNumber").value("0066676"))
            .andExpect(jsonPath("$.address").value("Av. Banzer 4to Anillo #120"))
            .andReturn();

        CustomerDto created = objectMapper.readValue(createResult.getResponse().getContentAsString(), CustomerDto.class);

        mockMvc.perform(put("/api/v1/customers/{id}", created.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "homeBranchId": "%s",
                        "documentType": "CI",
                        "documentNumber": "0066676",
                        "fullName": "Carol Reis",
                        "address": "Barrio Equipetrol Calle 5"
                    }
                    """, branchId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.address").value("Barrio Equipetrol Calle 5"));

        mockMvc.perform(put("/api/v1/customers/{id}", created.id())
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "homeBranchId": "%s",
                        "documentType": "CI",
                        "documentNumber": "0066676",
                        "fullName": "Carol Reis",
                        "address": "   "
                    }
                    """, branchId)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.address").isEmpty());

        String oversizedAddress = "A".repeat(256);
        mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + jwtToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("""
                    {
                        "documentType": "CI",
                        "documentNumber": "0066677",
                        "fullName": "Cliente Dirección Larga",
                        "address": "%s"
                    }
                    """, oversizedAddress)))
            .andExpect(status().isBadRequest());
    }
}

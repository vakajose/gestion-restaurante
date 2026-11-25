package com.restaurant.app.core.security;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.security.api.CreateUserRequest;
import com.restaurant.app.core.security.api.UserPublicApi;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class HttpOnlyCookieSessionIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private UserPublicApi userPublicApi;

    private MockMvc mockMvc;
    private String username;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(SecurityMockMvcConfigurers.springSecurity())
            .build();

        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Tenant tenant = tenantRepository.save(new Tenant(
            "Cookie Corp " + suffix,
            "889900" + suffix,
            "cookie-" + suffix,
            null
        ));
        Branch branch = branchRepository.save(new Branch(tenant.getId(), "Central", "America/La_Paz"));
        userPublicApi.seedDefaultRolesForTenant(tenant.getId());

        username = "cookie_user_" + suffix;
        userPublicApi.createUser(tenant.getId(), new CreateUserRequest(
            username,
            "Cookie User",
            "cookie_" + suffix + "@test.local",
            "CookiePass123!",
            "CASHIER",
            branch.getId()
        ));
    }

    @Test
    void shouldIssueRotateAndClearHttpOnlyCookieWithAntiCsrfChecks() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new LoginRequest(username, "CookiePass123!"))))
            .andExpect(status().isOk())
            .andReturn();

        List<String> setCookies = loginResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(setCookies).anySatisfy(cookieHeader -> {
            assertThat(cookieHeader).contains("erp_refresh_token=");
            assertThat(cookieHeader).contains("HttpOnly");
            assertThat(cookieHeader).contains("SameSite=Lax");
            assertThat(cookieHeader).contains("Path=/api/v1/auth");
        });

        Cookie refreshCookie = loginResult.getResponse().getCookie(RefreshTokenCookieHelper.ERP_COOKIE_NAME);
        assertThat(refreshCookie).isNotNull();
        assertThat(refreshCookie.isHttpOnly()).isTrue();

        // 1. Sin X-Requested-With -> 403 Forbidden (anti-CSRF)
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(refreshCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());

        // 2. Origin no confiable -> 403 Forbidden (anti-CSRF)
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(refreshCookie)
                .header(RefreshTokenCookieHelper.CSRF_HEADER_NAME, RefreshTokenCookieHelper.CSRF_HEADER_VALUE)
                .header("Origin", "https://evil-attacker.example")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());

        // 3. Con X-Requested-With y Origin confiable -> 200 OK y rota la cookie HttpOnly
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(refreshCookie)
                .header(RefreshTokenCookieHelper.CSRF_HEADER_NAME, RefreshTokenCookieHelper.CSRF_HEADER_VALUE)
                .header("Origin", "http://localhost:4200")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isOk())
            .andReturn();

        Cookie rotatedCookie = refreshResult.getResponse().getCookie(RefreshTokenCookieHelper.ERP_COOKIE_NAME);
        assertThat(rotatedCookie).isNotNull();
        assertThat(rotatedCookie.getValue()).isNotBlank();
        assertThat(rotatedCookie.getValue()).isNotEqualTo(refreshCookie.getValue());

        // 4. Logout con cookie -> limpia cookie (Max-Age=0) y revoca sesión
        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                .cookie(rotatedCookie)
                .header(RefreshTokenCookieHelper.CSRF_HEADER_NAME, RefreshTokenCookieHelper.CSRF_HEADER_VALUE)
                .header("Origin", "http://localhost:4200")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isOk())
            .andReturn();

        List<String> logoutCookies = logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(logoutCookies).anySatisfy(h -> {
            assertThat(h).contains("erp_refresh_token=");
            assertThat(h).contains("Max-Age=0");
        });

        // 5. Reusar cookie revocada tras logout -> 401 Unauthorized
        mockMvc.perform(post("/api/v1/auth/refresh")
                .cookie(rotatedCookie)
                .header(RefreshTokenCookieHelper.CSRF_HEADER_NAME, RefreshTokenCookieHelper.CSRF_HEADER_VALUE)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isUnauthorized());
    }
}

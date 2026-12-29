package com.restaurant.app.core.security.ratelimit;

import com.restaurant.app.core.config.api.PlatformSettingsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthRateLimitFilterIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PlatformSettingsService platformSettingsService;

    @Autowired
    private CaffeineRateLimiterAdapter rateLimiterAdapter;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();
        rateLimiterAdapter.clear();
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_ENABLED, "true", null);
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_LOGIN_PER_ACCOUNT, "2", null);
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_LOGIN_PER_IP, "10", null);
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_CHECK_SLUG_PER_IP, "5", null);
    }

    @AfterEach
    void tearDown() {
        rateLimiterAdapter.clear();
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_ENABLED, "false", null);
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_LOGIN_PER_ACCOUNT, "10", null);
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_LOGIN_PER_IP, "60", null);
        platformSettingsService.updateSetting(PlatformSettingsService.KEY_RATE_LIMIT_CHECK_SLUG_PER_IP, "60", null);
    }

    @Test
    void shouldReturn429WithRetryAfterWhenCompositeLoginLimitIsExceededWithoutBlockingOtherAccountOnSameIp() throws Exception {
        String payloadUserA = "{\"login\":\"cajero1\",\"password\":\"wrong\",\"tenantIdentifier\":\"sucursal-norte\"}";
        String payloadUserB = "{\"login\":\"cajero2\",\"password\":\"wrong\",\"tenantIdentifier\":\"sucursal-norte\"}";

        // 2 intentos permitidos para cajero1 desde 203.0.113.50
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadUserA)
                .with(req -> { req.setRemoteAddr("203.0.113.50"); return req; }))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadUserA)
                .with(req -> { req.setRemoteAddr("203.0.113.50"); return req; }))
            .andExpect(status().isUnauthorized());

        // 3er intento para cajero1 -> 429 Too Many Requests + Retry-After + ProblemDetail
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadUserA)
                .with(req -> { req.setRemoteAddr("203.0.113.50"); return req; }))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"));

        // cajero2 en la misma sucursal (misma IP pública NAT) sigue pudiendo intentar sin quedar bloqueado
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadUserB)
                .with(req -> { req.setRemoteAddr("203.0.113.50"); return req; }))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRateLimitBackofficeLoginAndCheckSlugEndpoints() throws Exception {
        String boPayload = "{\"login\":\"unknown-sa\",\"password\":\"wrong\"}";

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/v1/backoffice/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(boPayload)
                    .with(req -> { req.setRemoteAddr("198.51.100.77"); return req; }))
                .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/backoffice/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(boPayload)
                .with(req -> { req.setRemoteAddr("198.51.100.77"); return req; }))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
            .andExpect(jsonPath("$.errorCode").value("RATE_LIMIT_EXCEEDED"));

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/v1/auth/check-slug").param("slug", "mi-negocio-" + i)
                    .with(req -> { req.setRemoteAddr("198.51.100.88"); return req; }))
                .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/v1/auth/check-slug").param("slug", "mi-negocio-extra")
                .with(req -> { req.setRemoteAddr("198.51.100.88"); return req; }))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }
}

package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.config.api.PlatformSettingDto;
import com.restaurant.app.core.config.api.PlatformSettingsService;
import com.restaurant.app.core.storage.api.MediaStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PlatformBrandingTest {

    @Mock
    private PlatformSettingsService platformSettingsService;
    @Mock
    private MediaStorageService mediaStorageService;
    @Mock
    private Environment environment;
    @Mock
    private PlatformAuditService auditService;

    private PlatformBrandingService brandingService;
    private BackofficeObservabilityService observabilityService;
    private MockMvc mockMvc;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        brandingService = new PlatformBrandingService(platformSettingsService);
        observabilityService = new BackofficeObservabilityService(
            platformSettingsService,
            mediaStorageService,
            mock(ObjectProvider.class),
            mock(ObjectProvider.class),
            mock(ObjectProvider.class),
            mock(ObjectProvider.class),
            mock(ObjectProvider.class),
            environment,
            auditService
        );
        mockMvc = MockMvcBuilders.standaloneSetup(new PlatformBrandingController(brandingService)).build();
    }

    @Test
    @DisplayName("GET /api/v1/public/platform/branding retorna fallback 'Tecton' cuando el parámetro no está definido o está en blanco")
    void shouldReturnDefaultTectonFallbackWhenMissingOrBlank() throws Exception {
        when(platformSettingsService.getString(
            PlatformBrandingService.KEY_PLATFORM_BRAND_NAME,
            PlatformBrandingService.DEFAULT_BRAND_NAME
        )).thenReturn("Tecton");

        mockMvc.perform(get("/api/v1/public/platform/branding"))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.brandName").value("Tecton"));

        when(platformSettingsService.getString(
            PlatformBrandingService.KEY_PLATFORM_BRAND_NAME,
            PlatformBrandingService.DEFAULT_BRAND_NAME
        )).thenReturn("   ");

        assertThat(brandingService.getBranding().brandName()).isEqualTo("Tecton");
    }

    @Test
    @DisplayName("GET /api/v1/public/platform/branding retorna el brandName configurado recortado")
    void shouldReturnConfiguredBrandNameTrimmed() throws Exception {
        when(platformSettingsService.getString(
            PlatformBrandingService.KEY_PLATFORM_BRAND_NAME,
            PlatformBrandingService.DEFAULT_BRAND_NAME
        )).thenReturn("  Tecton Cloud  ");

        mockMvc.perform(get("/api/v1/public/platform/branding"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.brandName").value("Tecton Cloud"));
    }

    @Test
    @DisplayName("updateSetting de platform.brand_name valida contenido, invalida caché y audita la modificación")
    void shouldValidateAndInvalidateCacheWhenUpdatingBrandName() {
        PlatformPrincipal actor = new PlatformPrincipal(
            UUID.randomUUID(), "superadmin", "sa@platform.local", "Super Admin", PlatformRole.SUPERADMIN, false
        );

        assertThatThrownBy(() ->
            observabilityService.updateSetting(PlatformBrandingService.KEY_PLATFORM_BRAND_NAME, "   ", actor, "127.0.0.1")
        ).isInstanceOf(ValidationException.class);

        String tooLong = "A".repeat(81);
        assertThatThrownBy(() ->
            observabilityService.updateSetting(PlatformBrandingService.KEY_PLATFORM_BRAND_NAME, tooLong, actor, "127.0.0.1")
        ).isInstanceOf(ValidationException.class);

        PlatformSettingDto updatedDto = new PlatformSettingDto(
            PlatformBrandingService.KEY_PLATFORM_BRAND_NAME,
            "MiResto ERP",
            "STRING",
            "Marca de plataforma",
            Instant.now(),
            actor.adminId()
        );
        when(platformSettingsService.updateSetting(
            eq(PlatformBrandingService.KEY_PLATFORM_BRAND_NAME),
            eq("MiResto ERP"),
            eq(actor.adminId())
        )).thenReturn(updatedDto);

        PlatformSettingDto result = observabilityService.updateSetting(
            PlatformBrandingService.KEY_PLATFORM_BRAND_NAME,
            "MiResto ERP",
            actor,
            "10.0.0.5"
        );

        assertThat(result.value()).isEqualTo("MiResto ERP");
        verify(platformSettingsService).invalidateCache();
        verify(auditService).record(
            eq(actor),
            eq("PLATFORM_SETTING_UPDATED"),
            eq("PLATFORM_SETTING"),
            eq(PlatformBrandingService.KEY_PLATFORM_BRAND_NAME),
            eq(Map.of("key", PlatformBrandingService.KEY_PLATFORM_BRAND_NAME, "value", "MiResto ERP")),
            eq("10.0.0.5")
        );
    }
}

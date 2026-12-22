package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import com.restaurant.app.core.mail.api.TransactionalMailRequestedEvent;
import com.restaurant.app.core.security.JwtService;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.UserDto;
import com.restaurant.app.core.security.api.CreateUserRequest;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.company.api.BusinessVertical;
import com.restaurant.app.modules.company.api.OnboardingPublicApi;
import com.restaurant.app.modules.company.api.TenantOnboardedEvent;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
class OnboardingServiceImpl implements OnboardingPublicApi {

    private static final Logger log = LoggerFactory.getLogger(OnboardingServiceImpl.class);
    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    private static final String DEFAULT_CURRENCY = "BOB";
    private static final String ONBOARDING_AUDIT_REASON = "Configuración inicial de Onboarding";

    private final TenantRepository tenantRepository;
    private final BranchRepository branchRepository;
    private final UserPublicApi userPublicApi;
    private final SessionPublicApi sessionPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;
    private final ApplicationEventPublisher eventPublisher;
    private final JwtService jwtService;
    private final VerticalProfileCatalog verticalProfileCatalog;
    private final String publicBaseUrl;

    OnboardingServiceImpl(
        TenantRepository tenantRepository,
        BranchRepository branchRepository,
        UserPublicApi userPublicApi,
        SessionPublicApi sessionPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        ApplicationEventPublisher eventPublisher,
        JwtService jwtService
    ) {
        this(
            tenantRepository,
            branchRepository,
            userPublicApi,
            sessionPublicApi,
            configurationPublicApi,
            eventPublisher,
            jwtService,
            new VerticalProfileCatalog(),
            "http://localhost:4200"
        );
    }

    @Autowired
    OnboardingServiceImpl(
        TenantRepository tenantRepository,
        BranchRepository branchRepository,
        UserPublicApi userPublicApi,
        SessionPublicApi sessionPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        ApplicationEventPublisher eventPublisher,
        JwtService jwtService,
        ObjectProvider<VerticalProfileCatalog> verticalProfileCatalogProvider,
        @Value("${app.public-base-url:http://localhost:4200}") String publicBaseUrl
    ) {
        this(
            tenantRepository,
            branchRepository,
            userPublicApi,
            sessionPublicApi,
            configurationPublicApi,
            eventPublisher,
            jwtService,
            verticalProfileCatalogProvider.getIfAvailable(VerticalProfileCatalog::new),
            publicBaseUrl
        );
    }

    private OnboardingServiceImpl(
        TenantRepository tenantRepository,
        BranchRepository branchRepository,
        UserPublicApi userPublicApi,
        SessionPublicApi sessionPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        ApplicationEventPublisher eventPublisher,
        JwtService jwtService,
        VerticalProfileCatalog verticalProfileCatalog,
        String publicBaseUrl
    ) {
        this.tenantRepository = tenantRepository;
        this.branchRepository = branchRepository;
        this.userPublicApi = userPublicApi;
        this.sessionPublicApi = sessionPublicApi;
        this.configurationPublicApi = configurationPublicApi;
        this.eventPublisher = eventPublisher;
        this.jwtService = jwtService;
        this.verticalProfileCatalog = verticalProfileCatalog;
        this.publicBaseUrl = stripTrailingSlash(publicBaseUrl);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckAvailabilityResultDto checkSlugAvailability(String slug) {
        if (slug == null || slug.isBlank()) {
            throw new ValidationException("El identificador slug a consultar no puede estar vacío");
        }
        String normalized = Tenant.slugify(slug);
        boolean exists = tenantRepository.findBySlug(normalized).isPresent();
        if (!exists) {
            return new CheckAvailabilityResultDto(true, normalized, normalized, true, true);
        }

        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 4);
        String candidate = normalized + "-" + suffix;
        while (tenantRepository.findBySlug(candidate).isPresent()) {
            suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 4);
            candidate = normalized + "-" + suffix;
        }
        return new CheckAvailabilityResultDto(false, candidate, candidate, false, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CheckAvailabilityResultDto checkNitAvailability(String nit) {
        if (nit == null || nit.isBlank()) {
            return new CheckAvailabilityResultDto(true, null, null, true, true);
        }
        String trimmed = nit.trim();
        boolean exists = tenantRepository.findByNitOrTaxId(trimmed).isPresent();
        return new CheckAvailabilityResultDto(!exists, null, null, true, !exists);
    }

    @Override
    @Transactional
    public OnboardingResultDto executeOnboarding(OnboardingRequest request) {
        return executeOnboarding(request, true);
    }

    @Override
    @Transactional
    public OnboardingResultDto executeOnboarding(OnboardingRequest request, boolean recordInitialLogin) {
        validateRequest(request);

        String legalName = request.company().legalName().trim();
        String rawSlug = (request.company().slug() != null && !request.company().slug().isBlank())
            ? request.company().slug().trim()
            : legalName;
        String slug = Tenant.slugify(rawSlug);

        if (tenantRepository.findBySlug(slug).isPresent()) {
            throw new ResourceConflictException("El identificador slug '" + slug + "' ya se encuentra registrado por otra empresa.");
        }

        String nit = (request.company().nitOrTaxId() != null && !request.company().nitOrTaxId().isBlank())
            ? request.company().nitOrTaxId().trim()
            : null;
        if (nit != null && tenantRepository.findByNitOrTaxId(nit).isPresent()) {
            throw new ResourceConflictException("El NIT o identificación fiscal '" + nit + "' ya se encuentra registrado.");
        }

        BusinessVertical vertical = BusinessVertical.fromCode(request.businessVertical());
        VerticalProfileDto verticalProfile = verticalProfileCatalog.resolve(vertical.name());
        if (!verticalProfile.enabled()) {
            throw new ValidationException("El rubro '" + verticalProfile.displayName() + "' estará disponible próximamente.");
        }

        String logoUrl = (request.company().logoUrl() != null && !request.company().logoUrl().isBlank())
            ? request.company().logoUrl().trim()
            : null;

        // 1. Persistir Tenant
        Tenant tenant = new Tenant(legalName, nit, slug, logoUrl);
        tenant.setBusinessVertical(vertical.name());
        tenant = tenantRepository.save(tenant);

        // 2. Persistir Branch Matriz (con inferencia automática para onboarding ligero)
        OnboardingBranchDto branchReq = request.branch();
        String branchName = (branchReq != null && branchReq.name() != null && !branchReq.name().isBlank())
            ? branchReq.name().trim()
            : "Casa Matriz";
        String timezone = validateTimezone(branchReq != null ? branchReq.timezone() : null);
        String currency = (branchReq != null && branchReq.currency() != null && !branchReq.currency().isBlank())
            ? branchReq.currency().trim().toUpperCase()
            : DEFAULT_CURRENCY;

        Branch branch = new Branch(tenant.getId(), branchName, timezone);
        branch.setAddress(branchReq != null && branchReq.address() != null && !branchReq.address().isBlank()
            ? branchReq.address().trim()
            : null);
        branch.setPhone(branchReq != null && branchReq.phone() != null && !branchReq.phone().isBlank()
            ? branchReq.phone().trim()
            : null);
        branch.setCurrency(currency);
        if (branchReq != null && branchReq.latitude() != null) {
            branch.setLatitude(BigDecimal.valueOf(branchReq.latitude()));
        }
        if (branchReq != null && branchReq.longitude() != null) {
            branch.setLongitude(BigDecimal.valueOf(branchReq.longitude()));
        }
        branch = branchRepository.save(branch);

        // 3. Semillar roles base del sistema según el rubro del nuevo Tenant
        userPublicApi.seedDefaultRolesForTenant(tenant.getId(), vertical.name());

        // 4. Crear el usuario Administrador Propietario con hash Argon2id
        UserSummaryDto adminUser = userPublicApi.createUser(
            tenant.getId(),
            new CreateUserRequest(
                request.adminUser().username().trim(),
                request.adminUser().fullName(),
                request.adminUser().email(),
                null,
                request.adminUser().password(),
                "ADMIN_TENANT",
                branch.getId(),
                null,
                null,
                false
            )
        );
        if (recordInitialLogin) {
            userPublicApi.recordLoginTimestamp(adminUser.id());
        }

        // 5. Aplicar Presets Operativos (Sparse Storage - ADR-0008 / ADR-0009)
        String template = (request.businessTemplate() != null && !request.businessTemplate().isBlank())
            ? request.businessTemplate().trim().toUpperCase()
            : "EMPTY";

        applyOperationalPresets(tenant.getId(), adminUser.id(), vertical, template, currency, timezone, request.defaultTheme());

        // 6. Semillar Catálogo Demo si fue solicitado y no es plantilla vacía (siempre garantiza categoría General)
        String effectiveCatalogTemplate = (request.shouldIncludeDemoCatalog() && !"EMPTY".equals(template))
            ? template
            : "EMPTY";
        eventPublisher.publishEvent(new TenantOnboardedEvent(tenant.getId(), branch.getId(), effectiveCatalogTemplate));

        if (adminUser.email() != null && !adminUser.email().isBlank()) {
            String ownerName = (adminUser.fullName() != null && !adminUser.fullName().isBlank())
                ? adminUser.fullName().trim()
                : adminUser.username();
            String loginUrl = publicBaseUrl + "/t/" + tenant.getSlug();
            eventPublisher.publishEvent(new TransactionalMailRequestedEvent(
                MailTemplateCatalog.CODE_ONBOARDING_WELCOME,
                adminUser.email().trim(),
                tenant.getId(),
                Map.of(
                    "ownerName", ownerName,
                    "tenantName", tenant.getLegalName(),
                    "verticalLabel", verticalProfile.displayName(),
                    "loginUrl", loginUrl
                ),
                "onboarding-welcome:" + tenant.getId()
            ));
        }

        // 7. Emitir sesión JWT "Ready to Sell"
        Set<String> permissions = new LinkedHashSet<>(SystemPermissions.ALL_PERMISSIONS);
        permissions.add("*");
        Set<UUID> authorizedBranchIds = Set.of(branch.getId());

        String accessToken = jwtService.generateToken(
            adminUser.id(),
            adminUser.username(),
            adminUser.role(),
            tenant.getId(),
            branch.getId(),
            tenant.getSlug(),
            permissions,
            authorizedBranchIds
        );

        String refreshToken = sessionPublicApi.issueRefreshToken(
            tenant.getId(),
            adminUser.id(),
            "127.0.0.1",
            "Onboarding Wizard"
        );

        UserDto userDto = new UserDto(
            adminUser.id(),
            adminUser.username(),
            adminUser.fullName(),
            adminUser.email(),
            adminUser.phoneNumber(),
            adminUser.role(),
            tenant.getId(),
            branch.getId(),
            tenant.getSlug(),
            permissions,
            authorizedBranchIds,
            null,
            false
        );

        log.info("Onboarding completado exitosamente para empresa '{}' (slug={}, tenantId={}, branchId={}, template={})",
            legalName, slug, tenant.getId(), branch.getId(), template);

        return new OnboardingResultDto(
            tenant.getId(),
            branch.getId(),
            adminUser.id(),
            tenant.getSlug(),
            accessToken,
            accessToken,
            refreshToken,
            userDto
        );
    }

    private static final Set<String> SUPPORTED_THEMES = Set.of(
        "tecton-light",
        "tecton-dark",
        "forest-light",
        "forest-dark",
        "ocean-light",
        "ocean-dark",
        "wine-light",
        "wine-dark"
    );

    private void applyOperationalPresets(
        UUID tenantId,
        UUID adminUserId,
        BusinessVertical vertical,
        String template,
        String currency,
        String timezone,
        String requestedDefaultTheme
    ) {
        configurationPublicApi.setOverride(
            SystemParameter.COMPANY_CURRENCY,
            ParameterScope.TENANT,
            tenantId,
            null,
            currency,
            adminUserId,
            ONBOARDING_AUDIT_REASON
        );
        configurationPublicApi.setOverride(
            SystemParameter.COMPANY_TIMEZONE,
            ParameterScope.TENANT,
            tenantId,
            null,
            timezone,
            adminUserId,
            ONBOARDING_AUDIT_REASON
        );

        String normalizedTheme = requestedDefaultTheme != null
            ? requestedDefaultTheme.trim().toLowerCase(java.util.Locale.ROOT)
            : "";
        if (SUPPORTED_THEMES.contains(normalizedTheme)) {
            configurationPublicApi.setOverride(
                SystemParameter.COMPANY_DEFAULT_THEME,
                ParameterScope.TENANT,
                tenantId,
                null,
                normalizedTheme,
                adminUserId,
                ONBOARDING_AUDIT_REASON
            );
        }

        if (vertical == BusinessVertical.GYM) {
            configurationPublicApi.setOverride(
                SystemParameter.POS_ORDER_MODE_VISIBILITY,
                ParameterScope.TENANT,
                tenantId,
                null,
                "HIDDEN",
                adminUserId,
                ONBOARDING_AUDIT_REASON
            );
            configurationPublicApi.setOverride(
                SystemParameter.POS_DEFAULT_ORDER_MODE,
                ParameterScope.TENANT,
                tenantId,
                null,
                "TAKEOUT",
                adminUserId,
                ONBOARDING_AUDIT_REASON
            );
        }

        switch (template) {
            case "GYM_STANDARD" -> {
                configurationPublicApi.setOverride(
                    SystemParameter.INVENTORY_DEDUCTION_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "AUTOMATIC_PERMISSIVE",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.POS_DISPLAY_DISH_IMAGES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "true",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.SECURITY_SESSION_INACTIVITY_TIMEOUT_MINUTES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "120",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
            }
            case "FAST_FOOD" -> {
                configurationPublicApi.setOverride(
                    SystemParameter.INVENTORY_DEDUCTION_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "AUTOMATIC_PERMISSIVE",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.POS_DEFAULT_ORDER_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "TAKEOUT",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.POS_DISPLAY_DISH_IMAGES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "true",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.SECURITY_SESSION_INACTIVITY_TIMEOUT_MINUTES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "120",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
            }
            case "TRADITIONAL" -> {
                configurationPublicApi.setOverride(
                    SystemParameter.INVENTORY_DEDUCTION_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "AUTOMATIC_STRICT",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.POS_DEFAULT_ORDER_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "DINE_IN",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.POS_DISPLAY_DISH_IMAGES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "true",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.FINANCE_REQUIRE_SUPERVISOR_PIN_CANCEL,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "true",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.SECURITY_SESSION_INACTIVITY_TIMEOUT_MINUTES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "60",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
            }
            case "CAFE", "BAR", "CAFE_BAR" -> {
                configurationPublicApi.setOverride(
                    SystemParameter.INVENTORY_DEDUCTION_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "AUTOMATIC_PERMISSIVE",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.POS_DEFAULT_ORDER_MODE,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "DINE_IN",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.FINANCE_REQUIRE_SUPERVISOR_PIN_CANCEL,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "false",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
                configurationPublicApi.setOverride(
                    SystemParameter.SECURITY_SESSION_INACTIVITY_TIMEOUT_MINUTES,
                    ParameterScope.TENANT,
                    tenantId,
                    null,
                    "120",
                    adminUserId,
                    ONBOARDING_AUDIT_REASON
                );
            }
            default -> {
                // Plantilla vacía o personalizada: conserva defaults
            }
        }
    }

    private void validateRequest(OnboardingRequest request) {
        if (request == null) {
            throw new ValidationException("La solicitud de onboarding no puede ser nula");
        }
        if (request.company() == null || request.company().legalName() == null || request.company().legalName().isBlank()) {
            throw new ValidationException("El nombre comercial o razón social de la empresa es obligatorio");
        }
        if (request.adminUser() == null || request.adminUser().username() == null || request.adminUser().username().isBlank()) {
            throw new ValidationException("El nombre de usuario del administrador es obligatorio");
        }
        if (request.adminUser().username().trim().length() < 3) {
            throw new ValidationException("El nombre de usuario debe tener al menos 3 caracteres");
        }
        if (request.adminUser().password() == null || request.adminUser().password().length() < 6) {
            throw new ValidationException("La contraseña del administrador debe tener al menos 6 caracteres");
        }
    }

    private String validateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_TIMEZONE;
        }
        try {
            ZoneId.of(timezone.trim());
            return timezone.trim();
        } catch (Exception e) {
            throw new ValidationException("Zona horaria IANA inválida: " + timezone);
        }
    }

    private static String stripTrailingSlash(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "http://localhost:4200";
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/") && trimmed.length() > 1) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}

package com.restaurant.app.modules.company.internal;

import com.github.benmanes.caffeine.cache.Cache;
import com.restaurant.app.core.common.CacheConfig;
import com.restaurant.app.core.common.CacheEvictionSupport;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.modules.company.api.CompanyPublicApi;
import com.restaurant.app.modules.company.api.OnboardingGuideProgressDto;
import com.restaurant.app.modules.company.api.PublicTenantMetadataDto;
import com.restaurant.app.modules.company.api.SystemProgramDto;
import com.restaurant.app.modules.company.api.TenantDto;
import com.restaurant.app.modules.company.api.TenantProgramsAndMenuDto;
import com.restaurant.app.modules.company.api.UpdateCompanyRequest;
import com.restaurant.app.modules.company.api.UpdateOnboardingGuideRequest;
import com.restaurant.app.modules.company.api.UpdateTenantMenuRequest;
import com.restaurant.app.modules.company.api.UpdateTenantProgramsRequest;
import com.restaurant.app.modules.company.api.UpdateVerticalProfileRequest;
import com.restaurant.app.modules.company.api.VerticalCapabilitiesDto;
import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import com.restaurant.app.modules.company.api.VerticalProfileDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
class CompanyServiceImpl implements CompanyPublicApi {

    private static final Pattern SAFE_STEP_KEY_PATTERN = Pattern.compile("^[a-z0-9_-]{1,64}$");

    private final TenantRepository tenantRepository;
    private final VerticalProfileCatalog verticalProfileCatalog;
    private final UserOnboardingProgressRepository onboardingProgressRepository;
    private final ProgramRegistryService programRegistryService;
    private final Cache<String, VerticalProfileDto> tenantVerticalProfileCache;
    private final ObjectMapper objectMapper = new ObjectMapper();

    CompanyServiceImpl(TenantRepository tenantRepository) {
        this(tenantRepository, new VerticalProfileCatalog(), null, null, null);
    }

    @Autowired
    CompanyServiceImpl(
        TenantRepository tenantRepository,
        ObjectProvider<VerticalProfileCatalog> catalogProvider,
        ObjectProvider<UserOnboardingProgressRepository> onboardingProgressProvider,
        ObjectProvider<ProgramRegistryService> programRegistryProvider,
        ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this(
            tenantRepository,
            catalogProvider.getIfAvailable(VerticalProfileCatalog::new),
            onboardingProgressProvider.getIfAvailable(),
            programRegistryProvider.getIfAvailable(),
            cacheManagerProvider
        );
    }

    private CompanyServiceImpl(
        TenantRepository tenantRepository,
        VerticalProfileCatalog verticalProfileCatalog,
        UserOnboardingProgressRepository onboardingProgressRepository,
        ProgramRegistryService programRegistryService,
        ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this.tenantRepository = tenantRepository;
        this.verticalProfileCatalog = verticalProfileCatalog;
        this.onboardingProgressRepository = onboardingProgressRepository;
        this.programRegistryService = programRegistryService;
        this.tenantVerticalProfileCache = CacheEvictionSupport.resolveOrFallback(
            cacheManagerProvider, CacheConfig.CACHE_TENANT_VERTICAL_PROFILE, 2_000, Duration.ofMinutes(5)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<TenantDto> listAllCompanies() {
        return tenantRepository.findAll().stream()
            .map(TenantDto::fromEntity)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TenantDto getCompany(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Empresa", tenantId));
        return TenantDto.fromEntity(tenant);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TenantDto> findCompanyById(UUID tenantId) {
        return tenantRepository.findById(tenantId).map(TenantDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TenantDto> findCompanyByNitOrTaxId(String nitOrTaxId) {
        if (nitOrTaxId == null || nitOrTaxId.isBlank()) {
            return Optional.empty();
        }
        return tenantRepository.findByNitOrTaxId(nitOrTaxId.trim()).map(TenantDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TenantDto> findCompanyBySlug(String slug) {
        return tenantRepository.findBySlug(slug).map(TenantDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PublicTenantMetadataDto> findPublicTenantBySlug(String slug) {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        return tenantRepository.findBySlug(slug.trim())
            .filter(Tenant::isActive)
            .map(t -> new PublicTenantMetadataDto(
                t.getSlug(),
                t.getLegalName(),
                t.getLogoUrl(),
                t.isActive(),
                t.getBusinessVertical()
            ));
    }

    @Override
    @Transactional
    public TenantDto updateCompany(UUID tenantId, UpdateCompanyRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Empresa", tenantId));

        String newSlug = Tenant.slugify(request.slug());
        tenantRepository.findBySlug(newSlug).ifPresent(other -> {
            if (!other.getId().equals(tenantId)) {
                throw new ResourceConflictException("El identificador slug '" + newSlug + "' ya se encuentra registrado por otra empresa.");
            }
        });

        String normalizedNit = (request.nitOrTaxId() != null && !request.nitOrTaxId().isBlank())
            ? request.nitOrTaxId().trim()
            : null;

        if (normalizedNit != null) {
            tenantRepository.findByNitOrTaxId(normalizedNit).ifPresent(other -> {
                if (!other.getId().equals(tenantId)) {
                    throw new ResourceConflictException("El NIT/identificación fiscal '" + normalizedNit + "' ya se encuentra registrado por otra empresa.");
                }
            });
        }

        tenant.setLegalName(request.legalName().trim());
        tenant.setNitOrTaxId(normalizedNit);
        tenant.setSlug(newSlug);
        if (request.logoUrl() != null) {
            tenant.setLogoUrl(request.logoUrl().isBlank() ? null : request.logoUrl().trim());
        }

        Tenant updated = tenantRepository.save(tenant);
        return TenantDto.fromEntity(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerticalProfileDto> listVerticalProfiles() {
        return verticalProfileCatalog.listAll();
    }

    @Override
    @Transactional(readOnly = true)
    public VerticalProfileDto getVerticalProfile(String verticalCode) {
        return verticalProfileCatalog.resolve(verticalCode);
    }

    @Override
    @Transactional(readOnly = true)
    public VerticalProfileDto getVerticalProfileForTenant(UUID tenantId) {
        if (tenantId == null) {
            throw new EntityNotFoundException("Empresa", null);
        }
        return tenantVerticalProfileCache.get(tenantId.toString(), ignored -> buildVerticalProfileForTenant(tenantId));
    }

    private VerticalProfileDto buildVerticalProfileForTenant(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Empresa", tenantId));
        VerticalProfileDto base = verticalProfileCatalog.resolve(tenant.getBusinessVertical());
        if (programRegistryService == null) {
            return base;
        }
        List<String> effectivePrograms = programRegistryService.resolveEffectiveProgramCodesForTenant(tenant);
        VerticalCapabilitiesDto derivedCapabilities = ProgramRegistryService.deriveCapabilities(effectivePrograms);
        List<VerticalMenuSectionDto> effectiveMenu = programRegistryService.findTenantMenuOverride(tenantId)
            .orElse(base.menuSections());
        return new VerticalProfileDto(
            base.code(),
            base.displayName(),
            base.description(),
            base.enabled(),
            base.comingSoon(),
            derivedCapabilities,
            base.labels(),
            base.defaultCancellationPolicy(),
            base.availableTemplates(),
            effectiveMenu,
            effectivePrograms,
            base.defaultPinnedApps()
        );
    }

    @Override
    @Transactional
    public VerticalProfileDto updateVerticalProfile(String verticalCode, UpdateVerticalProfileRequest request) {
        return verticalProfileCatalog.updateProfile(verticalCode, request);
    }

    @Override
    @Transactional
    public VerticalProfileDto resetVerticalMenu(String verticalCode) {
        return verticalProfileCatalog.resetMenu(verticalCode);
    }

    @Override
    @Transactional
    public List<SystemProgramDto> listSystemPrograms() {
        return requireProgramRegistry().listSystemPrograms();
    }

    @Override
    @Transactional
    public List<String> getVerticalProgramCodes(String verticalCode) {
        return requireProgramRegistry().getVerticalProgramCodes(verticalCode);
    }

    @Override
    @Transactional
    public List<String> updateVerticalPrograms(String verticalCode, List<String> programCodes) {
        return requireProgramRegistry().updateVerticalPrograms(verticalCode, programCodes);
    }

    @Override
    @Transactional
    public TenantProgramsAndMenuDto getTenantProgramsAndMenu(UUID tenantId) {
        return requireProgramRegistry().getTenantProgramsAndMenu(tenantId, verticalProfileCatalog);
    }

    @Override
    @Transactional
    public TenantProgramsAndMenuDto updateTenantPrograms(
        UUID tenantId,
        UpdateTenantProgramsRequest request,
        UUID actorAdminId
    ) {
        return requireProgramRegistry().updateTenantPrograms(tenantId, request, actorAdminId, verticalProfileCatalog);
    }

    @Override
    @Transactional
    public TenantProgramsAndMenuDto updateTenantMenuOverride(
        UUID tenantId,
        UpdateTenantMenuRequest request,
        UUID actorAdminId
    ) {
        return requireProgramRegistry().updateTenantMenuOverride(tenantId, request, actorAdminId, verticalProfileCatalog);
    }

    @Override
    @Transactional
    public TenantProgramsAndMenuDto resetTenantMenuOverride(UUID tenantId) {
        return requireProgramRegistry().resetTenantMenuOverride(tenantId, verticalProfileCatalog);
    }

    private ProgramRegistryService requireProgramRegistry() {
        if (programRegistryService == null) {
            throw new IllegalStateException("ProgramRegistryService no disponible en el contexto actual.");
        }
        return programRegistryService;
    }

    @Override
    @Transactional(readOnly = true)
    public OnboardingGuideProgressDto getOnboardingGuideProgress(UUID tenantId, UUID userId) {
        if (tenantId == null || userId == null) {
            throw new BadCredentialsException("Contexto de usuario y empresa requerido para consultar la guía inicial.");
        }
        if (onboardingProgressRepository == null) {
            return new OnboardingGuideProgressDto(List.of(), false, null);
        }
        return onboardingProgressRepository.findByTenantIdAndUserId(tenantId, userId)
            .map(entity -> new OnboardingGuideProgressDto(
                parseStepsJson(entity.getCompletedStepsJson()),
                entity.isDismissed(),
                entity.getUpdatedAt()
            ))
            .orElseGet(() -> new OnboardingGuideProgressDto(List.of(), false, null));
    }

    @Override
    @Transactional
    public OnboardingGuideProgressDto updateOnboardingGuideProgress(
        UUID tenantId,
        UUID userId,
        UpdateOnboardingGuideRequest request
    ) {
        if (tenantId == null || userId == null) {
            throw new BadCredentialsException("Contexto de usuario y empresa requerido para guardar la guía inicial.");
        }
        if (onboardingProgressRepository == null) {
            List<String> steps = sanitizeStepKeys(request != null ? request.completedSteps() : null);
            return new OnboardingGuideProgressDto(steps, request != null && Boolean.TRUE.equals(request.dismissed()), null);
        }

        UserOnboardingProgress entity = onboardingProgressRepository.findByTenantIdAndUserId(tenantId, userId)
            .orElseGet(() -> new UserOnboardingProgress(tenantId, userId));

        if (request != null && request.completedSteps() != null) {
            List<String> sanitized = sanitizeStepKeys(request.completedSteps());
            entity.setCompletedStepsJson(serializeStepsJson(sanitized));
        }
        if (request != null && request.dismissed() != null) {
            entity.setDismissed(request.dismissed());
        }

        UserOnboardingProgress saved = onboardingProgressRepository.save(entity);
        return new OnboardingGuideProgressDto(
            parseStepsJson(saved.getCompletedStepsJson()),
            saved.isDismissed(),
            saved.getUpdatedAt()
        );
    }

    private List<String> sanitizeStepKeys(List<String> rawSteps) {
        if (rawSteps == null || rawSteps.isEmpty()) {
            return List.of();
        }
        Set<String> clean = new LinkedHashSet<>();
        for (String step : rawSteps) {
            String trimmed = step != null ? step.trim() : "";
            if (!SAFE_STEP_KEY_PATTERN.matcher(trimmed).matches()) {
                throw new ValidationException("Identificador de hito inválido en la guía inicial.");
            }
            clean.add(trimmed);
            if (clean.size() > 20) {
                throw new ValidationException("La guía inicial admite como máximo 20 hitos registrados.");
            }
        }
        return new ArrayList<>(clean);
    }

    private List<String> parseStepsJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> parsed = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            return parsed != null ? List.copyOf(parsed) : List.of();
        } catch (Exception _) {
            return List.of();
        }
    }

    private String serializeStepsJson(List<String> steps) {
        try {
            return objectMapper.writeValueAsString(steps != null ? steps : List.of());
        } catch (Exception _) {
            return "[]";
        }
    }
}

package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CompanyPublicApi {

    List<TenantDto> listAllCompanies();

    TenantDto getCompany(UUID tenantId);

    Optional<TenantDto> findCompanyById(UUID tenantId);

    Optional<TenantDto> findCompanyByNitOrTaxId(String nitOrTaxId);

    Optional<TenantDto> findCompanyBySlug(String slug);

    Optional<PublicTenantMetadataDto> findPublicTenantBySlug(String slug);

    TenantDto updateCompany(UUID tenantId, UpdateCompanyRequest request);

    List<VerticalProfileDto> listVerticalProfiles();

    VerticalProfileDto getVerticalProfile(String verticalCode);

    VerticalProfileDto getVerticalProfileForTenant(UUID tenantId);

    VerticalProfileDto updateVerticalProfile(String verticalCode, UpdateVerticalProfileRequest request);

    VerticalProfileDto resetVerticalMenu(String verticalCode);

    List<SystemProgramDto> listSystemPrograms();

    List<String> getVerticalProgramCodes(String verticalCode);

    List<String> updateVerticalPrograms(String verticalCode, List<String> programCodes);

    TenantProgramsAndMenuDto getTenantProgramsAndMenu(UUID tenantId);

    TenantProgramsAndMenuDto updateTenantPrograms(UUID tenantId, UpdateTenantProgramsRequest request, UUID actorAdminId);

    TenantProgramsAndMenuDto updateTenantMenuOverride(UUID tenantId, UpdateTenantMenuRequest request, UUID actorAdminId);

    TenantProgramsAndMenuDto resetTenantMenuOverride(UUID tenantId);

    OnboardingGuideProgressDto getOnboardingGuideProgress(UUID tenantId, UUID userId);

    OnboardingGuideProgressDto updateOnboardingGuideProgress(UUID tenantId, UUID userId, UpdateOnboardingGuideRequest request);
}

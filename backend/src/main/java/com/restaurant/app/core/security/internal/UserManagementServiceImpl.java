package com.restaurant.app.core.security.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.entitlements.api.QuotaResource;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleBlockerDto;
import com.restaurant.app.core.lifecycle.api.LifecycleDependencyContributor;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.Role;
import com.restaurant.app.core.security.RolePermission;
import com.restaurant.app.core.security.RolePermissionRepository;
import com.restaurant.app.core.security.RolePermissionsChangedEvent;
import com.restaurant.app.core.security.RoleRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.UserBranch;
import com.restaurant.app.core.security.UserBranchRepository;
import com.restaurant.app.core.security.api.ChangePasswordRequest;
import com.restaurant.app.core.security.api.CreateUserRequest;
import com.restaurant.app.core.security.api.PasswordChangePolicyPort;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.UpdateProfileRequest;
import com.restaurant.app.core.security.api.UpdateUserRequest;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
class UserManagementServiceImpl implements UserPublicApi {

    private final AppUserRepository appUserRepository;
    private final BranchRepository branchRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final UserBranchRepository userBranchRepository;
    private final PasswordEncoder passwordEncoder;
    private final TenantEntitlementService tenantEntitlementService;
    private final SessionPublicApi sessionPublicApi;
    private final ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<TenantRepository> tenantRepositoryProvider;
    private final ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider;

    UserManagementServiceImpl(
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        UserBranchRepository userBranchRepository,
        PasswordEncoder passwordEncoder,
        TenantEntitlementService tenantEntitlementService,
        SessionPublicApi sessionPublicApi
    ) {
        this(
            appUserRepository,
            branchRepository,
            roleRepository,
            rolePermissionRepository,
            userBranchRepository,
            passwordEncoder,
            tenantEntitlementService,
            sessionPublicApi,
            null,
            null,
            null,
            null
        );
    }

    UserManagementServiceImpl(
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        UserBranchRepository userBranchRepository,
        PasswordEncoder passwordEncoder,
        TenantEntitlementService tenantEntitlementService,
        SessionPublicApi sessionPublicApi,
        ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider
    ) {
        this(
            appUserRepository,
            branchRepository,
            roleRepository,
            rolePermissionRepository,
            userBranchRepository,
            passwordEncoder,
            tenantEntitlementService,
            sessionPublicApi,
            passwordChangePolicyProvider,
            null,
            null,
            null
        );
    }

    UserManagementServiceImpl(
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        UserBranchRepository userBranchRepository,
        PasswordEncoder passwordEncoder,
        TenantEntitlementService tenantEntitlementService,
        SessionPublicApi sessionPublicApi,
        ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this(
            appUserRepository,
            branchRepository,
            roleRepository,
            rolePermissionRepository,
            userBranchRepository,
            passwordEncoder,
            tenantEntitlementService,
            sessionPublicApi,
            passwordChangePolicyProvider,
            eventPublisherProvider,
            null,
            null
        );
    }

    UserManagementServiceImpl(
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        UserBranchRepository userBranchRepository,
        PasswordEncoder passwordEncoder,
        TenantEntitlementService tenantEntitlementService,
        SessionPublicApi sessionPublicApi,
        ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<TenantRepository> tenantRepositoryProvider
    ) {
        this(
            appUserRepository,
            branchRepository,
            roleRepository,
            rolePermissionRepository,
            userBranchRepository,
            passwordEncoder,
            tenantEntitlementService,
            sessionPublicApi,
            passwordChangePolicyProvider,
            eventPublisherProvider,
            tenantRepositoryProvider,
            null
        );
    }

    @Autowired
    UserManagementServiceImpl(
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        UserBranchRepository userBranchRepository,
        PasswordEncoder passwordEncoder,
        TenantEntitlementService tenantEntitlementService,
        SessionPublicApi sessionPublicApi,
        ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<TenantRepository> tenantRepositoryProvider,
        ObjectProvider<List<LifecycleDependencyContributor>> contributorsProvider
    ) {
        this.appUserRepository = appUserRepository;
        this.branchRepository = branchRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userBranchRepository = userBranchRepository;
        this.passwordEncoder = passwordEncoder;
        this.tenantEntitlementService = tenantEntitlementService;
        this.sessionPublicApi = sessionPublicApi;
        this.passwordChangePolicyProvider = passwordChangePolicyProvider;
        this.eventPublisherProvider = eventPublisherProvider;
        this.tenantRepositoryProvider = tenantRepositoryProvider;
        this.contributorsProvider = contributorsProvider;
    }

    private PasswordChangePolicyPort resolvePolicyPort() {
        return passwordChangePolicyProvider != null ? passwordChangePolicyProvider.getIfAvailable() : null;
    }

    private void publishAudit(UUID tenantId, UUID branchId, String action, AuditSeverity severity, UUID targetUserId, java.util.Map<String, ?> details) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            UUID actorId = TenantContextHolder.getUserId();
            String actorUsername = TenantContextHolder.getContext().map(c -> c.username()).orElse(null);
            publisher.publishEvent(TenantAuditEvent.normal(
                tenantId,
                branchId,
                actorId,
                actorUsername,
                action,
                AuditCategory.RBAC,
                severity,
                "USER",
                targetUserId != null ? targetUserId.toString() : null,
                details,
                null,
                null
            ));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countUsersByTenant(UUID tenantId, boolean activeOnly) {
        return activeOnly
            ? appUserRepository.countByTenantIdAndIsActiveTrueAndDeletedAtIsNull(tenantId)
            : appUserRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSummaryDto> getUsersByTenant(UUID tenantId) {
        return appUserRepository.findByTenantIdAndDeletedAtIsNull(tenantId).stream()
            .map(this::toUserSummaryDto)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UserSummaryDto getUserById(UUID tenantId, UUID userId) {
        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));
        return toUserSummaryDto(user);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummaryDto> findUserSummary(UUID userId) {
        return appUserRepository.findById(userId)
            .filter(u -> !u.isDeleted())
            .map(this::toUserSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummaryDto> findByTenantIdAndUsername(UUID tenantId, String username) {
        return appUserRepository.findByTenantIdAndUsernameAndDeletedAtIsNull(tenantId, username)
            .map(this::toUserSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserActive(UUID userId) {
        return appUserRepository.findById(userId)
            .map(u -> u.isActive() && !u.isDeleted())
            .orElse(false);
    }

    @Override
    @Transactional
    public void seedDefaultRolesForTenant(UUID tenantId) {
        TenantRepository tenantRepo = tenantRepositoryProvider != null ? tenantRepositoryProvider.getIfAvailable() : null;
        String vertical = tenantRepo != null
            ? tenantRepo.findById(tenantId).map(Tenant::getBusinessVertical).orElse("RESTAURANT")
            : "RESTAURANT";
        seedDefaultRolesForTenant(tenantId, vertical);
    }

    @Override
    @Transactional
    public void seedDefaultRolesForTenant(UUID tenantId, String businessVertical) {
        createSystemRoleIfNotExists(tenantId, "ADMIN_TENANT", "Administrador de Empresa", "Acceso total a la administración de la empresa");
        createSystemRoleIfNotExists(tenantId, "BRANCH_MANAGER", "Gerente de Sucursal", "Gestión operativa, inventarios y caja de sucursal");
        createSystemRoleIfNotExists(tenantId, "CASHIER", "Cajero", "Operación de ventas y punto de venta");
        if (businessVertical == null || "RESTAURANT".equalsIgnoreCase(businessVertical.trim())) {
            createSystemRoleIfNotExists(tenantId, "KITCHEN", "Cocina", "Visualización de pedidos y preparación en cocina");
        }
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new RolePermissionsChangedEvent(tenantId, null));
        }
    }

    private void createSystemRoleIfNotExists(UUID tenantId, String code, String name, String description) {
        if (roleRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
            return;
        }
        Role role = roleRepository.save(new Role(tenantId, code, name, description, true));
        Set<String> permissions = SystemPermissions.getDefaultPermissionsForRole(code);
        for (String perm : permissions) {
            rolePermissionRepository.save(new RolePermission(tenantId, role.getId(), perm));
        }
    }

    @Override
    @Transactional
    public UserSummaryDto createUser(UUID tenantId, CreateUserRequest request) {
        long activeCount = appUserRepository.countByTenantIdAndIsActiveTrueAndDeletedAtIsNull(tenantId);
        tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.USERS, activeCount + 1);

        String username = request.username().trim();
        if (appUserRepository.existsByTenantIdAndUsernameAndDeletedAtIsNull(tenantId, username)) {
            throw new ResourceConflictException("El nombre de usuario '" + username + "' ya existe en esta empresa");
        }

        String roleCode = request.role().trim().toUpperCase();
        boolean isOnboardingOwner = "ADMIN_TENANT".equalsIgnoreCase(roleCode) && Boolean.FALSE.equals(request.mustChangePassword());
        PasswordChangePolicyPort policy = resolvePolicyPort();
        String email = request.email() != null && !request.email().isBlank() ? request.email().trim().toLowerCase() : null;
        if (!isOnboardingOwner && (policy == null || policy.isUserEmailRequired(tenantId)) && email == null) {
            throw new ValidationException("El correo electrónico es obligatorio según las políticas de seguridad de la empresa");
        }
        if (email != null && appUserRepository.existsByTenantIdAndEmailIgnoreCaseAndDeletedAtIsNull(tenantId, email)) {
            throw new ResourceConflictException("El correo electrónico '" + email + "' ya está registrado en esta empresa");
        }

        if (request.branchId() != null && !branchRepository.existsByTenantIdAndId(tenantId, request.branchId())) {
            throw new EntityNotFoundException("Sucursal no encontrada: " + request.branchId());
        }

        String passwordHash = passwordEncoder.encode(request.password());
        AppUser newUser = new AppUser(
            tenantId,
            request.branchId(),
            username,
            email,
            passwordHash,
            roleCode
        );
        if (request.fullName() != null && !request.fullName().isBlank()) {
            newUser.setFullName(request.fullName().trim());
        }
        if (request.phoneNumber() != null && !request.phoneNumber().isBlank()) {
            newUser.setPhoneNumber(request.phoneNumber().trim());
        }
        if (request.roleValidUntil() != null) {
            newUser.setRoleValidUntil(request.roleValidUntil());
        }
        roleRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, roleCode)
            .ifPresent(r -> newUser.setRoleId(r.getId()));
        newUser.setActive(true);
        boolean forcePasswordChange = request.mustChangePassword() != null
            ? request.mustChangePassword()
            : (policy == null || policy.isPasswordChangeEnforcedOnReset(tenantId));
        newUser.setMustChangePassword(forcePasswordChange);

        AppUser saved = appUserRepository.save(newUser);
        syncUserBranches(tenantId, saved.getId(), saved.getBranchId(), request.authorizedBranchIds());

        return toUserSummaryDto(saved);
    }

    @Override
    @Transactional
    public UserSummaryDto updateUser(UUID tenantId, UUID userId, UpdateUserRequest request) {
        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        String username = request.username().trim();
        if (!user.getUsername().equalsIgnoreCase(username) && appUserRepository.existsByTenantIdAndUsernameAndDeletedAtIsNull(tenantId, username)) {
            throw new ResourceConflictException("El nombre de usuario '" + username + "' ya existe en esta empresa");
        }

        PasswordChangePolicyPort policy = resolvePolicyPort();
        String email = request.email() != null && !request.email().isBlank() ? request.email().trim().toLowerCase() : null;
        if ((policy == null || policy.isUserEmailRequired(tenantId)) && email == null) {
            throw new ValidationException("El correo electrónico es obligatorio según las políticas de seguridad de la empresa");
        }
        if (email != null && (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(email))
            && appUserRepository.existsByTenantIdAndEmailIgnoreCaseAndDeletedAtIsNull(tenantId, email)) {
            throw new ResourceConflictException("El correo electrónico '" + email + "' ya está registrado en esta empresa");
        }

        if (request.branchId() != null && !branchRepository.existsByTenantIdAndId(tenantId, request.branchId())) {
            throw new EntityNotFoundException("Sucursal no encontrada: " + request.branchId());
        }

        String roleCode = request.role().trim().toUpperCase();
        user.setUsername(username);
        if (request.fullName() != null) {
            user.setFullName(request.fullName().isBlank() ? null : request.fullName().trim());
        }
        if (request.phoneNumber() != null) {
            user.setPhoneNumber(request.phoneNumber().isBlank() ? null : request.phoneNumber().trim());
        }
        user.setEmail(email);
        user.setRole(roleCode);
        roleRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, roleCode)
            .ifPresentOrElse(r -> user.setRoleId(r.getId()), () -> user.setRoleId(null));
        user.setBranchId(request.branchId());
        user.setRoleValidUntil(request.roleValidUntil());
        if (request.isActive() != null) {
            if (user.isActive() && Boolean.FALSE.equals(request.isActive())) {
                LifecycleImpactDto impact = evaluateUserLifecycleImpact(tenantId, userId, LifecycleAction.DISABLE);
                if (!impact.canProceed()) {
                    throw new BusinessRuleException(
                        impact.blockers().stream().map(LifecycleBlockerDto::message).collect(Collectors.joining(" "))
                    );
                }
            } else if (!user.isActive() && Boolean.TRUE.equals(request.isActive())) {
                long activeCount = appUserRepository.countByTenantIdAndIsActiveTrueAndDeletedAtIsNull(tenantId);
                tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.USERS, activeCount + 1);
            }
            user.setActive(request.isActive());
        }
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
            boolean forceOnReset = request.mustChangePassword() != null
                ? request.mustChangePassword()
                : (policy == null || policy.isPasswordChangeEnforcedOnReset(tenantId));
            user.setMustChangePassword(forceOnReset);
        } else if (request.mustChangePassword() != null) {
            user.setMustChangePassword(request.mustChangePassword());
        }

        AppUser updated = appUserRepository.save(user);
        if (Boolean.FALSE.equals(request.isActive())) {
            sessionPublicApi.revokeAllUserSessions(userId);
        }
        if (request.authorizedBranchIds() != null) {
            syncUserBranches(tenantId, updated.getId(), updated.getBranchId(), request.authorizedBranchIds());
        }

        return toUserSummaryDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateUserLifecycleImpact(UUID tenantId, UUID userId, LifecycleAction action) {
        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        String displayName = user.getFullName() != null && !user.getFullName().isBlank()
            ? user.getFullName() + " (@" + user.getUsername() + ")"
            : user.getUsername();

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.USER,
            user.getId(),
            displayName,
            action != null ? action : LifecycleAction.DELETE
        );

        UUID actorId = TenantContextHolder.getUserId();
        if (actorId != null && actorId.equals(userId)) {
            acc.addBlocker("SELF_OPERATION", "No puede pausar ni archivar su propio usuario activo.");
        }

        if ("ADMIN_TENANT".equalsIgnoreCase(user.getRole()) && user.isActive()) {
            long activeAdmins = appUserRepository.countByTenantIdAndRoleIgnoreCaseAndIsActiveTrueAndDeletedAtIsNull(
                tenantId,
                "ADMIN_TENANT"
            );
            if (activeAdmins <= 1) {
                acc.addBlocker(
                    "LAST_ACTIVE_ADMIN",
                    "No se puede pausar ni archivar el último administrador (ADMIN_TENANT) activo de la empresa."
                );
            }
        }

        List<LifecycleDependencyContributor> contributors = contributorsProvider != null
            ? contributorsProvider.getIfAvailable(List::of)
            : List.of();
        for (LifecycleDependencyContributor contributor : contributors) {
            contributor.contributeImpact(
                tenantId,
                LifecycleEntityType.USER,
                userId,
                action != null ? action : LifecycleAction.DELETE,
                acc
            );
        }

        return acc.build();
    }

    @Override
    @Transactional
    public UserSummaryDto toggleUserStatus(UUID tenantId, UUID userId, boolean isActive) {
        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        if (!isActive) {
            LifecycleImpactDto impact = evaluateUserLifecycleImpact(tenantId, userId, LifecycleAction.DISABLE);
            if (!impact.canProceed()) {
                throw new BusinessRuleException(
                    impact.blockers().stream().map(LifecycleBlockerDto::message).collect(Collectors.joining(" "))
                );
            }
        } else if (!user.isActive()) {
            long activeCount = appUserRepository.countByTenantIdAndIsActiveTrueAndDeletedAtIsNull(tenantId);
            tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.USERS, activeCount + 1);
        }

        user.setActive(isActive);
        AppUser updated = appUserRepository.save(user);
        if (!isActive) {
            sessionPublicApi.revokeAllUserSessions(userId);
        }
        publishAudit(tenantId, updated.getBranchId(), "USER_STATUS_TOGGLED", AuditSeverity.WARN, updated.getId(), java.util.Map.of("isActive", isActive, "username", updated.getUsername()));
        return toUserSummaryDto(updated);
    }

    @Override
    @Transactional
    public void archiveUser(UUID tenantId, UUID userId, LifecycleExecutionRequest request) {
        LifecycleImpactDto impact = evaluateUserLifecycleImpact(tenantId, userId, LifecycleAction.DELETE);
        if (!impact.canProceed()) {
            throw new BusinessRuleException(
                impact.blockers().stream().map(LifecycleBlockerDto::message).collect(Collectors.joining(" "))
            );
        }

        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        user.setActive(false);
        user.setDeletedAt(Instant.now());
        user.setDeletedBy(TenantContextHolder.getUserId());
        AppUser archived = appUserRepository.save(user);
        sessionPublicApi.revokeAllUserSessions(userId);
        publishAudit(tenantId, archived.getBranchId(), "USER_ARCHIVED", AuditSeverity.WARN, archived.getId(), java.util.Map.of("username", archived.getUsername()));
    }

    @Transactional(readOnly = true)
    List<AppUser> listArchivedUsers(UUID tenantId) {
        return appUserRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional(readOnly = true)
    Optional<String> findUserRestoreConflictReason(UUID tenantId, UUID userId) {
        AppUser archived = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNotNull(tenantId, userId)
            .orElse(null);
        if (archived == null) {
            return Optional.empty();
        }
        if (appUserRepository.existsByTenantIdAndUsernameAndDeletedAtIsNull(tenantId, archived.getUsername())) {
            return Optional.of("Ya existe un usuario activo con el username '" + archived.getUsername() + "'.");
        }
        if (archived.getEmail() != null && !archived.getEmail().isBlank()
            && appUserRepository.existsByTenantIdAndEmailIgnoreCaseAndDeletedAtIsNull(tenantId, archived.getEmail())) {
            return Optional.of("Ya existe un usuario activo con el correo '" + archived.getEmail() + "'.");
        }
        return Optional.empty();
    }

    @Transactional
    void restoreUser(UUID tenantId, UUID userId) {
        AppUser archived = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNotNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario archivado", userId));

        Optional<String> conflict = findUserRestoreConflictReason(tenantId, userId);
        if (conflict.isPresent()) {
            throw new ResourceConflictException(conflict.get());
        }

        archived.setDeletedAt(null);
        archived.setDeletedBy(null);
        archived.setActive(false);
        appUserRepository.save(archived);
        publishAudit(tenantId, archived.getBranchId(), "USER_RESTORED", AuditSeverity.INFO, archived.getId(), java.util.Map.of("username", archived.getUsername()));
    }

    @Override
    @Transactional
    public UserSummaryDto updateProfile(UUID tenantId, UUID userId, UpdateProfileRequest request) {
        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        String email = request.email() != null && !request.email().isBlank() ? request.email().trim().toLowerCase() : null;
        if (email != null && (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(email))
            && appUserRepository.existsByTenantIdAndEmailIgnoreCaseAndDeletedAtIsNull(tenantId, email)) {
            throw new ResourceConflictException("El correo electrónico ya se encuentra registrado por otro usuario");
        }

        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName().trim());
        }
        if (request.phoneNumber() != null) {
            user.setPhoneNumber(request.phoneNumber().isBlank() ? null : request.phoneNumber().trim());
        }
        user.setEmail(email);
        AppUser updated = appUserRepository.save(user);
        return toUserSummaryDto(updated);
    }

    @Override
    @Transactional
    public void changePassword(UUID tenantId, UUID userId, ChangePasswordRequest request) {
        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("La contraseña actual es incorrecta");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        appUserRepository.save(user);
        publishAudit(tenantId, user.getBranchId(), "USER_PASSWORD_CHANGED", AuditSeverity.INFO, user.getId(), java.util.Map.of("username", user.getUsername()));
    }

    @Override
    @Transactional
    public UserSummaryDto adminResetPassword(UUID tenantId, UUID userId, String newPassword) {
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 6) {
            throw new ValidationException("La nueva contraseña debe tener al menos 6 caracteres");
        }

        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(true);
        AppUser updated = appUserRepository.save(user);
        sessionPublicApi.revokeAllUserSessions(userId);
        publishAudit(tenantId, updated.getBranchId(), "USER_PASSWORD_ADMIN_RESET", AuditSeverity.WARN, updated.getId(), java.util.Map.of("username", updated.getUsername()));
        return toUserSummaryDto(updated);
    }

    @Override
    @Transactional
    public void updatePin(UUID tenantId, UUID userId, String pin) {
        if (pin == null || !pin.matches("^\\d{4,6}$")) {
            throw new ValidationException("El PIN debe contener entre 4 y 6 dígitos numéricos");
        }
        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        user.setPinHash(passwordEncoder.encode(pin));
        appUserRepository.save(user);
        publishAudit(tenantId, user.getBranchId(), "USER_PIN_UPDATED", AuditSeverity.WARN, user.getId(), java.util.Map.of("username", user.getUsername()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummaryDto> validateSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        return pinOwner(tenantId, branchId, pin, Set.of(
            SystemPermissions.FINANCE_SHIFTS_SUPERVISOR,
            SystemPermissions.FINANCE_EXPENSES_APPROVE,
            SystemPermissions.POS_VOID_ITEM));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummaryDto> validateShiftSupervisorPin(UUID tenantId, UUID branchId, String pin) {
        return pinOwner(tenantId, branchId, pin, Set.of(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR));
    }

    private Optional<UserSummaryDto> pinOwner(UUID tenantId, UUID branchId, String pin, Set<String> accepted) {
        if (pin == null || pin.isBlank()) {
            return Optional.empty();
        }
        List<AppUser> users = appUserRepository.findByTenantIdAndDeletedAtIsNull(tenantId);
        for (AppUser user : users) {
            if (!user.isActive() || user.getPinHash() == null || user.getPinHash().isBlank()) {
                continue;
            }
            if (passwordEncoder.matches(pin, user.getPinHash())) {
                String role = user.getRole();
                boolean isSupervisor = "SUPERADMIN".equalsIgnoreCase(role)
                    || "ADMIN_TENANT".equalsIgnoreCase(role)
                    || "BRANCH_MANAGER".equalsIgnoreCase(role);

                if (!isSupervisor && user.getRoleId() != null) {
                    List<String> permissions = rolePermissionRepository.findPermissionsByRoleId(user.getRoleId());
                    isSupervisor = permissions.stream().anyMatch(accepted::contains);
                }

                if (isSupervisor) {
                    if ("SUPERADMIN".equalsIgnoreCase(role) || "ADMIN_TENANT".equalsIgnoreCase(role)) {
                        return Optional.of(toUserSummaryDto(user));
                    }
                    if (branchId == null || (user.getBranchId() != null && user.getBranchId().equals(branchId))) {
                        return Optional.of(toUserSummaryDto(user));
                    }
                    boolean branchAuthorized = userBranchRepository.findByUserId(user.getId()).stream()
                        .anyMatch(ub -> ub.getBranchId().equals(branchId));
                    if (branchAuthorized) {
                        return Optional.of(toUserSummaryDto(user));
                    }
                }
            }
        }
        return Optional.empty();
    }

    @Override
    @Transactional
    public void recordLoginTimestamp(UUID userId) {
        if (userId == null) {
            return;
        }
        appUserRepository.findById(userId).ifPresent(user -> {
            user.setLastLoginAt(Instant.now());
            appUserRepository.save(user);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Instant> findFirstTenantLoginAt(UUID tenantId) {
        if (tenantId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(appUserRepository.findFirstLoginAtByTenantId(tenantId));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Instant> findFirstTenantLoginAtMap() {
        Map<UUID, Instant> map = new HashMap<>();
        for (Object[] row : appUserRepository.findFirstLoginAtGroupedByTenant()) {
            if (row[0] instanceof UUID tid && row[1] instanceof Instant ts) {
                map.put(tid, ts);
            }
        }
        return map;
    }

    private void syncUserBranches(UUID tenantId, UUID userId, UUID defaultBranchId, Set<UUID> authorizedBranchIds) {
        Set<UUID> toAssign = new LinkedHashSet<>();
        if (authorizedBranchIds != null) {
            toAssign.addAll(authorizedBranchIds);
        }
        if (defaultBranchId != null) {
            toAssign.add(defaultBranchId);
        }
        if (toAssign.isEmpty()) {
            return;
        }
        userBranchRepository.deleteByUserId(userId);
        userBranchRepository.flush();
        for (UUID bid : toAssign) {
            if (branchRepository.existsByTenantIdAndId(tenantId, bid)) {
                userBranchRepository.save(new UserBranch(tenantId, userId, bid));
            }
        }
    }

    private UserSummaryDto toUserSummaryDto(AppUser user) {
        Set<UUID> branches = userBranchRepository.findByUserId(user.getId()).stream()
            .map(UserBranch::getBranchId)
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (user.getBranchId() != null) {
            branches.add(user.getBranchId());
        }
        return UserSummaryDto.fromEntity(user, branches);
    }
}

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
        ObjectProvider<TenantRepository> tenantRepositoryProvider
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
            ? appUserRepository.countByTenantIdAndIsActiveTrue(tenantId)
            : appUserRepository.countByTenantId(tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSummaryDto> getUsersByTenant(UUID tenantId) {
        return appUserRepository.findByTenantId(tenantId).stream()
            .map(this::toUserSummaryDto)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UserSummaryDto getUserById(UUID tenantId, UUID userId) {
        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));
        return toUserSummaryDto(user);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummaryDto> findUserSummary(UUID userId) {
        return appUserRepository.findById(userId)
            .map(this::toUserSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserSummaryDto> findByTenantIdAndUsername(UUID tenantId, String username) {
        return appUserRepository.findByTenantIdAndUsername(tenantId, username)
            .map(this::toUserSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserActive(UUID userId) {
        return appUserRepository.findById(userId)
            .map(AppUser::isActive)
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
        if (roleRepository.findByTenantIdAndCode(tenantId, code).isPresent()) {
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
        long activeCount = appUserRepository.countByTenantIdAndIsActiveTrue(tenantId);
        tenantEntitlementService.assertQuotaAvailable(tenantId, QuotaResource.USERS, activeCount + 1);

        String username = request.username().trim();
        if (appUserRepository.existsByTenantIdAndUsername(tenantId, username)) {
            throw new ResourceConflictException("El nombre de usuario '" + username + "' ya existe en esta empresa");
        }

        String roleCode = request.role().trim().toUpperCase();
        boolean isOnboardingOwner = "ADMIN_TENANT".equalsIgnoreCase(roleCode) && Boolean.FALSE.equals(request.mustChangePassword());
        PasswordChangePolicyPort policy = resolvePolicyPort();
        String email = request.email() != null && !request.email().isBlank() ? request.email().trim().toLowerCase() : null;
        if (!isOnboardingOwner && (policy == null || policy.isUserEmailRequired(tenantId)) && email == null) {
            throw new ValidationException("El correo electrónico es obligatorio según las políticas de seguridad de la empresa");
        }
        if (email != null && appUserRepository.existsByTenantIdAndEmail(tenantId, email)) {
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
        roleRepository.findByTenantIdAndCode(tenantId, roleCode)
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
        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        String username = request.username().trim();
        if (!user.getUsername().equalsIgnoreCase(username) && appUserRepository.existsByTenantIdAndUsername(tenantId, username)) {
            throw new ResourceConflictException("El nombre de usuario '" + username + "' ya existe en esta empresa");
        }

        PasswordChangePolicyPort policy = resolvePolicyPort();
        String email = request.email() != null && !request.email().isBlank() ? request.email().trim().toLowerCase() : null;
        if ((policy == null || policy.isUserEmailRequired(tenantId)) && email == null) {
            throw new ValidationException("El correo electrónico es obligatorio según las políticas de seguridad de la empresa");
        }
        if (email != null && (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(email)) && appUserRepository.existsByTenantIdAndEmail(tenantId, email)) {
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
        roleRepository.findByTenantIdAndCode(tenantId, roleCode)
            .ifPresentOrElse(r -> user.setRoleId(r.getId()), () -> user.setRoleId(null));
        user.setBranchId(request.branchId());
        user.setRoleValidUntil(request.roleValidUntil());
        if (request.isActive() != null) {
            if (!user.isActive() && Boolean.TRUE.equals(request.isActive())) {
                long activeCount = appUserRepository.countByTenantIdAndIsActiveTrue(tenantId);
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
        if (request.authorizedBranchIds() != null) {
            syncUserBranches(tenantId, updated.getId(), updated.getBranchId(), request.authorizedBranchIds());
        }

        return toUserSummaryDto(updated);
    }

    @Override
    @Transactional
    public UserSummaryDto toggleUserStatus(UUID tenantId, UUID userId, boolean isActive) {
        if (!isActive && userId.equals(TenantContextHolder.getUserId())) {
            throw new BusinessRuleException("No puede desactivar su propio usuario activo");
        }

        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        if (!user.isActive() && isActive) {
            long activeCount = appUserRepository.countByTenantIdAndIsActiveTrue(tenantId);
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
    public UserSummaryDto updateProfile(UUID tenantId, UUID userId, UpdateProfileRequest request) {
        AppUser user = appUserRepository.findByTenantIdAndId(tenantId, userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        String email = request.email() != null && !request.email().isBlank() ? request.email().trim().toLowerCase() : null;
        if (email != null && (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(email)) && appUserRepository.existsByTenantIdAndEmail(tenantId, email)) {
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
        if (pin == null || pin.isBlank()) {
            return Optional.empty();
        }
        List<AppUser> users = appUserRepository.findByTenantId(tenantId);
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
                    isSupervisor = permissions.contains(SystemPermissions.FINANCE_SHIFTS_SUPERVISOR) ||
                        permissions.contains(SystemPermissions.FINANCE_EXPENSES_APPROVE) ||
                        permissions.contains(SystemPermissions.POS_VOID_ITEM);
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

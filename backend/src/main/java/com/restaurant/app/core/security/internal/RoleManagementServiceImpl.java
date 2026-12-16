package com.restaurant.app.core.security.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionOptionDto;
import com.restaurant.app.core.lifecycle.api.LifecycleResolutionStrategy;
import com.restaurant.app.core.security.AppUser;
import com.restaurant.app.core.security.AppUserRepository;
import com.restaurant.app.core.security.Role;
import com.restaurant.app.core.security.RolePermission;
import com.restaurant.app.core.security.RolePermissionRepository;
import com.restaurant.app.core.security.RolePermissionsChangedEvent;
import com.restaurant.app.core.security.RoleRepository;
import com.restaurant.app.core.security.SystemPermissions;
import com.restaurant.app.core.security.TenantContext;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.UserBranch;
import com.restaurant.app.core.security.UserBranchRepository;
import com.restaurant.app.core.security.api.RolePublicApi;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.TenantEffectivePermissionsPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
class RoleManagementServiceImpl implements RolePublicApi {

    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final AppUserRepository appUserRepository;
    private final BranchRepository branchRepository;
    private final UserBranchRepository userBranchRepository;
    private final SessionPublicApi sessionPublicApi;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<TenantEffectivePermissionsPort> effectivePermissionsPortProvider;

    RoleManagementServiceImpl(
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        UserBranchRepository userBranchRepository,
        SessionPublicApi sessionPublicApi,
        PasswordEncoder passwordEncoder
    ) {
        this(
            roleRepository,
            rolePermissionRepository,
            appUserRepository,
            branchRepository,
            userBranchRepository,
            sessionPublicApi,
            passwordEncoder,
            null,
            null
        );
    }

    RoleManagementServiceImpl(
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        UserBranchRepository userBranchRepository,
        SessionPublicApi sessionPublicApi,
        PasswordEncoder passwordEncoder,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this(
            roleRepository,
            rolePermissionRepository,
            appUserRepository,
            branchRepository,
            userBranchRepository,
            sessionPublicApi,
            passwordEncoder,
            eventPublisherProvider,
            null
        );
    }

    @Autowired
    RoleManagementServiceImpl(
        RoleRepository roleRepository,
        RolePermissionRepository rolePermissionRepository,
        AppUserRepository appUserRepository,
        BranchRepository branchRepository,
        UserBranchRepository userBranchRepository,
        SessionPublicApi sessionPublicApi,
        PasswordEncoder passwordEncoder,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<TenantEffectivePermissionsPort> effectivePermissionsPortProvider
    ) {
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.appUserRepository = appUserRepository;
        this.branchRepository = branchRepository;
        this.userBranchRepository = userBranchRepository;
        this.sessionPublicApi = sessionPublicApi;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisherProvider = eventPublisherProvider;
        this.effectivePermissionsPortProvider = effectivePermissionsPortProvider;
    }

    private void publishRolePermissionsChanged(UUID tenantId, String roleCode) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new RolePermissionsChangedEvent(tenantId, roleCode));
        }
    }

    private void publishAudit(UUID tenantId, String action, AuditSeverity severity, String targetType, String targetId, java.util.Map<String, ?> details) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            UUID actorId = TenantContextHolder.getUserId();
            String actorUsername = TenantContextHolder.getContext().map(TenantContext::username).orElse(null);
            publisher.publishEvent(TenantAuditEvent.normal(
                tenantId,
                TenantContextHolder.getBranchId(),
                actorId,
                actorUsername,
                action,
                AuditCategory.RBAC,
                severity,
                targetType,
                targetId,
                details,
                null,
                null
            ));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleDto> listRoles(UUID tenantId) {
        return roleRepository.findByTenantIdAndDeletedAtIsNull(tenantId).stream()
            .map(this::toRoleDto)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RoleDto> getRole(UUID tenantId, UUID roleId) {
        return roleRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, roleId)
            .map(this::toRoleDto);
    }

    @Override
    @Transactional
    public RoleDto createRole(UUID tenantId, CreateRoleRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new ValidationException("El nombre del rol es obligatorio");
        }

        String name = request.name().trim();
        String rawCode = (request.code() != null && !request.code().isBlank())
            ? request.code().trim()
            : name;
        String code = normalizeRoleCode(rawCode);

        if ("ADMIN_TENANT".equalsIgnoreCase(code) || "SUPERADMIN".equalsIgnoreCase(code)) {
            throw new BusinessRuleException("El código de rol '" + code + "' está reservado por el sistema y es inmutable");
        }

        if (roleRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
            throw new ResourceConflictException("Ya existe un rol con el código '" + code + "' en esta empresa");
        }

        Role role = new Role(tenantId, code, name, request.description(), false);
        role = roleRepository.save(role);

        Set<String> perms = sanitizePermissions(request.permissions(), tenantId);
        for (String perm : perms) {
            rolePermissionRepository.save(new RolePermission(tenantId, role.getId(), perm));
        }
        publishRolePermissionsChanged(tenantId, code);
        publishAudit(tenantId, "ROLE_CREATED", AuditSeverity.INFO, "ROLE", role.getId().toString(), java.util.Map.of("code", code, "permissionsCount", perms.size()));

        return new RoleDto(
            role.getId(),
            role.getTenantId(),
            role.getCode(),
            role.getName(),
            role.getDescription(),
            role.isSystem(),
            perms
        );
    }

    @Override
    @Transactional
    public RoleDto updateRole(UUID tenantId, UUID roleId, UpdateRoleRequest request) {
        Role role = roleRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, roleId)
            .orElseThrow(() -> new EntityNotFoundException("Rol", roleId));

        if ("ADMIN_TENANT".equalsIgnoreCase(role.getCode()) || "SUPERADMIN".equalsIgnoreCase(role.getCode())) {
            throw new BusinessRuleException("El rol '" + role.getCode() + "' es inmutable y no puede ser modificado ni restringido");
        }

        if (request.name() != null && !request.name().isBlank()) {
            role.setName(request.name().trim());
        }
        if (request.description() != null) {
            role.setDescription(request.description().trim());
        }
        role = roleRepository.save(role);

        if (request.permissions() != null) {
            Set<String> perms = sanitizePermissions(request.permissions(), tenantId);
            rolePermissionRepository.deleteByRoleId(role.getId());
            rolePermissionRepository.flush();
            for (String perm : perms) {
                rolePermissionRepository.save(new RolePermission(tenantId, role.getId(), perm));
            }
            publishRolePermissionsChanged(tenantId, role.getCode());
            publishAudit(tenantId, "ROLE_PERMISSIONS_UPDATED", AuditSeverity.WARN, "ROLE", role.getId().toString(), java.util.Map.of("code", role.getCode(), "permissionsCount", perms.size()));
        }

        return toRoleDto(role);
    }

    @Override
    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateRoleDeleteImpact(UUID tenantId, UUID roleId) {
        Role role = roleRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, roleId)
            .orElseThrow(() -> new EntityNotFoundException("Rol", roleId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.ROLE,
            role.getId(),
            role.getName() + " (" + role.getCode() + ")",
            LifecycleAction.DELETE
        );

        if ("ADMIN_TENANT".equalsIgnoreCase(role.getCode()) || "SUPERADMIN".equalsIgnoreCase(role.getCode()) || role.isSystem()) {
            acc.addBlocker(
                "SYSTEM_ROLE",
                "No está permitido archivar el rol nativo del sistema '" + role.getCode() + "'."
            );
            return acc.build();
        }

        List<AppUser> assignedUsers = findAssignedActiveUsers(tenantId, role);
        for (AppUser u : assignedUsers) {
            String displayName = u.getFullName() != null && !u.getFullName().isBlank()
                ? u.getFullName() + " (@" + u.getUsername() + ")"
                : u.getUsername();
            acc.addStrictDependent(
                LifecycleEntityType.USER.name(),
                u.getId(),
                displayName,
                "Usuario asignado a este rol" + (u.isActive() ? " (Activo)." : " (Pausado)."),
                "REASSIGN_TO"
            );
        }

        if (!assignedUsers.isEmpty()) {
            acc.addResolution(new LifecycleResolutionOptionDto(
                LifecycleResolutionStrategy.REASSIGN_TO,
                "Reasignar usuarios a otro rol y archivar",
                "Transfiere los usuarios asignados a otro rol activo antes de archivar este rol.",
                true,
                LifecycleEntityType.ROLE.name()
            ));
        }

        return acc.build();
    }

    @Override
    @Transactional
    public void deleteRole(UUID tenantId, UUID roleId, LifecycleExecutionRequest request) {
        Role role = roleRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, roleId)
            .orElseThrow(() -> new EntityNotFoundException("Rol", roleId));

        if ("ADMIN_TENANT".equalsIgnoreCase(role.getCode()) || "SUPERADMIN".equalsIgnoreCase(role.getCode()) || role.isSystem()) {
            throw new BusinessRuleException("No está permitido eliminar el rol nativo del sistema '" + role.getCode() + "'");
        }

        List<AppUser> assignedUsers = findAssignedActiveUsers(tenantId, role);
        if (!assignedUsers.isEmpty()) {
            if (request == null || request.resolution() != LifecycleResolutionStrategy.REASSIGN_TO || request.targetRoleId() == null) {
                throw new ResourceConflictException(
                    "No se puede archivar el rol '" + role.getName() + "' porque tiene " + assignedUsers.size() + " usuario(s) asignado(s). Selecciona un rol destino para reasignarlos."
                );
            }
            if (request.targetRoleId().equals(roleId)) {
                throw new ValidationException("El rol destino debe ser distinto al rol que se está archivando.");
            }
            Role targetRole = roleRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, request.targetRoleId())
                .orElseThrow(() -> new EntityNotFoundException("Rol destino", request.targetRoleId()));

            for (AppUser user : assignedUsers) {
                user.setRole(targetRole.getCode());
                user.setRoleId(targetRole.getId());
            }
            appUserRepository.saveAll(assignedUsers);
            publishRolePermissionsChanged(tenantId, targetRole.getCode());
        }

        role.setDeletedAt(Instant.now());
        role.setDeletedBy(TenantContextHolder.getUserId());
        roleRepository.save(role);
        publishRolePermissionsChanged(tenantId, role.getCode());
        publishAudit(tenantId, "ROLE_ARCHIVED", AuditSeverity.WARN, "ROLE", role.getId().toString(), java.util.Map.of("code", role.getCode()));
    }

    @Transactional(readOnly = true)
    List<Role> listArchivedRoles(UUID tenantId) {
        return roleRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional(readOnly = true)
    Optional<String> findRoleRestoreConflictReason(UUID tenantId, UUID roleId) {
        Role archived = roleRepository.findByTenantIdAndIdAndDeletedAtIsNotNull(tenantId, roleId)
            .orElse(null);
        if (archived == null) {
            return Optional.empty();
        }
        if (roleRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, archived.getCode()).isPresent()) {
            return Optional.of("Ya existe un rol activo con el código '" + archived.getCode() + "'.");
        }
        return Optional.empty();
    }

    @Transactional
    void restoreRole(UUID tenantId, UUID roleId) {
        Role archived = roleRepository.findByTenantIdAndIdAndDeletedAtIsNotNull(tenantId, roleId)
            .orElseThrow(() -> new EntityNotFoundException("Rol archivado", roleId));

        Optional<String> conflict = findRoleRestoreConflictReason(tenantId, roleId);
        if (conflict.isPresent()) {
            throw new ResourceConflictException(conflict.get());
        }

        archived.setDeletedAt(null);
        archived.setDeletedBy(null);
        roleRepository.save(archived);
        publishRolePermissionsChanged(tenantId, archived.getCode());
        publishAudit(tenantId, "ROLE_RESTORED", AuditSeverity.INFO, "ROLE", archived.getId().toString(), java.util.Map.of("code", archived.getCode()));
    }

    private List<AppUser> findAssignedActiveUsers(UUID tenantId, Role role) {
        Map<UUID, AppUser> byId = new LinkedHashMap<>();
        for (AppUser u : appUserRepository.findByTenantIdAndRoleIdAndDeletedAtIsNull(tenantId, role.getId())) {
            byId.put(u.getId(), u);
        }
        for (AppUser u : appUserRepository.findByTenantIdAndRoleIgnoreCaseAndDeletedAtIsNull(tenantId, role.getCode())) {
            byId.putIfAbsent(u.getId(), u);
        }
        return List.copyOf(byId.values());
    }

    @Override
    public List<PermissionCatalogItemDto> getPermissionsCatalog() {
        return SystemPermissions.getPermissionsCatalog();
    }

    @Override
    public List<PermissionCatalogItemDto> getPermissionsCatalog(UUID tenantId) {
        TenantEffectivePermissionsPort port = effectivePermissionsPortProvider != null
            ? effectivePermissionsPortProvider.getIfAvailable()
            : null;
        if (port == null || tenantId == null) {
            return SystemPermissions.getPermissionsCatalog();
        }
        Optional<Set<String>> allowedOpt = port.resolveAllowedPermissionsForTenant(tenantId);
        if (allowedOpt.isEmpty()) {
            return SystemPermissions.getPermissionsCatalog();
        }
        Set<String> allowed = allowedOpt.get();
        return SystemPermissions.getPermissionsCatalog().stream()
            .filter(item -> allowed.contains(item.code()))
            .toList();
    }

    @Override
    @Transactional
    public ResetPasswordResponse resetUserPassword(UUID callerId, UUID targetUserId, ResetPasswordRequest request) {
        if (request == null || request.resolvedPassword() == null || request.resolvedPassword().length() < 6) {
            throw new ValidationException("La contraseña temporal debe tener al menos 6 caracteres");
        }

        AppUser targetUser = appUserRepository.findById(targetUserId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", targetUserId));

        Optional<TenantContext> ctxOpt = TenantContextHolder.getContext();
        String callerRole;
        UUID callerTenantId;
        Set<UUID> callerBranches = Set.of();

        if (ctxOpt.isPresent()) {
            TenantContext ctx = ctxOpt.get();
            callerRole = ctx.role();
            callerTenantId = ctx.tenantId();
            callerBranches = ctx.authorizedBranchIds() != null ? ctx.authorizedBranchIds() : Set.of();
        } else if (callerId != null) {
            AppUser caller = appUserRepository.findById(callerId)
                .orElseThrow(() -> new UnauthorizedOperationException("Usuario solicitante no encontrado"));
            callerRole = caller.getRole();
            callerTenantId = caller.getTenantId();
        } else {
            throw new UnauthorizedOperationException("Se requiere sesión autenticada para resetear contraseñas");
        }

        if (!"SUPERADMIN".equalsIgnoreCase(callerRole) && !targetUser.getTenantId().equals(callerTenantId)) {
            throw new EntityNotFoundException("Usuario", targetUserId);
        }

        // Validación estricta de jerarquía (ADR-0010)
        if ("SUPERADMIN".equalsIgnoreCase(targetUser.getRole()) && !"SUPERADMIN".equalsIgnoreCase(callerRole)) {
            throw new UnauthorizedOperationException("No tiene privilegios para resetear la contraseña de un SUPERADMIN");
        }

        if ("BRANCH_MANAGER".equalsIgnoreCase(callerRole)) {
            if ("ADMIN_TENANT".equalsIgnoreCase(targetUser.getRole()) || "BRANCH_MANAGER".equalsIgnoreCase(targetUser.getRole())) {
                throw new UnauthorizedOperationException("Un Gerente de Sucursal no tiene jerarquía para resetear la contraseña de un " + targetUser.getRole());
            }
            if (!callerBranches.isEmpty() && targetUser.getBranchId() != null && !callerBranches.contains(targetUser.getBranchId())) {
                throw new UnauthorizedOperationException("El colaborador no pertenece a una sucursal bajo su supervisión");
            }
        } else if (!"ADMIN_TENANT".equalsIgnoreCase(callerRole) && !"SUPERADMIN".equalsIgnoreCase(callerRole)) {
            boolean hasWritePerm = ctxOpt.map(c -> c.hasPermission(SystemPermissions.USERS_WRITE)).orElse(false);
            if (!hasWritePerm || "ADMIN_TENANT".equalsIgnoreCase(targetUser.getRole())) {
                throw new UnauthorizedOperationException("No cuenta con jerarquía suficiente para resetear la contraseña de este usuario");
            }
        }

        targetUser.setPasswordHash(passwordEncoder.encode(request.resolvedPassword()));
        targetUser.setMustChangePassword(true);
        appUserRepository.save(targetUser);

        // Revocar sesiones activas del usuario objetivo por seguridad
        sessionPublicApi.revokeAllUserSessions(targetUserId);
        publishAudit(targetUser.getTenantId(), "USER_PASSWORD_RESET", AuditSeverity.WARN, "USER", targetUser.getId().toString(), java.util.Map.of("targetUsername", targetUser.getUsername()));

        return new ResetPasswordResponse(targetUser.getId(), true, Instant.now());
    }

    @Override
    @Transactional
    public void changeOwnPassword(UUID userId, ChangePasswordRequest request) {
        if (request == null || request.newPassword() == null || request.newPassword().length() < 6) {
            throw new ValidationException("La nueva contraseña debe tener al menos 6 caracteres");
        }

        AppUser user = appUserRepository.findById(userId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", userId));

        if (request.currentPassword() == null || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("La contraseña actual es incorrecta");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        appUserRepository.save(user);
    }

    @Override
    @Transactional
    public void assignUserBranches(UUID tenantId, UUID targetUserId, AssignBranchesRequest request) {
        AppUser user = appUserRepository.findByTenantIdAndIdAndDeletedAtIsNull(tenantId, targetUserId)
            .orElseThrow(() -> new EntityNotFoundException("Usuario", targetUserId));

        Set<UUID> branchIds = new LinkedHashSet<>();
        if (request != null && request.resolvedBranchIds() != null) {
            branchIds.addAll(request.resolvedBranchIds());
        }
        if (request != null && request.defaultBranchId() != null) {
            branchIds.add(request.defaultBranchId());
        }

        for (UUID bid : branchIds) {
            if (!branchRepository.existsByTenantIdAndId(tenantId, bid)) {
                throw new EntityNotFoundException("Sucursal", bid);
            }
        }

        UUID defaultBranch = (request != null && request.defaultBranchId() != null)
            ? request.defaultBranchId()
            : (!branchIds.isEmpty() ? branchIds.iterator().next() : user.getBranchId());

        user.setBranchId(defaultBranch);
        appUserRepository.save(user);

        userBranchRepository.deleteByUserId(targetUserId);
        userBranchRepository.flush();

        for (UUID bid : branchIds) {
            userBranchRepository.save(new UserBranch(tenantId, targetUserId, bid));
        }
    }

    private RoleDto toRoleDto(Role role) {
        Set<String> perms;
        if ("ADMIN_TENANT".equalsIgnoreCase(role.getCode()) || "SUPERADMIN".equalsIgnoreCase(role.getCode())) {
            perms = new LinkedHashSet<>(SystemPermissions.ALL_PERMISSIONS);
            perms.add("*");
        } else {
            perms = new LinkedHashSet<>(rolePermissionRepository.findPermissionsByRoleId(role.getId()));
        }
        return new RoleDto(
            role.getId(),
            role.getTenantId(),
            role.getCode(),
            role.getName(),
            role.getDescription(),
            role.isSystem(),
            perms
        );
    }

    private static String normalizeRoleCode(String input) {
        String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toUpperCase(Locale.ROOT)
            .replaceAll("[^A-Z0-9]+", "_")
            .replaceAll("^_+|_+$", "");
        return normalized.isBlank() ? "CUSTOM_ROLE" : normalized;
    }

    private Set<String> sanitizePermissions(Set<String> permissions, UUID tenantId) {
        if (permissions == null || permissions.isEmpty()) {
            return Set.of();
        }
        Set<String> clean = new LinkedHashSet<>();
        for (String p : permissions) {
            if (p != null && !p.isBlank() && !"*".equals(p.trim())) {
                clean.add(p.trim());
            }
        }
        TenantEffectivePermissionsPort port = effectivePermissionsPortProvider != null
            ? effectivePermissionsPortProvider.getIfAvailable()
            : null;
        if (port != null && tenantId != null && !clean.isEmpty()) {
            Optional<Set<String>> allowedOpt = port.resolveAllowedPermissionsForTenant(tenantId);
            if (allowedOpt.isPresent()) {
                Set<String> allowed = allowedOpt.get();
                for (String perm : clean) {
                    if (!allowed.contains(perm)) {
                        throw new ValidationException(
                            "El recurso '" + perm + "' no pertenece a los programas habilitados para esta empresa."
                        );
                    }
                }
            }
        }
        return clean;
    }
}

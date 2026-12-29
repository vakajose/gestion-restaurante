package com.restaurant.app.core.security;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.ImmediateSecurityAuditEvent;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.domain.Branch;
import com.restaurant.app.core.common.domain.Tenant;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.repository.BranchRepository;
import com.restaurant.app.core.common.repository.TenantRepository;
import com.restaurant.app.core.entitlements.api.TenantEntitlementService;
import com.restaurant.app.core.security.api.PasswordChangePolicyPort;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.TenantEffectivePermissionsPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final AppUserRepository appUserRepository;
    private final TenantRepository tenantRepository;
    private final BranchRepository branchRepository;
    private final UserBranchRepository userBranchRepository;
    private final RolePermissionService rolePermissionService;
    private final SessionPublicApi sessionPublicApi;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TenantEntitlementService tenantEntitlementService;
    private final ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;
    private final ObjectProvider<TenantEffectivePermissionsPort> effectivePermissionsPortProvider;
    private final long accessTokenExpirationSeconds;

    public AuthService(
        AppUserRepository appUserRepository,
        TenantRepository tenantRepository,
        BranchRepository branchRepository,
        UserBranchRepository userBranchRepository,
        RolePermissionService rolePermissionService,
        SessionPublicApi sessionPublicApi,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider,
        long accessTokenExpirationSeconds
    ) {
        this(
            appUserRepository,
            tenantRepository,
            branchRepository,
            userBranchRepository,
            rolePermissionService,
            sessionPublicApi,
            passwordEncoder,
            jwtService,
            tenantEntitlementService,
            passwordChangePolicyProvider,
            null,
            null,
            accessTokenExpirationSeconds
        );
    }

    @Autowired
    public AuthService(
        AppUserRepository appUserRepository,
        TenantRepository tenantRepository,
        BranchRepository branchRepository,
        UserBranchRepository userBranchRepository,
        RolePermissionService rolePermissionService,
        SessionPublicApi sessionPublicApi,
        PasswordEncoder passwordEncoder,
        JwtService jwtService,
        TenantEntitlementService tenantEntitlementService,
        ObjectProvider<PasswordChangePolicyPort> passwordChangePolicyProvider,
        ObjectProvider<ApplicationEventPublisher> eventPublisherProvider,
        ObjectProvider<TenantEffectivePermissionsPort> effectivePermissionsPortProvider,
        @Value("${restaurant.security.jwt.expiration-seconds:900}") long accessTokenExpirationSeconds
    ) {
        this.appUserRepository = appUserRepository;
        this.tenantRepository = tenantRepository;
        this.branchRepository = branchRepository;
        this.userBranchRepository = userBranchRepository;
        this.rolePermissionService = rolePermissionService;
        this.sessionPublicApi = sessionPublicApi;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tenantEntitlementService = tenantEntitlementService;
        this.passwordChangePolicyProvider = passwordChangePolicyProvider;
        this.eventPublisherProvider = eventPublisherProvider;
        this.effectivePermissionsPortProvider = effectivePermissionsPortProvider;
        this.accessTokenExpirationSeconds = accessTokenExpirationSeconds;
    }

    private Set<String> intersectTenantEffectivePermissions(UUID tenantId, Set<String> rawPermissions) {
        TenantEffectivePermissionsPort port = effectivePermissionsPortProvider != null
            ? effectivePermissionsPortProvider.getIfAvailable()
            : null;
        if (port == null || tenantId == null) {
            return rawPermissions;
        }
        return port.filterEffectivePermissions(tenantId, rawPermissions);
    }

    private void publishImmediateAudit(TenantAuditEvent event) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(new ImmediateSecurityAuditEvent(event));
        }
    }

    private void publishNormalAudit(TenantAuditEvent event) {
        ApplicationEventPublisher publisher = eventPublisherProvider != null ? eventPublisherProvider.getIfAvailable() : null;
        if (publisher != null) {
            publisher.publishEvent(event);
        }
    }

    private boolean isEffectiveMustChangePassword(AppUser user) {
        if (!user.isMustChangePassword()) {
            return false;
        }
        PasswordChangePolicyPort policy = passwordChangePolicyProvider != null
            ? passwordChangePolicyProvider.getIfAvailable()
            : null;
        return policy == null || policy.isPasswordChangeEnforcedOnReset(user.getTenantId());
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        return login(request, "127.0.0.1", "Web Client");
    }

    @Transactional
    public LoginResponse login(LoginRequest request, String ipAddress, String userAgent) {
        String login = request.login().trim();

        Tenant tenant;
        if (request.tenantIdentifier() != null && !request.tenantIdentifier().isBlank()) {
            tenant = tenantRepository.findByIdentifier(request.tenantIdentifier().trim())
                .orElseThrow(() -> new BadCredentialsException("Empresa no encontrada con identificador: " + request.tenantIdentifier()));
        } else {
            // Compatibilidad hacia atrás si no se envía tenantIdentifier
            AppUser tempUser = appUserRepository.findByUsernameOrEmail(login)
                .orElseThrow(() -> new BadCredentialsException("Credenciales inválidas"));
            tenant = tenantRepository.findById(tempUser.getTenantId())
                .orElseThrow(() -> new BadCredentialsException("Empresa no encontrada"));
        }

        AppUser user = appUserRepository.findByTenantIdAndUsernameOrEmail(tenant.getId(), login)
            .orElseThrow(() -> {
                publishImmediateAudit(TenantAuditEvent.critical(
                    tenant.getId(),
                    null,
                    null,
                    login,
                    "LOGIN_FAILED",
                    AuditCategory.SECURITY,
                    AuditSeverity.WARN,
                    "USER",
                    login,
                    java.util.Map.of("reason", "USER_NOT_FOUND"),
                    ipAddress,
                    userAgent
                ));
                return new BadCredentialsException("Credenciales inválidas");
            });

        if (!user.isActive() || user.isDeleted()) {
            publishImmediateAudit(TenantAuditEvent.critical(
                tenant.getId(),
                user.getBranchId(),
                user.getId(),
                user.getUsername(),
                "LOGIN_FAILED",
                AuditCategory.SECURITY,
                AuditSeverity.WARN,
                "USER",
                user.getId().toString(),
                java.util.Map.of("reason", "USER_INACTIVE"),
                ipAddress,
                userAgent
            ));
            throw new BadCredentialsException("El usuario se encuentra inactivo");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            publishImmediateAudit(TenantAuditEvent.critical(
                tenant.getId(),
                user.getBranchId(),
                user.getId(),
                user.getUsername(),
                "LOGIN_FAILED",
                AuditCategory.SECURITY,
                AuditSeverity.WARN,
                "USER",
                user.getId().toString(),
                java.util.Map.of("reason", "INVALID_PASSWORD"),
                ipAddress,
                userAgent
            ));
            throw new BadCredentialsException("Credenciales inválidas");
        }

        // Validación de vigencia temporal del rol (ADR-0010)
        if (user.getRoleValidUntil() != null && user.getRoleValidUntil().isBefore(Instant.now())) {
            publishImmediateAudit(TenantAuditEvent.critical(
                tenant.getId(),
                user.getBranchId(),
                user.getId(),
                user.getUsername(),
                "LOGIN_FAILED",
                AuditCategory.SECURITY,
                AuditSeverity.WARN,
                "USER",
                user.getId().toString(),
                java.util.Map.of("reason", "ROLE_EXPIRED"),
                ipAddress,
                userAgent
            ));
            throw new BadCredentialsException("Tu rol temporal ha expirado. Contacta a tu administrador.");
        }

        // Evalúa bloqueo TOTAL (permite login en POS_AND_SHIFT_ONLY para consulta y regularización)
        tenantEntitlementService.assertLoginAllowed(tenant.getId());

        Set<String> permissions;
        if ("ADMIN_TENANT".equalsIgnoreCase(user.getRole()) || "SUPERADMIN".equalsIgnoreCase(user.getRole())) {
            permissions = new LinkedHashSet<>(SystemPermissions.ALL_PERMISSIONS);
            permissions.add("*");
        } else {
            Set<String> rolePerms = rolePermissionService.getPermissionsForRole(tenant.getId(), user.getRole());
            permissions = intersectTenantEffectivePermissions(tenant.getId(), rolePerms);
        }

        // Resolución de sucursales autorizadas (user_branches + default branch)
        Set<UUID> authorizedBranchIds;
        UUID effectiveBranchId = user.getBranchId();

        if ("ADMIN_TENANT".equalsIgnoreCase(user.getRole()) || "SUPERADMIN".equalsIgnoreCase(user.getRole())) {
            List<Branch> tenantBranches = branchRepository.findByTenantId(tenant.getId());
            authorizedBranchIds = tenantBranches.stream().map(Branch::getId).collect(Collectors.toCollection(LinkedHashSet::new));
            if (effectiveBranchId == null && !tenantBranches.isEmpty()) {
                effectiveBranchId = tenantBranches.getFirst().getId();
            }
        } else {
            Set<UUID> assignedBranches = userBranchRepository.findByUserId(user.getId()).stream()
                .map(UserBranch::getBranchId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
            if (user.getBranchId() != null) {
                assignedBranches.add(user.getBranchId());
            }
            if (effectiveBranchId == null && !assignedBranches.isEmpty()) {
                effectiveBranchId = assignedBranches.iterator().next();
            }
            authorizedBranchIds = assignedBranches;
        }

        String token = jwtService.generateToken(
            user.getId(),
            user.getUsername(),
            user.getRole(),
            user.getTenantId(),
            effectiveBranchId,
            tenant.getSlug(),
            permissions,
            authorizedBranchIds
        );

        String refreshToken = sessionPublicApi.issueRefreshToken(tenant.getId(), user.getId(), ipAddress, userAgent);
        user.setLastLoginAt(Instant.now());
        appUserRepository.save(user);

        publishNormalAudit(TenantAuditEvent.normal(
            tenant.getId(),
            effectiveBranchId,
            user.getId(),
            user.getUsername(),
            "LOGIN_SUCCESS",
            AuditCategory.SESSION,
            AuditSeverity.INFO,
            "USER",
            user.getId().toString(),
            java.util.Map.of("role", user.getRole()),
            ipAddress,
            userAgent
        ));

        UserDto userDto = new UserDto(
            user.getId(),
            user.getUsername(),
            user.getFullName(),
            user.getEmail(),
            user.getPhoneNumber(),
            user.getRole(),
            user.getTenantId(),
            effectiveBranchId,
            tenant.getSlug(),
            permissions,
            authorizedBranchIds,
            user.getRoleValidUntil(),
            isEffectiveMustChangePassword(user)
        );

        return LoginResponse.bearer(token, refreshToken, accessTokenExpirationSeconds, userDto);
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser() {
        TenantContext context = TenantContextHolder.getContext()
            .orElseThrow(() -> new BadCredentialsException("No hay una sesión de usuario activa"));

        Set<String> permissions = context.permissions() != null
            ? context.permissions()
            : intersectTenantEffectivePermissions(
                context.tenantId(),
                rolePermissionService.getPermissionsForRole(context.tenantId(), context.role())
            );

        Set<UUID> authorizedBranchIds = context.authorizedBranchIds() != null
            ? context.authorizedBranchIds()
            : Collections.emptySet();

        return appUserRepository.findById(context.userId())
            .map(u -> new UserDto(
                u.getId(),
                u.getUsername(),
                u.getFullName(),
                u.getEmail(),
                u.getPhoneNumber(),
                u.getRole(),
                context.tenantId(),
                context.branchId() != null ? context.branchId() : u.getBranchId(),
                context.tenantSlug(),
                permissions,
                authorizedBranchIds,
                u.getRoleValidUntil(),
                isEffectiveMustChangePassword(u)
            ))
            .orElseGet(() -> new UserDto(
                context.userId(),
                context.username(),
                null,
                null,
                null,
                context.role(),
                context.tenantId(),
                context.branchId(),
                context.tenantSlug(),
                permissions,
                authorizedBranchIds,
                null,
                false
            ));
    }
}

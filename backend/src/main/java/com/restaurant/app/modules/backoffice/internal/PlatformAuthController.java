package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.security.RefreshTokenCookieHelper;
import com.restaurant.app.core.security.RefreshTokenCookieHelper.TokenResolution;
import com.restaurant.app.modules.backoffice.internal.PlatformAuthService.ChangePasswordRequest;
import com.restaurant.app.modules.backoffice.internal.PlatformAuthService.LoginRequest;
import com.restaurant.app.modules.backoffice.internal.PlatformAuthService.LogoutRequest;
import com.restaurant.app.modules.backoffice.internal.PlatformAuthService.PlatformAuthResponse;
import com.restaurant.app.modules.backoffice.internal.PlatformAuthService.RefreshRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/backoffice/auth")
class PlatformAuthController {

    private final PlatformAuthService platformAuthService;
    private final RefreshTokenCookieHelper cookieHelper;

    PlatformAuthController(PlatformAuthService platformAuthService) {
        this(platformAuthService, null);
    }

    @Autowired
    PlatformAuthController(
        PlatformAuthService platformAuthService,
        ObjectProvider<RefreshTokenCookieHelper> cookieHelperProvider
    ) {
        this.platformAuthService = platformAuthService;
        this.cookieHelper = cookieHelperProvider != null ? cookieHelperProvider.getIfAvailable() : null;
    }

    @PostMapping("/login")
    ResponseEntity<PlatformAuthResponse> login(
        @RequestBody LoginRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        PlatformAuthResponse response = platformAuthService.login(
            request,
            PlatformAuditService.resolveClientIp(servletRequest),
            servletRequest.getHeader("User-Agent")
        );
        if (cookieHelper != null && response.refreshToken() != null) {
            cookieHelper.addBackofficeRefreshCookie(servletResponse, response.refreshToken());
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    ResponseEntity<PlatformAuthResponse> refresh(
        @RequestBody(required = false) RefreshRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        String bodyToken = request != null ? request.refreshToken() : null;
        TokenResolution resolved = cookieHelper != null
            ? cookieHelper.resolveToken(servletRequest, RefreshTokenCookieHelper.BACKOFFICE_COOKIE_NAME, bodyToken)
            : new TokenResolution(bodyToken, false);

        if (resolved.fromCookie() && cookieHelper != null) {
            cookieHelper.validateCookieCsrf(servletRequest);
        }

        PlatformAuthResponse response = platformAuthService.refresh(
            new RefreshRequest(resolved.token()),
            PlatformAuditService.resolveClientIp(servletRequest),
            servletRequest.getHeader("User-Agent")
        );
        if (cookieHelper != null && response.refreshToken() != null) {
            cookieHelper.addBackofficeRefreshCookie(servletResponse, response.refreshToken());
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    ResponseEntity<Map<String, String>> logout(
        @RequestBody(required = false) LogoutRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        String bodyToken = request != null ? request.refreshToken() : null;
        TokenResolution resolved = cookieHelper != null
            ? cookieHelper.resolveToken(servletRequest, RefreshTokenCookieHelper.BACKOFFICE_COOKIE_NAME, bodyToken)
            : new TokenResolution(bodyToken, false);

        if (resolved.fromCookie() && cookieHelper != null) {
            cookieHelper.validateCookieCsrf(servletRequest);
        }

        platformAuthService.logout(resolved.token());
        if (cookieHelper != null) {
            cookieHelper.clearBackofficeRefreshCookie(servletResponse);
        }
        return ResponseEntity.ok(Map.of("message", "Sesión de plataforma cerrada exitosamente"));
    }

    @PostMapping("/change-password")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<PlatformPrincipal> changeOwnPassword(
        @AuthenticationPrincipal PlatformPrincipal principal,
        @RequestBody ChangePasswordRequest request
    ) {
        return ResponseEntity.ok(platformAuthService.changeOwnPassword(principal.adminId(), request));
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<PlatformPrincipal> me(@AuthenticationPrincipal PlatformPrincipal principal) {
        return ResponseEntity.ok(platformAuthService.getProfile(principal.adminId()));
    }

    @GetMapping("/password-policy")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<PlatformPasswordPolicyService.PasswordPolicyDto> getPasswordPolicy() {
        return ResponseEntity.ok(platformAuthService.getPasswordPolicy());
    }
}

package com.restaurant.app.core.security;

import com.restaurant.app.core.common.ClientIpResolver;
import com.restaurant.app.core.security.PasswordResetService.ConfirmPasswordResetRequest;
import com.restaurant.app.core.security.PasswordResetService.ConfirmPasswordResetResponse;
import com.restaurant.app.core.security.PasswordResetService.ForgotPasswordRequest;
import com.restaurant.app.core.security.PasswordResetService.ForgotPasswordResponse;
import com.restaurant.app.core.security.RefreshTokenCookieHelper.TokenResolution;
import com.restaurant.app.core.security.api.RolePublicApi;
import com.restaurant.app.core.security.api.RolePublicApi.ChangePasswordRequest;
import com.restaurant.app.core.security.api.SessionPublicApi;
import com.restaurant.app.core.security.api.SessionPublicApi.ActiveSessionDto;
import com.restaurant.app.core.security.api.SessionPublicApi.LogoutRequest;
import com.restaurant.app.core.security.api.SessionPublicApi.RefreshRequest;
import com.restaurant.app.core.security.api.SessionPublicApi.RefreshResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionPublicApi sessionPublicApi;
    private final RolePublicApi rolePublicApi;
    private final RefreshTokenCookieHelper cookieHelper;
    private final PasswordResetService passwordResetService;

    public AuthController(
        AuthService authService,
        SessionPublicApi sessionPublicApi,
        RolePublicApi rolePublicApi
    ) {
        this(authService, sessionPublicApi, rolePublicApi, null, null);
    }

    @Autowired
    public AuthController(
        AuthService authService,
        SessionPublicApi sessionPublicApi,
        RolePublicApi rolePublicApi,
        ObjectProvider<RefreshTokenCookieHelper> cookieHelperProvider,
        ObjectProvider<PasswordResetService> passwordResetServiceProvider
    ) {
        this.authService = authService;
        this.sessionPublicApi = sessionPublicApi;
        this.rolePublicApi = rolePublicApi;
        this.cookieHelper = cookieHelperProvider != null ? cookieHelperProvider.getIfAvailable() : null;
        this.passwordResetService = passwordResetServiceProvider != null ? passwordResetServiceProvider.getIfAvailable() : null;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        String ipAddress = resolveClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        LoginResponse response = authService.login(request, ipAddress, userAgent);
        if (cookieHelper != null && response.refreshToken() != null) {
            cookieHelper.addErpRefreshCookie(servletResponse, response.refreshToken());
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<RefreshResponse> refresh(
        @RequestBody(required = false) RefreshRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        String bodyToken = request != null ? request.refreshToken() : null;
        TokenResolution resolved = cookieHelper != null
            ? cookieHelper.resolveToken(servletRequest, RefreshTokenCookieHelper.ERP_COOKIE_NAME, bodyToken)
            : new TokenResolution(bodyToken, false);

        if (resolved.fromCookie() && cookieHelper != null) {
            cookieHelper.validateCookieCsrf(servletRequest);
        }

        String ipAddress = resolveClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        RefreshResponse response = sessionPublicApi.refreshSession(
            new RefreshRequest(resolved.token()),
            ipAddress,
            userAgent
        );
        if (cookieHelper != null && response.refreshToken() != null) {
            cookieHelper.addErpRefreshCookie(servletResponse, response.refreshToken());
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
        @RequestBody(required = false) LogoutRequest request,
        HttpServletRequest servletRequest,
        HttpServletResponse servletResponse
    ) {
        String bodyToken = request != null ? request.refreshToken() : null;
        TokenResolution resolved = cookieHelper != null
            ? cookieHelper.resolveToken(servletRequest, RefreshTokenCookieHelper.ERP_COOKIE_NAME, bodyToken)
            : new TokenResolution(bodyToken, false);

        if (resolved.fromCookie() && cookieHelper != null) {
            cookieHelper.validateCookieCsrf(servletRequest);
        }

        sessionPublicApi.revokeCurrentSession(resolved.token());
        if (cookieHelper != null) {
            cookieHelper.clearErpRefreshCookie(servletResponse);
        }
        return ResponseEntity.ok(Map.of("message", "Sesión cerrada exitosamente"));
    }

    @PostMapping("/revoke-all")
    public ResponseEntity<Map<String, String>> revokeAllSessions(HttpServletResponse servletResponse) {
        UUID userId = TenantContextHolder.getUserId();
        sessionPublicApi.revokeAllUserSessions(userId);
        if (cookieHelper != null) {
            cookieHelper.clearErpRefreshCookie(servletResponse);
        }
        return ResponseEntity.ok(Map.of("message", "Todas las sesiones activas han sido revocadas"));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<ActiveSessionDto>> listActiveSessions(
        @RequestParam(value = "currentRefreshToken", required = false) String currentRefreshToken,
        @RequestHeader(value = "X-Refresh-Token", required = false) String headerRefreshToken,
        HttpServletRequest servletRequest
    ) {
        UUID userId = TenantContextHolder.getUserId();
        String tokenToMatch = currentRefreshToken != null ? currentRefreshToken : headerRefreshToken;
        if (tokenToMatch == null && cookieHelper != null) {
            tokenToMatch = cookieHelper.extractCookie(servletRequest, RefreshTokenCookieHelper.ERP_COOKIE_NAME)
                .orElse(null);
        }
        return ResponseEntity.ok(sessionPublicApi.listActiveSessions(userId, tokenToMatch));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> revokeSession(@PathVariable("sessionId") UUID sessionId) {
        UUID userId = TenantContextHolder.getUserId();
        sessionPublicApi.revokeSessionById(userId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changeOwnPassword(
        @Valid @RequestBody ChangePasswordRequest request
    ) {
        UUID userId = TenantContextHolder.getUserId();
        rolePublicApi.changeOwnPassword(userId, request);
        return ResponseEntity.ok(Map.of("message", "Contraseña actualizada exitosamente"));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
        @Valid @RequestBody ForgotPasswordRequest request,
        HttpServletRequest servletRequest
    ) {
        if (passwordResetService == null) {
            throw new IllegalStateException("Servicio de recuperación de contraseña no disponible");
        }
        String ipAddress = resolveClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        return ResponseEntity.ok(passwordResetService.requestPasswordReset(request, ipAddress, userAgent));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ConfirmPasswordResetResponse> resetPassword(
        @Valid @RequestBody ConfirmPasswordResetRequest request,
        HttpServletRequest servletRequest
    ) {
        if (passwordResetService == null) {
            throw new IllegalStateException("Servicio de recuperación de contraseña no disponible");
        }
        String ipAddress = resolveClientIp(servletRequest);
        String userAgent = servletRequest.getHeader("User-Agent");
        return ResponseEntity.ok(passwordResetService.confirmPasswordReset(request, ipAddress, userAgent));
    }

    @GetMapping("/me")
    public ResponseEntity<UserDto> me() {
        UserDto user = authService.getCurrentUser();
        return ResponseEntity.ok(user);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentials(BadCredentialsException ex) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
            HttpStatus.UNAUTHORIZED,
            ex.getMessage()
        );
        problemDetail.setTitle("Authentication Failure");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problemDetail);
    }

    private String resolveClientIp(HttpServletRequest request) {
        return ClientIpResolver.resolve(request);
    }
}

package com.restaurant.app.core.security.ratelimit;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.AuditSeverity;
import com.restaurant.app.core.audit.api.ImmediateSecurityAuditEvent;
import com.restaurant.app.core.audit.api.TenantAuditEvent;
import com.restaurant.app.core.common.ClientIpResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/**
 * Filtro de Rate Limiting adaptativo sobre endpoints sensibles de autenticación y onboarding.
 * - Login ERP/Backoffice: cubeta compuesta {@code (IP + tenant/cuenta)} (no bloquea NAT de sucursales)
 *   + techo amplio por IP.
 * - Refresh, Onboarding y Check-Slug: cubetas dedicadas por IP.
 * Devuelve {@code 429 Too Many Requests} + {@code Retry-After} + {@code ProblemDetail} RFC 7807.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_LOGIN_PEEK_BYTES = 8 * 1024;

    private final RateLimiterPort rateLimiter;
    private final RateLimitSettingsResolver settingsResolver;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public AuthRateLimitFilter(
        RateLimiterPort rateLimiter,
        RateLimitSettingsResolver settingsResolver,
        ObjectMapper objectMapper,
        ApplicationEventPublisher eventPublisher
    ) {
        this.rateLimiter = rateLimiter;
        this.settingsResolver = settingsResolver;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {
        if (!settingsResolver.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String method = request.getMethod();
        String clientIp = ClientIpResolver.resolve(request);

        if (HttpMethod.POST.matches(method)
            && ("/api/v1/auth/login".equals(path) || "/api/v1/backoffice/auth/login".equals(path))) {
            HttpServletRequest requestToUse = request;
            String accountIdentifier = "_unknown";
            String tenantScope = "/api/v1/backoffice/auth/login".equals(path) ? "BACKOFFICE" : "DEFAULT";

            if (request.getContentLengthLong() <= MAX_LOGIN_PEEK_BYTES) {
                CachedBodyHttpServletRequest wrapped = new CachedBodyHttpServletRequest(request, MAX_LOGIN_PEEK_BYTES);
                requestToUse = wrapped;
                LoginPeek peek = extractLoginPeek(wrapped.getCachedBody());
                if (peek.login() != null && !peek.login().isBlank()) {
                    accountIdentifier = peek.login().trim().toLowerCase(Locale.ROOT);
                }
                if (peek.tenantIdentifier() != null && !peek.tenantIdentifier().isBlank()) {
                    tenantScope = peek.tenantIdentifier().trim().toLowerCase(Locale.ROOT);
                }
            }

            String compositeKey = "login-acct:" + clientIp + "|" + tenantScope + "|" + accountIdentifier;
            RateLimitDecision accountDecision = rateLimiter.tryConsume(
                compositeKey,
                settingsResolver.loginPerAccountPerMinute(),
                Duration.ofMinutes(1)
            );
            if (!accountDecision.allowed()) {
                rejectWithTooManyRequests(response, requestToUse, clientIp, accountIdentifier, accountDecision.retryAfterSeconds());
                return;
            }

            String ipKey = "login-ip:" + clientIp;
            RateLimitDecision ipDecision = rateLimiter.tryConsume(
                ipKey,
                settingsResolver.loginPerIpPerMinute(),
                Duration.ofMinutes(1)
            );
            if (!ipDecision.allowed()) {
                rejectWithTooManyRequests(response, requestToUse, clientIp, accountIdentifier, ipDecision.retryAfterSeconds());
                return;
            }

            filterChain.doFilter(requestToUse, response);
            return;
        }

        if (HttpMethod.POST.matches(method)
            && ("/api/v1/auth/refresh".equals(path) || "/api/v1/backoffice/auth/refresh".equals(path))) {
            RateLimitDecision decision = rateLimiter.tryConsume(
                "refresh-ip:" + clientIp,
                settingsResolver.refreshPerIpPerMinute(),
                Duration.ofMinutes(1)
            );
            if (!decision.allowed()) {
                rejectWithTooManyRequests(response, request, clientIp, null, decision.retryAfterSeconds());
                return;
            }
        } else if (HttpMethod.POST.matches(method) && "/api/v1/auth/onboarding".equals(path)) {
            RateLimitDecision decision = rateLimiter.tryConsume(
                "onboarding-ip:" + clientIp,
                settingsResolver.onboardingPerIpPerHour(),
                Duration.ofHours(1)
            );
            if (!decision.allowed()) {
                rejectWithTooManyRequests(response, request, clientIp, null, decision.retryAfterSeconds());
                return;
            }
        } else if (HttpMethod.POST.matches(method) && "/api/v1/auth/forgot-password".equals(path)) {
            RateLimitDecision decision = rateLimiter.tryConsume(
                "forgot-password-ip:" + clientIp,
                settingsResolver.onboardingPerIpPerHour(),
                Duration.ofHours(1)
            );
            if (!decision.allowed()) {
                rejectWithTooManyRequests(response, request, clientIp, null, decision.retryAfterSeconds());
                return;
            }
        } else if (HttpMethod.POST.matches(method) && "/api/v1/auth/reset-password".equals(path)) {
            RateLimitDecision decision = rateLimiter.tryConsume(
                "reset-password-ip:" + clientIp,
                settingsResolver.loginPerIpPerMinute(),
                Duration.ofMinutes(1)
            );
            if (!decision.allowed()) {
                rejectWithTooManyRequests(response, request, clientIp, null, decision.retryAfterSeconds());
                return;
            }
        } else if (HttpMethod.GET.matches(method)
            && ("/api/v1/auth/check-slug".equals(path) || "/api/v1/auth/onboarding/check-availability".equals(path))) {
            RateLimitDecision decision = rateLimiter.tryConsume(
                "slug-ip:" + clientIp,
                settingsResolver.checkSlugPerIpPerMinute(),
                Duration.ofMinutes(1)
            );
            if (!decision.allowed()) {
                rejectWithTooManyRequests(response, request, clientIp, null, decision.retryAfterSeconds());
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private LoginPeek extractLoginPeek(byte[] body) {
        if (body == null || body.length == 0) {
            return new LoginPeek(null, null);
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            String login = root.hasNonNull("login") ? root.get("login").asString() : null;
            String tenant = root.hasNonNull("tenantIdentifier") ? root.get("tenantIdentifier").asString() : null;
            return new LoginPeek(login, tenant);
        } catch (Exception ignored) {
            return new LoginPeek(null, null);
        }
    }

    private void rejectWithTooManyRequests(
        HttpServletResponse response,
        HttpServletRequest request,
        String clientIp,
        String accountIdentifier,
        long retryAfterSeconds
    ) throws IOException {
        long safeRetryAfter = Math.max(1L, retryAfterSeconds);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(safeRetryAfter));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.TOO_MANY_REQUESTS,
            "Has excedido el límite temporal de solicitudes. Intenta nuevamente en " + safeRetryAfter + " segundos."
        );
        problem.setTitle("Demasiadas solicitudes");
        problem.setType(URI.create("https://restaurant.com/errors/rate-limit-exceeded"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("errorCode", "RATE_LIMIT_EXCEEDED");
        problem.setProperty("retryAfterSeconds", safeRetryAfter);
        problem.setProperty("timestamp", Instant.now().toString());

        eventPublisher.publishEvent(new ImmediateSecurityAuditEvent(TenantAuditEvent.critical(
            null,
            null,
            null,
            accountIdentifier,
            "RATE_LIMIT_EXCEEDED",
            AuditCategory.SECURITY,
            AuditSeverity.WARN,
            "ENDPOINT",
            request.getRequestURI(),
            Map.of("retryAfterSeconds", safeRetryAfter, "method", request.getMethod()),
            clientIp,
            request.getHeader("User-Agent")
        )));

        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private record LoginPeek(String login, String tenantIdentifier) {
    }
}

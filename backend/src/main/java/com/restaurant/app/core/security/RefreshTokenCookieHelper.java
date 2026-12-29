package com.restaurant.app.core.security;

import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Helper centralizado para emisión, lectura y revocación de cookies {@code HttpOnly}
 * de Refresh Token en ambos planos (ERP y Backoffice), con protección anti-CSRF.
 */
@Component
public class RefreshTokenCookieHelper {

    public static final String ERP_COOKIE_NAME = "erp_refresh_token";
    public static final String ERP_COOKIE_PATH = "/api/v1/auth";
    public static final String BACKOFFICE_COOKIE_NAME = "bo_refresh_token";
    public static final String BACKOFFICE_COOKIE_PATH = "/api/v1/backoffice/auth";
    public static final String CSRF_HEADER_NAME = "X-Requested-With";
    public static final String CSRF_HEADER_VALUE = "XMLHttpRequest";
    private static final Duration REFRESH_COOKIE_MAX_AGE = Duration.ofDays(7);

    private final boolean secureCookie;
    private final String sameSite;
    private final String cookieDomain;
    private final CorsConfiguration originMatcher;

    public RefreshTokenCookieHelper(
        @Value("${app.security.cookies.secure:false}") boolean secureCookie,
        @Value("${app.security.cookies.same-site:Lax}") String sameSite,
        @Value("${app.security.cookies.domain:}") String cookieDomain,
        @Value("${app.cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}") List<String> allowedOrigins
    ) {
        this.secureCookie = secureCookie;
        this.sameSite = (sameSite != null && !sameSite.isBlank()) ? sameSite.trim() : "Lax";
        this.cookieDomain = (cookieDomain != null && !cookieDomain.isBlank()) ? cookieDomain.trim() : null;
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOriginPatterns(allowedOrigins.stream()
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .toList());
        this.originMatcher = cors;
    }

    public record TokenResolution(String token, boolean fromCookie) {
    }

    public void addErpRefreshCookie(HttpServletResponse response, String rawRefreshToken) {
        addCookie(response, ERP_COOKIE_NAME, ERP_COOKIE_PATH, rawRefreshToken, REFRESH_COOKIE_MAX_AGE);
    }

    public void clearErpRefreshCookie(HttpServletResponse response) {
        addCookie(response, ERP_COOKIE_NAME, ERP_COOKIE_PATH, "", Duration.ZERO);
    }

    public void addBackofficeRefreshCookie(HttpServletResponse response, String rawRefreshToken) {
        addCookie(response, BACKOFFICE_COOKIE_NAME, BACKOFFICE_COOKIE_PATH, rawRefreshToken, REFRESH_COOKIE_MAX_AGE);
    }

    public void clearBackofficeRefreshCookie(HttpServletResponse response) {
        addCookie(response, BACKOFFICE_COOKIE_NAME, BACKOFFICE_COOKIE_PATH, "", Duration.ZERO);
    }

    public Optional<String> extractCookie(HttpServletRequest request, String cookieName) {
        if (request == null || request.getCookies() == null || cookieName == null) {
            return Optional.empty();
        }
        for (Cookie cookie : request.getCookies()) {
            if (cookieName.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue().trim());
            }
        }
        return Optional.empty();
    }

    public TokenResolution resolveToken(HttpServletRequest request, String cookieName, String bodyFallback) {
        Optional<String> fromCookie = extractCookie(request, cookieName);
        if (fromCookie.isPresent()) {
            return new TokenResolution(fromCookie.get(), true);
        }
        String fallback = (bodyFallback != null && !bodyFallback.isBlank()) ? bodyFallback.trim() : null;
        return new TokenResolution(fallback, false);
    }

    /**
     * Valida protección anti-CSRF cuando la petición de renovación/cierre usa cookie {@code HttpOnly}:
     * exige cabecera explícita {@code X-Requested-With: XMLHttpRequest} y valida {@code Origin}/{@code Referer}
     * si está presente contra los orígenes CORS confiables.
     */
    public void validateCookieCsrf(HttpServletRequest request) {
        if (request == null) {
            return;
        }
        String xhr = request.getHeader(CSRF_HEADER_NAME);
        if (xhr == null || !CSRF_HEADER_VALUE.equalsIgnoreCase(xhr.trim())) {
            throw new UnauthorizedOperationException("Falta cabecera anti-CSRF requerida para operación con cookie de sesión");
        }

        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            if (originMatcher.checkOrigin(origin.trim()) == null) {
                throw new UnauthorizedOperationException("Origen de petición no autorizado para cookie de sesión");
            }
            return;
        }

        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            String refererOrigin = extractOriginFromReferer(referer.trim());
            if (refererOrigin != null && originMatcher.checkOrigin(refererOrigin) == null) {
                throw new UnauthorizedOperationException("Referer no autorizado para cookie de sesión");
            }
        }
    }

    private void addCookie(
        HttpServletResponse response,
        String name,
        String path,
        String value,
        Duration maxAge
    ) {
        if (response == null || value == null) {
            return;
        }
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(name, value)
            .httpOnly(true)
            .secure(secureCookie)
            .sameSite(sameSite)
            .path(path)
            .maxAge(maxAge);
        if (cookieDomain != null) {
            builder.domain(cookieDomain);
        }
        response.addHeader(HttpHeaders.SET_COOKIE, builder.build().toString());
    }

    private static String extractOriginFromReferer(String referer) {
        try {
            URI uri = URI.create(referer);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }
            int port = uri.getPort();
            return port > 0
                ? uri.getScheme() + "://" + uri.getHost() + ":" + port
                : uri.getScheme() + "://" + uri.getHost();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

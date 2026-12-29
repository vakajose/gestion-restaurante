package com.restaurant.app.core.common;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Resuelve la IP del cliente delegando en {@code HttpServletRequest.getRemoteAddr()},
 * el cual es normalizado por Spring {@code server.forward-headers-strategy: framework}
 * únicamente desde proxies confiables configurados en Tomcat.
 */
public final class ClientIpResolver {

    private static final String DEFAULT_LOCAL_IP = "127.0.0.1";

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        if (request == null) {
            return DEFAULT_LOCAL_IP;
        }
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return DEFAULT_LOCAL_IP;
        }
        return remoteAddr.trim();
    }
}

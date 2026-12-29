package com.restaurant.app.core.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint público minimalista para verificar la versión desplegada sin exponer detalles sensibles.
 */
@RestController
@RequestMapping("/api/v1/public/version")
public class PublicVersionController {

    private final AppVersionResponse response;

    public PublicVersionController(
        @Value("${app.version:dev}") String version,
        @Value("${app.commit:local}") String commit
    ) {
        String safeVersion = (version == null || version.isBlank()) ? "dev" : version.trim();
        String safeCommit = sanitizeCommit(commit);
        this.response = new AppVersionResponse(safeVersion, safeCommit);
    }

    @GetMapping
    public ResponseEntity<AppVersionResponse> getVersion() {
        return ResponseEntity.ok(response);
    }

    private static String sanitizeCommit(String raw) {
        if (raw == null || raw.isBlank()) {
            return "local";
        }
        String trimmed = raw.trim();
        return trimmed.length() > 7 ? trimmed.substring(0, 7) : trimmed;
    }

    public record AppVersionResponse(String version, String commit) {
    }
}

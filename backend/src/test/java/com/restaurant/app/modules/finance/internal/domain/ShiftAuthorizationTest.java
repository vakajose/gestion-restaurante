package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShiftAuthorizationTest {

    private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
    private final UUID supervisor = UUID.randomUUID();

    private ShiftAuthorization request(Map<String, Object> payload) {
        return ShiftAuthorization.request(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "EXPENSE", UUID.randomUUID(), UUID.randomUUID(),
            new BigDecimal("15"), "Hielo", payload, NOW
        );
    }

    @Test
    @DisplayName("Una solicitud nace pendiente y la decisión guarda quién, cuándo y por qué canal")
    void approvesAPendingRequest() {
        ShiftAuthorization authorization = request(null);
        assertThat(authorization.status()).isEqualTo(AuthorizationStatus.PENDING);

        authorization.approve(supervisor, "Conforme", "IN_SITU_PIN", NOW);

        assertThat(authorization.status()).isEqualTo(AuthorizationStatus.APPROVED);
        assertThat(authorization.decision()).isEqualTo(new Decision(supervisor, "Conforme", "IN_SITU_PIN", NOW, null));
    }

    @Test
    @DisplayName("Una solicitud decidida no se decide otra vez")
    void rejectsASecondDecision() {
        ShiftAuthorization authorization = request(null);
        authorization.reject(supervisor, null, "REMOTE_SESSION", NOW);

        assertThatThrownBy(() -> authorization.approve(supervisor, null, "REMOTE_SESSION", NOW))
            .isInstanceOf(ValidationException.class)
            .hasMessage("La solicitud ya se encuentra en estado REJECTED");
        assertThat(authorization.status()).isEqualTo(AuthorizationStatus.REJECTED);
    }

    @Test
    @DisplayName("Los datos adjuntos no cambian después de crear la solicitud")
    void keepsItsOwnPayload() {
        Map<String, Object> payload = new HashMap<>(Map.of("motivo", "A"));
        ShiftAuthorization authorization = request(payload);
        payload.put("motivo", "B");

        assertThat(authorization.payload()).containsEntry("motivo", "A");
        assertThatThrownBy(() -> authorization.payload().put("x", 1)).isInstanceOf(UnsupportedOperationException.class);
    }
}

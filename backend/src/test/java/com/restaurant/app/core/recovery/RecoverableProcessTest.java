package com.restaurant.app.core.recovery;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import com.restaurant.app.core.recovery.internal.domain.RecoverableProcess;
import com.restaurant.app.core.recovery.internal.domain.Subject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecoverableProcessTest {

    private static final Instant NOW = Instant.parse("2026-12-31T15:00:00Z");

    @Test
    @DisplayName("Espera 2 min, 10 min, 30 min, 2 h y 12 h, y luego requiere atención")
    void waitsLongerEachTime() {
        RecoverableProcess process = failed();
        List<Duration> waits = new ArrayList<>();
        Instant now = NOW;
        while (process.status() == ProcessStatus.RETRYING) {
            waits.add(Duration.between(now, process.nextAttemptAt()));
            now = process.nextAttemptAt();
            process = process.startAttempt(now).failedAgain("sin stock", now);
        }

        assertThat(waits).containsExactly(
            Duration.ofMinutes(2), Duration.ofMinutes(10), Duration.ofMinutes(30), Duration.ofHours(2), Duration.ofHours(12));
        assertThat(process.status()).isEqualTo(ProcessStatus.NEEDS_ATTENTION);
        assertThat(process.retries()).isEqualTo(5);
        assertThat(process.nextAttemptAt()).isNull();
    }

    @Test
    @DisplayName("Un reintento interrumpido se repite a los 10 minutos")
    void interruptedAttempt() {
        RecoverableProcess started = failed().startAttempt(NOW);

        assertThat(started.nextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));
    }

    @Test
    @DisplayName("Interrumpido en el quinto reintento pasa a requerir atención")
    void interruptedLastAttempt() {
        RecoverableProcess process = failed();
        for (int i = 0; i < 5; i++) {
            process = process.startAttempt(NOW);
        }

        assertThat(process.status()).isEqualTo(ProcessStatus.RETRYING);
        assertThat(process.startAttempt(NOW).status()).isEqualTo(ProcessStatus.NEEDS_ATTENTION);
    }

    @Test
    @DisplayName("El reintento manual no reinicia el contador")
    void manualRetryKeepsTheCounter() {
        RecoverableProcess exhausted = failed();
        for (int i = 0; i < 5; i++) {
            exhausted = exhausted.startAttempt(NOW).failedAgain("sin stock", NOW);
        }
        RecoverableProcess retried = exhausted.startManualAttempt(NOW);

        assertThat(retried.status()).isEqualTo(ProcessStatus.RETRYING);
        assertThat(retried.retries()).isEqualTo(5);
        assertThat(retried.failedAgain("sin stock", NOW).status()).isEqualTo(ProcessStatus.NEEDS_ATTENTION);
    }

    @Test
    @DisplayName("No se reintenta a mano lo resuelto ni lo que ya se está reintentando")
    void manualRetryRejected() {
        RecoverableProcess running = failed().startAttempt(NOW);

        assertThatThrownBy(() -> running.startManualAttempt(NOW.plusSeconds(5)))
            .isInstanceOf(ResourceConflictException.class);
        assertThat(running.startManualAttempt(NOW.plus(Duration.ofMinutes(11))).status()).isEqualTo(ProcessStatus.RETRYING);
        RecoverableProcess resolved = running.resolved(NOW);
        assertThatThrownBy(() -> resolved.startManualAttempt(NOW)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    @DisplayName("Conserva la política capturada en el primer fallo")
    void keepsTheFirstPolicy() {
        assertThat(failed().startAttempt(NOW).failedAgain("otro", NOW).resolved(NOW).reopened(NOW).policy())
            .isEqualTo("PAYMENT_DATE");
    }

    private static RecoverableProcess failed() {
        Subject subject = new Subject(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "T-1", null, NOW);
        return RecoverableProcess.failed("inventory.sale-deduction", subject, "PAYMENT_DATE", "sin stock", NOW);
    }
}

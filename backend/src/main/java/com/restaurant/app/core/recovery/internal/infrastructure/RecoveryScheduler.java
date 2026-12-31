package com.restaurant.app.core.recovery.internal.infrastructure;

import com.restaurant.app.core.recovery.internal.application.RecoveryService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
class RecoveryScheduler {

    private final RecoveryService recoveryService;

    RecoveryScheduler(RecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @Scheduled(
        fixedDelayString = "${app.recovery.delay-ms:60000}",
        initialDelayString = "${app.recovery.delay-ms:60000}"
    )
    void retryDue() {
        recoveryService.retryDue(Instant.now());
    }
}

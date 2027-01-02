package com.restaurant.app.modules.configuration.internal;

import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** El caché de parámetros no puede quedarse con un valor que no es el guardado. */
@SpringBootTest
@ActiveProfiles("test")
class ParameterCacheConsistencyTest {

    private static final SystemParameter POLICY = SystemParameter.INVENTORY_STOCKOUT_POLICY;

    @Autowired
    private ConfigurationPublicApi configuration;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final UUID tenantId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void startWithBlock() {
        set("BLOCK");
    }

    @Test
    @DisplayName("N3: lo que otro lee mientras se guarda el cambio no queda en caché después")
    void shouldNotKeepTheOldValueReadWhileTheChangeWasBeingSaved() {
        inTransaction().executeWithoutResult(status -> {
            set("NOT_CONTROLLED");
            // Otra petición lee cuando el cambio todavía no está confirmado.
            assertThat(CompletableFuture.supplyAsync(this::read).join()).isEqualTo("BLOCK");
        });

        assertThat(read()).isEqualTo("NOT_CONTROLLED");
    }

    @Test
    @DisplayName("N3: un restablecimiento que no llega a guardarse no queda en caché")
    void shouldNotKeepAResetThatWasRolledBack() {
        inTransaction().executeWithoutResult(status -> {
            configuration.resetOverride(POLICY, ParameterScope.TENANT, tenantId, null);
            status.setRollbackOnly();
        });

        assertThat(read()).isEqualTo("BLOCK");
    }

    @Test
    @DisplayName("N3: un cambio que no llega a guardarse no queda en caché")
    void shouldNotKeepAValueThatWasRolledBack() {
        inTransaction().executeWithoutResult(status -> {
            set("NOT_CONTROLLED");
            assertThat(read()).isEqualTo("NOT_CONTROLLED");
            status.setRollbackOnly();
        });

        assertThat(read()).isEqualTo("BLOCK");
    }

    private TransactionTemplate inTransaction() {
        return new TransactionTemplate(transactionManager);
    }

    private void set(String value) {
        configuration.setOverride(POLICY, ParameterScope.TENANT, tenantId, null, value, userId, "Prueba de caché");
    }

    private String read() {
        return configuration.getString(POLICY, null, tenantId);
    }
}

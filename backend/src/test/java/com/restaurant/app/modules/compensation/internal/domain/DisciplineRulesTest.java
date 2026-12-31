package com.restaurant.app.modules.compensation.internal.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DisciplineRulesTest {

    private static final UUID CROSSFIT = UUID.randomUUID();
    private static final UUID COACH = UUID.randomUUID();
    private static final Map<UUID, String> NAMES = Map.of(CROSSFIT, "CrossFit");

    @Test
    void sharedPercentageWithoutCoachesIsWarned() {
        assertThat(DisciplineWarnings.of(Map.of(CROSSFIT, BigDecimal.TEN), NAMES, Map.of(), Set.of()))
            .singleElement().asString().startsWith("CrossFit tiene parte del reparto y ningún colaborador");
    }

    @Test
    void zeroShareForCoachesPaidBySessionValueIsWarned() {
        Map<UUID, Set<UUID>> coaches = Map.of(CROSSFIT, Set.of(COACH));

        assertThat(DisciplineWarnings.of(Map.of(CROSSFIT, BigDecimal.ZERO), NAMES, coaches, Set.of(COACH)))
            .singleElement().asString().contains("Bs. 0,00");
        assertThat(DisciplineWarnings.of(Map.of(CROSSFIT, BigDecimal.ZERO), NAMES, coaches, Set.of())).isEmpty();
    }
}

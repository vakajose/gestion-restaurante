package com.restaurant.app.modules.compensation.internal.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cuánto de cada contrato toca a cada disciplina y entre cuántos ingresos se divide. */
public final class DisciplineShares {

    private DisciplineShares() {
    }

    public static Map<ShareKey, DisciplineShare> of(List<CheckIn> checkIns, Map<UUID, Attribution> attributions) {
        Map<ShareKey, BigDecimal> weights = new LinkedHashMap<>();
        Map<ShareKey, Map<LocalDate, Long>> counted = new HashMap<>();
        for (CheckIn checkIn : checkIns) {
            Attribution attribution = attributions.get(checkIn.id());
            if (attribution == null) {
                continue;
            }
            for (Attribution.Credit credit : attribution.credits()) {
                if (credit.duplicate()) {
                    continue;
                }
                ShareKey key = new ShareKey(checkIn.subscriptionId(), credit.disciplineId());
                checkIn.plan().stream()
                    .filter(plan -> plan.disciplineId().equals(credit.disciplineId()))
                    .findFirst()
                    .ifPresent(plan -> {
                        weights.put(key, plan.weightPct());
                        counted.computeIfAbsent(key, ignored -> new HashMap<>())
                            .merge(checkIn.local().toLocalDate(), 1L, Long::sum);
                    });
            }
        }
        Map<ShareKey, DisciplineShare> shares = new LinkedHashMap<>();
        weights.forEach((key, weight) -> {
            Map<LocalDate, Long> byDay = Map.copyOf(counted.get(key));
            shares.put(key, new DisciplineShare(weight, byDay.values().stream().mapToLong(Long::longValue).sum(), byDay));
        });
        return shares;
    }
}

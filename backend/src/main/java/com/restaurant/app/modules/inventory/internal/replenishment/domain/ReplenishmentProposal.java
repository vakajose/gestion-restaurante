package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** La primera configuración diaria: los más vendidos que el almacén puede surtir. */
public final class ReplenishmentProposal {

    private static final int PRODUCTS = 10;
    private static final BigDecimal UNITS = new BigDecimal("5");

    private ReplenishmentProposal() {}

    public static Map<UUID, BigDecimal> of(List<ProposalCandidate> candidates) {
        Map<UUID, BigDecimal> proposal = new LinkedHashMap<>();
        candidates.stream()
            .filter(candidate -> candidate.inStorage().signum() > 0)
            .sorted(Comparator.comparing(ProposalCandidate::sold).reversed()
                .thenComparing(ProposalCandidate::name, String.CASE_INSENSITIVE_ORDER))
            .limit(PRODUCTS)
            .forEach(candidate -> proposal.put(
                candidate.itemId(),
                candidate.onCounter().max(BigDecimal.ZERO).add(candidate.inStorage()).min(UNITS)));
        return proposal;
    }
}

package com.restaurant.app.modules.inventory.internal.replenishment.domain;

import java.math.BigDecimal;
import java.util.UUID;

public record ProposalCandidate(
    UUID itemId, String name, BigDecimal sold, BigDecimal onCounter, BigDecimal inStorage
) {}

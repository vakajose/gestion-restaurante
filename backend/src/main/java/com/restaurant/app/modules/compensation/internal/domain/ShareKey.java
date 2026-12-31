package com.restaurant.app.modules.compensation.internal.domain;

import java.util.UUID;

/** Contrato y disciplina; sin disciplina, el plan no las configura. */
public record ShareKey(UUID subscriptionId, UUID disciplineId) {
}

package com.restaurant.app.modules.compensation.internal.application;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

public interface CoachPay {

    Set<UUID> paidBySessionValue(UUID tenantId, Collection<UUID> staffIds);
}

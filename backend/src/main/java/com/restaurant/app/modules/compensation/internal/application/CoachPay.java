package com.restaurant.app.modules.compensation.internal.application;

import com.restaurant.app.modules.compensation.internal.domain.PaidPeriods;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

public interface CoachPay {

    Set<UUID> paidBySessionValue(UUID tenantId, Collection<UUID> staffIds);

    /** Cortes pagados de la sucursal que se cruzan con el rango. */
    PaidPeriods paidPeriods(UUID tenantId, UUID branchId, LocalDate from, LocalDate to);
}

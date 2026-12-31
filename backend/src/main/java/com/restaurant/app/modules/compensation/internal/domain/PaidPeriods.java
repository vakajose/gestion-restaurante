package com.restaurant.app.modules.compensation.internal.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Períodos ya pagados a cada colaborador; lo contado en ellos no se cambia. */
public record PaidPeriods(List<Period> periods) {

    public record Period(UUID staffId, LocalDate from, LocalDate to) {
        boolean includes(LocalDate day) {
            return !day.isBefore(from) && !day.isAfter(to);
        }
    }

    public PaidPeriods {
        periods = List.copyOf(periods);
    }

    public boolean anyOn(LocalDate day) {
        return periods.stream().anyMatch(period -> period.includes(day));
    }

    public boolean covers(Collection<UUID> staffIds, LocalDate day) {
        return periods.stream().anyMatch(period -> staffIds.contains(period.staffId()) && period.includes(day));
    }
}

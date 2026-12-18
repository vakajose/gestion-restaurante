package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class AttendanceDeduplicator {

    record Result(int rawCount, List<GrantedAttendanceRecordDto> validRecords) {
    }

    private AttendanceDeduplicator() {
    }

    static Result deduplicate(List<GrantedAttendanceRecordDto> rawRecords, int windowMinutes) {
        if (rawRecords == null || rawRecords.isEmpty()) {
            return new Result(0, List.of());
        }
        List<GrantedAttendanceRecordDto> sorted = rawRecords.stream()
            .sorted(Comparator.comparing(GrantedAttendanceRecordDto::checkedInAt))
            .toList();

        if (windowMinutes <= 0) {
            return new Result(sorted.size(), sorted);
        }

        long windowSeconds = (long) windowMinutes * 60L;
        Map<UUID, Instant> lastCountedByCustomer = new HashMap<>();
        List<GrantedAttendanceRecordDto> valid = new ArrayList<>();

        for (GrantedAttendanceRecordDto rec : sorted) {
            UUID customerId = rec.customerId();
            if (customerId == null) {
                valid.add(rec);
                continue;
            }
            Instant previous = lastCountedByCustomer.get(customerId);
            if (previous == null || ChronoUnit.SECONDS.between(previous, rec.checkedInAt()) >= windowSeconds) {
                valid.add(rec);
                lastCountedByCustomer.put(customerId, rec.checkedInAt());
            }
        }
        return new Result(sorted.size(), List.copyOf(valid));
    }
}

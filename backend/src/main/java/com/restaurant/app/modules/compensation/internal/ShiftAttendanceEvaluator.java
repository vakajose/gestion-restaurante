package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.modules.compensation.api.ShiftEvaluationLineDto;
import com.restaurant.app.modules.compensation.internal.domain.Attribution;
import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class ShiftAttendanceEvaluator {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    record EvaluationResult(
        int rawCheckInsCount,
        int validAttendancesCount,
        int uniqueCustomersCount,
        boolean hadOverlaps,
        List<ShiftEvaluationLineDto> lines,
        Map<String, List<GrantedAttendanceRecordDto>> validAttendancesByShiftKey,
        Map<UUID, Long> globalValidAttendancesBySubscription
    ) {
        EvaluationResult {
            lines = lines != null ? List.copyOf(lines) : List.of();
            validAttendancesByShiftKey = validAttendancesByShiftKey != null
                ? Map.copyOf(validAttendancesByShiftKey)
                : Map.of();
            globalValidAttendancesBySubscription = globalValidAttendancesBySubscription != null
                ? Map.copyOf(globalValidAttendancesBySubscription)
                : Map.of();
        }
    }

    private ShiftAttendanceEvaluator() {
    }

    static EvaluationResult evaluate(
        ZoneId branchZone,
        List<CalendarShiftDto> allBranchShifts,
        List<GrantedAttendanceRecordDto> rawAttendances,
        int dedupWindowMinutes,
        UUID filterStaffMemberId,
        UUID filterDisciplineId
    ) {
        return evaluate(branchZone, allBranchShifts, rawAttendances, dedupWindowMinutes, filterStaffMemberId, filterDisciplineId, null);
    }

    static EvaluationResult evaluate(
        ZoneId branchZone,
        List<CalendarShiftDto> allBranchShifts,
        List<GrantedAttendanceRecordDto> rawAttendances,
        int dedupWindowMinutes,
        UUID filterStaffMemberId,
        UUID filterDisciplineId,
        String filterTimeRangeLabel
    ) {
        return evaluate(branchZone, allBranchShifts, rawAttendances, dedupWindowMinutes, filterStaffMemberId,
            filterDisciplineId, filterTimeRangeLabel, Map.of());
    }

    /**
     * @param attributions ingresos de planes con disciplinas, ya repartidos; el resto se cuenta por horario
     */
    static EvaluationResult evaluate(
        ZoneId branchZone,
        List<CalendarShiftDto> allBranchShifts,
        List<GrantedAttendanceRecordDto> rawAttendances,
        int dedupWindowMinutes,
        UUID filterStaffMemberId,
        UUID filterDisciplineId,
        String filterTimeRangeLabel,
        Map<UUID, Attribution> attributions
    ) {
        List<CalendarShiftDto> workedShifts = (allBranchShifts == null ? List.<CalendarShiftDto>of() : allBranchShifts).stream()
            .filter(s -> s.coverageStatus() != null && s.coverageStatus().countsAsWorkedShift())
            .toList();

        AttendanceDeduplicator.Result dedup = AttendanceDeduplicator.deduplicate(
            (rawAttendances == null ? List.<GrantedAttendanceRecordDto>of() : rawAttendances).stream()
                .filter(record -> !attributions.containsKey(record.id()))
                .toList(),
            dedupWindowMinutes);
        Set<UUID> validIds = new HashSet<>();
        Map<UUID, Long> globalValidBySub = new HashMap<>();
        for (GrantedAttendanceRecordDto rec : dedup.validRecords()) {
            validIds.add(rec.id());
            if (rec.subscriptionId() != null) {
                globalValidBySub.merge(rec.subscriptionId(), 1L, Long::sum);
            }
        }

        Map<LocalDate, List<CalendarShiftDto>> shiftsByDate = new HashMap<>();
        for (CalendarShiftDto shift : workedShifts) {
            shiftsByDate.computeIfAbsent(shift.shiftDate(), ignored -> new ArrayList<>()).add(shift);
        }

        Map<String, ShiftAccumulator> accByShiftKey = new HashMap<>();
        for (CalendarShiftDto shift : workedShifts) {
            accByShiftKey.put(shift.shiftKey(), new ShiftAccumulator(shift));
        }

        for (GrantedAttendanceRecordDto raw : (rawAttendances == null ? List.<GrantedAttendanceRecordDto>of() : rawAttendances)) {
            ZonedDateTime local = raw.checkedInAt().atZone(branchZone);
            LocalDate date = local.toLocalDate();
            LocalTime time = local.toLocalTime();
            List<CalendarShiftDto> dayShifts = shiftsByDate.getOrDefault(date, List.of());

            Attribution attribution = attributions.get(raw.id());
            if (attribution != null) {
                for (Attribution.Credit credit : attribution.credits()) {
                    List<CalendarShiftDto> own = dayShifts.stream()
                        .filter(shift -> credit.shiftKeys().contains(shift.shiftKey()))
                        .toList();
                    record(own, raw, !credit.duplicate(), accByShiftKey);
                }
                continue;
            }
            record(dayShifts.stream()
                .filter(s -> !time.isBefore(s.startTime()) && time.isBefore(s.endTime()))
                .toList(), raw, validIds.contains(raw.id()), accByShiftKey);
        }

        String normalizedTimeRange = filterTimeRangeLabel != null && !filterTimeRangeLabel.isBlank()
            ? filterTimeRangeLabel.trim()
            : null;

        List<ShiftEvaluationLineDto> lines = new ArrayList<>();
        Map<String, List<GrantedAttendanceRecordDto>> validRecordsByShiftKey = new LinkedHashMap<>();
        int totalRaw = 0;
        int totalValid = 0;
        Set<UUID> globalUniqueCustomers = new HashSet<>();
        boolean anyOverlap = false;

        for (CalendarShiftDto shift : workedShifts) {
            if (filterStaffMemberId != null && !filterStaffMemberId.equals(shift.assignedStaffId())) {
                continue;
            }
            if (filterDisciplineId != null && !filterDisciplineId.equals(shift.disciplineId())) {
                continue;
            }
            String timeRange = shift.startTime().format(TIME_FMT) + " - " + shift.endTime().format(TIME_FMT);
            if (normalizedTimeRange != null && !normalizedTimeRange.equals(timeRange)) {
                continue;
            }
            ShiftAccumulator acc = accByShiftKey.get(shift.shiftKey());
            BigDecimal hoursWorked = computeHours(shift.startTime(), shift.endTime());
            boolean overlapFlag = shift.hasOverlap() || acc.overlapDetected;
            String overlapNote = acc.overlapNote != null
                ? acc.overlapNote
                : (overlapFlag ? "Franja con múltiples turnos simultáneos." : null);
            if (overlapFlag) {
                anyOverlap = true;
            }
            totalRaw += acc.rawCount;
            totalValid += acc.validCount;
            globalUniqueCustomers.addAll(acc.uniqueCustomers);
            validRecordsByShiftKey.put(shift.shiftKey(), List.copyOf(acc.validRecords));

            lines.add(new ShiftEvaluationLineDto(
                shift.shiftKey(),
                shift.branchId(),
                shift.shiftDate(),
                shift.startTime(),
                shift.endTime(),
                timeRange,
                shift.disciplineId(),
                shift.disciplineName(),
                shift.disciplineMode(),
                shift.isDefaultOpen(),
                shift.assignedStaffId(),
                shift.assignedStaffName(),
                shift.coverageStatus(),
                shift.coverageStatusLabel(),
                hoursWorked,
                acc.validCount,
                acc.uniqueCustomers.size(),
                acc.rawCount,
                overlapFlag,
                overlapNote,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            ));
        }

        return new EvaluationResult(
            totalRaw,
            totalValid,
            globalUniqueCustomers.size(),
            anyOverlap,
            List.copyOf(lines),
            validRecordsByShiftKey,
            globalValidBySub
        );
    }

    private static void record(
        List<CalendarShiftDto> matching,
        GrantedAttendanceRecordDto raw,
        boolean isValidDedup,
        Map<String, ShiftAccumulator> accByShiftKey
    ) {
            if (matching.isEmpty()) {
                return;
            }
            if (matching.size() == 1) {
                ShiftAccumulator acc = accByShiftKey.get(matching.getFirst().shiftKey());
                acc.recordRaw();
                if (isValidDedup) {
                    acc.recordValid(raw);
                }
                return;
            }

            // Franja solapada (>1 turno activo en el mismo horario)
            for (CalendarShiftDto m : matching) {
                accByShiftKey.get(m.shiftKey()).markOverlap(null);
            }
            CalendarShiftDto openDefaultTarget = resolveOpenDefaultShift(matching);
            if (openDefaultTarget != null) {
                ShiftAccumulator targetAcc = accByShiftKey.get(openDefaultTarget.shiftKey());
                targetAcc.markOverlap(
                    "Franja con " + matching.size() + " turnos solapados: los ingresos generales se agrupan en esta disciplina abierta por defecto."
                );
                targetAcc.recordRaw();
                if (isValidDedup) {
                    targetAcc.recordValid(raw);
                }
                for (CalendarShiftDto peer : matching) {
                    if (!peer.shiftKey().equals(openDefaultTarget.shiftKey())) {
                        accByShiftKey.get(peer.shiftKey()).markOverlap(
                            "Franja solapada con disciplina abierta por defecto (" + openDefaultTarget.disciplineName() + "): valida manualmente."
                        );
                    }
                }
            } else {
                for (CalendarShiftDto m : matching) {
                    ShiftAccumulator acc = accByShiftKey.get(m.shiftKey());
                    acc.markOverlap(
                        "Franja con " + matching.size() + " turnos solapados sin disciplina abierta por defecto: revisa la atribución."
                    );
                    acc.recordRaw();
                    if (isValidDedup) {
                        acc.recordValid(raw);
                    }
                }
            }
    }

    private static CalendarShiftDto resolveOpenDefaultShift(List<CalendarShiftDto> matching) {
        List<CalendarShiftDto> defaults = matching.stream().filter(CalendarShiftDto::isDefaultOpen).toList();
        if (defaults.size() == 1) {
            return defaults.getFirst();
        }
        List<CalendarShiftDto> openAreas = matching.stream()
            .filter(s -> s.disciplineMode() == DisciplineMode.OPEN_AREA)
            .toList();
        return openAreas.size() == 1 ? openAreas.getFirst() : null;
    }

    private static BigDecimal computeHours(LocalTime start, LocalTime end) {
        long minutes = Duration.between(start, end).toMinutes();
        return BigDecimal.valueOf(Math.max(0, minutes))
            .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private static final class ShiftAccumulator {
        final CalendarShiftDto shift;
        int rawCount;
        int validCount;
        final Set<UUID> uniqueCustomers = new HashSet<>();
        final List<GrantedAttendanceRecordDto> validRecords = new ArrayList<>();
        boolean overlapDetected;
        String overlapNote;

        ShiftAccumulator(CalendarShiftDto shift) {
            this.shift = shift;
        }

        void recordRaw() {
            rawCount++;
        }

        void recordValid(GrantedAttendanceRecordDto rec) {
            validCount++;
            if (rec != null) {
                validRecords.add(rec);
                if (rec.customerId() != null) {
                    uniqueCustomers.add(rec.customerId());
                }
            }
        }

        void markOverlap(String note) {
            this.overlapDetected = true;
            if (note != null && this.overlapNote == null) {
                this.overlapNote = note;
            }
        }
    }
}

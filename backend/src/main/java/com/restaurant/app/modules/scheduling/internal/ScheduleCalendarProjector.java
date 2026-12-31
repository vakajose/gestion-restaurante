package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import com.restaurant.app.modules.scheduling.api.ShiftOverlapReason;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class ScheduleCalendarProjector {

    private static final List<String> DAY_NAMES = List.of("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom");

    private ScheduleCalendarProjector() {
    }

    static List<String> decodeDayLabels(int mask) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            if ((mask & (1 << i)) != 0) {
                labels.add(DAY_NAMES.get(i));
            }
        }
        return List.copyOf(labels);
    }

    static List<CalendarShiftDto> project(
        LocalDate fromDate,
        LocalDate toDate,
        List<ShiftTemplate> templates,
        List<ShiftOccurrence> occurrences,
        Map<UUID, Discipline> disciplinesById,
        Map<UUID, String> spaceNamesById,
        Map<UUID, String> staffNamesById
    ) {
        Map<String, ShiftOccurrence> templateOverrides = new HashMap<>();
        List<ShiftOccurrence> adHocOccurrences = new ArrayList<>();
        for (ShiftOccurrence occ : occurrences) {
            if (occ.getTemplateId() != null) {
                templateOverrides.put(key(occ.getTemplateId(), occ.getShiftDate()), occ);
            } else {
                adHocOccurrences.add(occ);
            }
        }

        List<DraftShift> drafts = new ArrayList<>();
        for (LocalDate date = fromDate; !date.isAfter(toDate); date = date.plusDays(1)) {
            int dayBit = 1 << (date.getDayOfWeek().getValue() - 1);
            for (ShiftTemplate tpl : templates) {
                if (!tpl.isActive() || tpl.isDeleted()) {
                    continue;
                }
                if (date.isBefore(tpl.getEffectiveFrom())) {
                    continue;
                }
                if (tpl.getEffectiveUntil() != null && date.isAfter(tpl.getEffectiveUntil())) {
                    continue;
                }
                if ((tpl.getDaysOfWeekMask() & dayBit) == 0) {
                    continue;
                }
                ShiftOccurrence override = templateOverrides.get(key(tpl.getId(), date));
                UUID disciplineId = override != null ? override.getDisciplineId() : tpl.getDisciplineId();
                Discipline discipline = disciplinesById.get(disciplineId);
                UUID spaceId = override != null ? override.getSpaceId() : tpl.getSpaceId();
                UUID assignedStaffId = override != null ? override.getAssignedStaffId() : tpl.getDefaultStaffId();
                UUID originalStaffId = override != null && override.getOriginalStaffId() != null
                    ? override.getOriginalStaffId()
                    : tpl.getDefaultStaffId();
                ShiftCoverageStatus status = override != null ? override.getCoverageStatus() : ShiftCoverageStatus.SCHEDULED;
                LocalTime startTime = override != null ? override.getStartTime() : tpl.getStartTime();
                LocalTime endTime = override != null ? override.getEndTime() : tpl.getEndTime();
                String title = (tpl.getTitle() != null && !tpl.getTitle().isBlank())
                    ? tpl.getTitle()
                    : (discipline != null ? discipline.getName() : "Turno");

                drafts.add(new DraftShift(
                    tpl.getId() + ":" + date,
                    tpl.getId(),
                    override != null ? override.getId() : null,
                    tpl.getBranchId(),
                    title,
                    date,
                    startTime,
                    endTime,
                    disciplineId,
                    discipline != null ? discipline.getName() : "Disciplina",
                    discipline != null ? discipline.getColorHex() : "#0EA5E9",
                    discipline != null ? discipline.getDisciplineMode() : DisciplineMode.DIRECTED_CLASS,
                    discipline != null && discipline.isDefaultOpen(),
                    spaceId,
                    spaceId != null ? spaceNamesById.getOrDefault(spaceId, "Salón") : null,
                    assignedStaffId,
                    assignedStaffId != null ? staffNamesById.getOrDefault(assignedStaffId, "Sin asignar") : "Sin asignar",
                    originalStaffId,
                    originalStaffId != null ? staffNamesById.getOrDefault(originalStaffId, "Sin asignar") : null,
                    status,
                    false,
                    override != null ? override.getNotes() : tpl.getNotes()
                ));
            }
        }

        for (ShiftOccurrence adHoc : adHocOccurrences) {
            if (adHoc.getShiftDate().isBefore(fromDate) || adHoc.getShiftDate().isAfter(toDate)) {
                continue;
            }
            Discipline discipline = disciplinesById.get(adHoc.getDisciplineId());
            UUID spaceId = adHoc.getSpaceId();
            UUID assignedStaffId = adHoc.getAssignedStaffId();
            UUID originalStaffId = adHoc.getOriginalStaffId();
            drafts.add(new DraftShift(
                "adhoc:" + adHoc.getId(),
                null,
                adHoc.getId(),
                adHoc.getBranchId(),
                discipline != null ? discipline.getName() + " (Extra)" : "Turno extraordinario",
                adHoc.getShiftDate(),
                adHoc.getStartTime(),
                adHoc.getEndTime(),
                adHoc.getDisciplineId(),
                discipline != null ? discipline.getName() : "Disciplina",
                discipline != null ? discipline.getColorHex() : "#0EA5E9",
                discipline != null ? discipline.getDisciplineMode() : DisciplineMode.DIRECTED_CLASS,
                discipline != null && discipline.isDefaultOpen(),
                spaceId,
                spaceId != null ? spaceNamesById.getOrDefault(spaceId, "Salón") : null,
                assignedStaffId,
                assignedStaffId != null ? staffNamesById.getOrDefault(assignedStaffId, "Sin asignar") : "Sin asignar",
                originalStaffId,
                originalStaffId != null ? staffNamesById.getOrDefault(originalStaffId, "Sin asignar") : null,
                adHoc.getCoverageStatus(),
                true,
                adHoc.getNotes()
            ));
        }

        drafts.sort(Comparator
            .comparing(DraftShift::shiftDate)
            .thenComparing(DraftShift::startTime)
            .thenComparing(DraftShift::title));

        List<CalendarShiftDto> result = new ArrayList<>(drafts.size());
        for (int i = 0; i < drafts.size(); i++) {
            DraftShift current = drafts.get(i);
            Set<ShiftOverlapReason> reasons = EnumSet.noneOf(ShiftOverlapReason.class);
            int overlapPeers = 0;
            for (int j = 0; j < drafts.size(); j++) {
                Set<ShiftOverlapReason> shared = i == j ? Set.of() : conflicts(current, drafts.get(j));
                if (!shared.isEmpty()) {
                    overlapPeers++;
                    reasons.addAll(shared);
                }
            }
            boolean hasOverlap = overlapPeers > 0;
            int overlappingCount = hasOverlap ? overlapPeers + 1 : 0;
            result.add(new CalendarShiftDto(
                current.shiftKey(),
                current.templateId(),
                current.occurrenceId(),
                current.branchId(),
                current.title(),
                current.shiftDate(),
                current.startTime(),
                current.endTime(),
                current.disciplineId(),
                current.disciplineName(),
                current.disciplineColor(),
                current.disciplineMode(),
                current.isDefaultOpen(),
                current.spaceId(),
                current.spaceName(),
                current.assignedStaffId(),
                current.assignedStaffName(),
                current.originalStaffId(),
                current.originalStaffName(),
                current.coverageStatus(),
                current.coverageStatus().displayName(),
                hasOverlap,
                overlappingCount,
                List.copyOf(reasons),
                current.adHoc(),
                current.notes()
            ));
        }

        return List.copyOf(result);
    }

    /** Qué comparten dos turnos activos con horarios cruzados. Sin nada en común pueden ser simultáneos. */
    private static Set<ShiftOverlapReason> conflicts(DraftShift a, DraftShift b) {
        Set<ShiftOverlapReason> shared = EnumSet.noneOf(ShiftOverlapReason.class);
        if (!crossesInTime(a, b)) {
            return shared;
        }
        if (a.assignedStaffId() != null && a.assignedStaffId().equals(b.assignedStaffId())) {
            shared.add(ShiftOverlapReason.COACH_CONFLICT);
        }
        if (a.spaceId() != null && a.spaceId().equals(b.spaceId())) {
            shared.add(ShiftOverlapReason.SPACE_CONFLICT);
        }
        return shared;
    }

    private static boolean crossesInTime(DraftShift a, DraftShift b) {
        return a.coverageStatus().countsAsWorkedShift()
            && b.coverageStatus().countsAsWorkedShift()
            && a.shiftDate().equals(b.shiftDate())
            && a.branchId().equals(b.branchId())
            && a.startTime().isBefore(b.endTime())
            && b.startTime().isBefore(a.endTime());
    }

    private static String key(UUID templateId, LocalDate date) {
        return templateId + "::" + date;
    }

    private record DraftShift(
        String shiftKey,
        UUID templateId,
        UUID occurrenceId,
        UUID branchId,
        String title,
        LocalDate shiftDate,
        LocalTime startTime,
        LocalTime endTime,
        UUID disciplineId,
        String disciplineName,
        String disciplineColor,
        DisciplineMode disciplineMode,
        boolean isDefaultOpen,
        UUID spaceId,
        String spaceName,
        UUID assignedStaffId,
        String assignedStaffName,
        UUID originalStaffId,
        String originalStaffName,
        ShiftCoverageStatus coverageStatus,
        boolean adHoc,
        String notes
    ) {
    }
}

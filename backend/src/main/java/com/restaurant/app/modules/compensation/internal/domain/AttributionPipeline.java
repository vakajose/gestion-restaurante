package com.restaurant.app.modules.compensation.internal.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Decide a qué disciplina cuenta cada ingreso. La cadena recorre el día completo de cada
 * contrato paso a paso, para que el horario habitual reserve su cupo antes de la cascada.
 */
public final class AttributionPipeline {

    private final Map<LocalDate, List<ClassShift>> timetable = new HashMap<>();
    private final AttributionRule rule;
    private final Duration window;

    private AttributionPipeline(List<ClassShift> shifts, AttributionRule rule, int dedupMinutes) {
        shifts.forEach(shift -> timetable.computeIfAbsent(shift.date(), date -> new ArrayList<>()).add(shift));
        this.rule = rule;
        this.window = Duration.ofMinutes(Math.max(0, dedupMinutes));
    }

    private record Resolution(AttributionSource source, Map<UUID, List<String>> disciplines) {
    }

    private record Day(UUID customerId, UUID subscriptionId, LocalDate date) {
    }

    /** Los planes sin disciplinas no aparecen en el resultado: se cuentan por horario, como antes. */
    public static Map<UUID, Attribution> resolve(
        List<CheckIn> checkIns,
        List<ClassShift> shifts,
        AttributionRule rule,
        int dedupMinutes
    ) {
        return new AttributionPipeline(shifts, rule, dedupMinutes).run(checkIns);
    }

    private Map<UUID, Attribution> run(List<CheckIn> checkIns) {
        List<CheckIn> ordered = checkIns.stream()
            .filter(checkIn -> !checkIn.plan().isEmpty())
            .sorted(Comparator.comparing(CheckIn::instant))
            .toList();
        Map<Day, List<CheckIn>> days = new LinkedHashMap<>();
        ordered.forEach(checkIn -> days
            .computeIfAbsent(new Day(checkIn.customerId(), checkIn.subscriptionId(), checkIn.local().toLocalDate()),
                day -> new ArrayList<>())
            .add(checkIn));

        Map<UUID, Resolution> resolutions = new HashMap<>();
        days.values().forEach(day -> resolveDay(day, resolutions));
        return credit(ordered, resolutions);
    }

    private void resolveDay(List<CheckIn> day, Map<UUID, Resolution> resolutions) {
        for (CheckIn checkIn : day) {
            if (checkIn.plan().size() == 1) {
                resolutions.put(checkIn.id(), fixed(checkIn, AttributionSource.AUTO_SINGLE_PLAN,
                    List.of(checkIn.plan().get(0).disciplineId())));
            }
        }
        for (AttributionStep step : rule.chain()) {
            for (CheckIn checkIn : day) {
                if (resolutions.containsKey(checkIn.id())) {
                    continue;
                }
                Resolution resolution = switch (step) {
                    case OPERATOR_OVERRIDE -> operator(checkIn);
                    case PREFERRED_SCHEDULE_MATCH -> habitual(checkIn);
                    case PRIORITY_CASCADE -> cascade(checkIn, day, resolutions);
                };
                if (resolution != null) {
                    resolutions.put(checkIn.id(), resolution);
                }
            }
        }
    }

    private Resolution operator(CheckIn checkIn) {
        return checkIn.operatorDisciplines().isEmpty()
            ? null
            : fixed(checkIn, AttributionSource.OPERATOR_OVERRIDE, checkIn.operatorDisciplines());
    }

    private Resolution habitual(CheckIn checkIn) {
        LocalTime time = checkIn.local().toLocalTime();
        UUID best = null;
        long distance = Long.MAX_VALUE;
        for (HabitualSchedule schedule : checkIn.schedules()) {
            boolean today = schedule.days().isEmpty() || schedule.days().contains(checkIn.local().getDayOfWeek());
            if (!today || checkIn.plan().stream().noneMatch(p -> p.disciplineId().equals(schedule.disciplineId()))) {
                continue;
            }
            ClassShift template = shiftsOf(checkIn, schedule.disciplineId()).stream()
                .filter(s -> schedule.shiftTemplateId() != null && schedule.shiftTemplateId().equals(s.templateId()))
                .findFirst()
                .orElse(null);
            LocalTime from = template != null ? template.start() : schedule.from();
            LocalTime to = template != null ? template.end() : schedule.to();
            if (from == null || to == null || time.isBefore(minus(from, rule.preMinutes())) || !time.isBefore(to)) {
                continue;
            }
            long away = Math.abs(Duration.between(from, time).toMinutes());
            if (away < distance) {
                distance = away;
                best = schedule.disciplineId();
            }
        }
        return best == null ? null : fixed(checkIn, AttributionSource.PREFERRED_SCHEDULE, List.of(best));
    }

    private record Candidate(PlanDiscipline plan, List<ClassShift> shifts) {
        boolean directed() {
            return shifts.stream().anyMatch(ClassShift::directed);
        }

        LocalTime start() {
            return shifts.stream().map(ClassShift::start).min(Comparator.naturalOrder()).orElse(LocalTime.MAX);
        }
    }

    private Resolution cascade(CheckIn checkIn, List<CheckIn> day, Map<UUID, Resolution> resolutions) {
        List<Candidate> candidates = checkIn.plan().stream()
            .map(plan -> new Candidate(plan, accepting(checkIn, plan)))
            .filter(candidate -> !candidate.shifts().isEmpty())
            .toList();
        Comparator<Candidate> byPriority = Comparator.comparingInt(c -> c.plan().priority());
        Candidate winner = rule.ordering() == OrderingMode.CHRONOLOGICAL_ORDER
            ? candidates.stream()
                .min(Comparator.comparing((Candidate c) -> !c.directed()).thenComparing(Candidate::start).thenComparing(byPriority))
                .orElse(null)
            : candidates.stream()
                .filter(c -> c.plan().dailyLimit() == null
                    || countedOn(day, resolutions, c.plan().disciplineId()) < c.plan().dailyLimit())
                .min(byPriority)
                .orElse(null);
        if (winner == null) {
            return null;
        }
        return new Resolution(AttributionSource.PRIORITY_CASCADE,
            Map.of(winner.plan().disciplineId(), winner.shifts().stream().map(ClassShift::key).toList()));
    }

    /** Turnos que aceptan la hora: en una disciplina con horario, los de la ventana de entrada. */
    private List<ClassShift> accepting(CheckIn checkIn, PlanDiscipline plan) {
        LocalTime time = checkIn.local().toLocalTime();
        List<ClassShift> matching = shiftsOf(checkIn, plan.disciplineId()).stream()
            .filter(shift -> plan.referential() ? inEntryWindow(shift, time) : covers(shift, time))
            .toList();
        return nearest(matching, time);
    }

    private boolean inEntryWindow(ClassShift shift, LocalTime time) {
        if (time.isBefore(minus(shift.start(), rule.preMinutes()))) {
            return false;
        }
        if (!time.isBefore(shift.end())) {
            return false;
        }
        return rule.postMinutes() == null
            || Duration.between(shift.start(), time).toMinutes() <= rule.postMinutes();
    }

    /** Una disciplina ya decidida: su turno en curso o, si tiene horario, el que está por empezar. */
    private Resolution fixed(CheckIn checkIn, AttributionSource source, List<UUID> disciplineIds) {
        LocalTime time = checkIn.local().toLocalTime();
        Map<UUID, List<String>> disciplines = new LinkedHashMap<>();
        for (UUID disciplineId : disciplineIds) {
            List<ClassShift> own = shiftsOf(checkIn, disciplineId);
            List<ClassShift> matching = own.stream().filter(shift -> covers(shift, time)).toList();
            boolean referential = checkIn.plan().stream()
                .anyMatch(p -> p.disciplineId().equals(disciplineId) && p.referential());
            if (matching.isEmpty() && referential) {
                matching = nearest(own.stream()
                    .filter(shift -> time.isBefore(shift.start()) && !time.isBefore(minus(shift.start(), rule.preMinutes())))
                    .toList(), time);
            }
            disciplines.put(disciplineId, matching.stream().map(ClassShift::key).toList());
        }
        return new Resolution(source, disciplines);
    }

    private List<ClassShift> shiftsOf(CheckIn checkIn, UUID disciplineId) {
        return timetable.getOrDefault(checkIn.local().toLocalDate(), List.of()).stream()
            .filter(shift -> disciplineId.equals(shift.disciplineId()))
            .toList();
    }

    private int countedOn(List<CheckIn> day, Map<UUID, Resolution> resolutions, UUID disciplineId) {
        Instant last = null;
        int counted = 0;
        for (CheckIn checkIn : day) {
            Resolution resolution = resolutions.get(checkIn.id());
            if (resolution == null || !resolution.disciplines().containsKey(disciplineId)) {
                continue;
            }
            if (last == null || Duration.between(last, checkIn.instant()).compareTo(window) >= 0) {
                counted++;
                last = checkIn.instant();
            }
        }
        return counted;
    }

    private Map<UUID, Attribution> credit(List<CheckIn> ordered, Map<UUID, Resolution> resolutions) {
        Map<List<UUID>, Instant> lastCounted = new HashMap<>();
        Map<UUID, Attribution> result = new LinkedHashMap<>();
        for (CheckIn checkIn : ordered) {
            Resolution resolution = resolutions.get(checkIn.id());
            if (resolution == null) {
                result.put(checkIn.id(), new Attribution(checkIn.id(), null, List.of()));
                continue;
            }
            List<Attribution.Credit> credits = new ArrayList<>();
            resolution.disciplines().forEach((disciplineId, shiftKeys) -> {
                List<UUID> who = List.of(checkIn.customerId() != null ? checkIn.customerId() : checkIn.id(), disciplineId);
                Instant previous = lastCounted.get(who);
                boolean duplicate = previous != null
                    && Duration.between(previous, checkIn.instant()).compareTo(window) < 0;
                if (!duplicate) {
                    lastCounted.put(who, checkIn.instant());
                }
                credits.add(new Attribution.Credit(disciplineId, shiftKeys, duplicate));
            });
            result.put(checkIn.id(), new Attribution(checkIn.id(), resolution.source(), List.copyOf(credits)));
        }
        return result;
    }

    private static boolean covers(ClassShift shift, LocalTime time) {
        return !time.isBefore(shift.start()) && time.isBefore(shift.end());
    }

    /** Si varios turnos aceptan la hora, gana el que empieza más cerca; los simultáneos quedan juntos. */
    private static List<ClassShift> nearest(List<ClassShift> shifts, LocalTime time) {
        if (shifts.size() < 2) {
            return shifts;
        }
        long best = shifts.stream().mapToLong(s -> Math.abs(Duration.between(s.start(), time).toMinutes())).min().orElse(0);
        return shifts.stream().filter(s -> Math.abs(Duration.between(s.start(), time).toMinutes()) == best).toList();
    }

    private static LocalTime minus(LocalTime time, int minutes) {
        return time.toSecondOfDay() < minutes * 60 ? LocalTime.MIN : time.minusMinutes(minutes);
    }
}

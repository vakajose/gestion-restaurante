package com.restaurant.app.modules.compensation.internal.infrastructure;

import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.compensation.internal.application.BranchActivity;
import com.restaurant.app.modules.compensation.internal.application.Visit;
import com.restaurant.app.modules.compensation.internal.application.VisitLookup;
import com.restaurant.app.modules.compensation.internal.domain.ClassShift;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineDto;
import com.restaurant.app.modules.scheduling.api.DisciplineMode;
import com.restaurant.app.modules.scheduling.api.SchedulingPublicApi;
import com.restaurant.app.modules.subscriptions.api.ContractDisciplinesApi;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPublicApi;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class BranchActivityAdapter implements BranchActivity, VisitLookup {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";

    private final BranchPublicApi branches;
    private final ConfigurationPublicApi configuration;
    private final SchedulingPublicApi scheduling;
    private final SubscriptionPublicApi subscriptions;
    private final ContractDisciplinesApi contracts;

    BranchActivityAdapter(
        BranchPublicApi branches,
        ConfigurationPublicApi configuration,
        SchedulingPublicApi scheduling,
        SubscriptionPublicApi subscriptions,
        ContractDisciplinesApi contracts
    ) {
        this.branches = branches;
        this.configuration = configuration;
        this.scheduling = scheduling;
        this.subscriptions = subscriptions;
        this.contracts = contracts;
    }

    public static List<Visit> visitsOf(List<GrantedAttendanceRecordDto> records) {
        return records.stream()
            .map(r -> new Visit(r.id(), r.customerId(), r.subscriptionId(), r.planId(), r.checkedInAt()))
            .toList();
    }

    public static List<ClassShift> worked(List<CalendarShiftDto> shifts) {
        return shifts.stream()
            .filter(s -> s.coverageStatus() != null && s.coverageStatus().countsAsWorkedShift())
            .map(s -> new ClassShift(s.shiftKey(), s.disciplineId(), s.disciplineMode() == DisciplineMode.DIRECTED_CLASS,
                s.shiftDate(), s.startTime(), s.endTime(), s.templateId()))
            .toList();
    }

    @Override
    public ZoneId zone(UUID branchId) {
        String timezone = branches.getBranchTimezone(branchId);
        return ZoneId.of(timezone != null && !timezone.isBlank() ? timezone.trim() : DEFAULT_TIMEZONE);
    }

    @Override
    public int dedupMinutes(UUID tenantId, UUID branchId) {
        return Math.max(0, configuration.getInt(SystemParameter.SCHEDULING_ATTENDANCE_DEDUP_MINUTES, branchId, tenantId));
    }

    @Override
    public List<Visit> visits(UUID tenantId, UUID branchId, LocalDate from, LocalDate to) {
        ZoneId zone = zone(branchId);
        return visitsOf(subscriptions.listGrantedAttendances(
            tenantId, branchId, from.atStartOfDay(zone).toInstant(), to.plusDays(1).atStartOfDay(zone).toInstant()));
    }

    @Override
    public List<ClassShift> workedShifts(UUID tenantId, UUID branchId, LocalDate from, LocalDate to) {
        return worked(shifts(tenantId, branchId, from, to));
    }

    @Override
    public Map<UUID, Set<UUID>> coachesByDiscipline(UUID tenantId, UUID branchId, LocalDate from, LocalDate to) {
        return shifts(tenantId, branchId, from, to).stream()
            .filter(s -> s.assignedStaffId() != null && s.disciplineId() != null
                && s.coverageStatus() != null && s.coverageStatus().countsAsWorkedShift())
            .collect(Collectors.groupingBy(CalendarShiftDto::disciplineId,
                Collectors.mapping(CalendarShiftDto::assignedStaffId, Collectors.toSet())));
    }

    @Override
    public Map<UUID, String> disciplineNames(UUID tenantId) {
        return scheduling.listDisciplines(tenantId, null, null).stream()
            .filter(d -> Objects.nonNull(d.name()))
            .collect(Collectors.toMap(DisciplineDto::id, DisciplineDto::name));
    }

    @Override
    public Optional<Moment> find(UUID tenantId, UUID attendanceId) {
        return contracts.findGrantedAttendance(tenantId, attendanceId)
            .map(a -> new Moment(a.branchId(), a.checkedInAt()));
    }

    private List<CalendarShiftDto> shifts(UUID tenantId, UUID branchId, LocalDate from, LocalDate to) {
        return scheduling.listEffectiveShifts(tenantId, branchId, from, to, null, null, null);
    }
}

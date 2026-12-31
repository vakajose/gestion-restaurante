package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.compensation.api.AssignStaffPolicyRequest;
import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPeriodUnit;
import com.restaurant.app.modules.compensation.api.CompensationPolicyConfigDto;
import com.restaurant.app.modules.compensation.api.CompensationPolicyDto;
import com.restaurant.app.modules.compensation.api.CompensationPublicApi;
import com.restaurant.app.modules.compensation.internal.application.AttributionService;
import com.restaurant.app.modules.compensation.internal.infrastructure.BranchActivityAdapter;
import com.restaurant.app.modules.compensation.api.CompensationReportSnapshotDto;
import com.restaurant.app.modules.compensation.api.CompensationReportSummaryDto;
import com.restaurant.app.modules.compensation.api.CreateCompensationPolicyRequest;
import com.restaurant.app.modules.compensation.api.CreateSettlementBatchRequest;
import com.restaurant.app.modules.compensation.api.PlanSessionBreakdownDto;
import com.restaurant.app.modules.compensation.api.SettlementItemType;
import com.restaurant.app.modules.compensation.api.SettlementManualLineRequest;
import com.restaurant.app.modules.compensation.api.SettlementStatus;
import com.restaurant.app.modules.compensation.api.ShiftEvaluationLineDto;
import com.restaurant.app.modules.compensation.api.ShiftPlanBreakdownDto;
import com.restaurant.app.modules.compensation.api.StaffCompensationPolicyDto;
import com.restaurant.app.modules.compensation.api.StaffEvaluationSnapshotDto;
import com.restaurant.app.modules.compensation.api.StaffPolicyAssignmentDto;
import com.restaurant.app.modules.compensation.api.StaffSettlementBatchDto;
import com.restaurant.app.modules.compensation.api.StaffSettlementItemDto;
import com.restaurant.app.modules.compensation.api.UpdateCompensationPolicyRequest;
import com.restaurant.app.modules.compensation.api.UpdateSettlementDraftRequest;
import com.restaurant.app.modules.compensation.api.UpsertCompensationPolicyRequest;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.DisciplineDto;
import com.restaurant.app.modules.scheduling.api.SchedulingPublicApi;
import com.restaurant.app.modules.staff.api.StaffMemberDto;
import com.restaurant.app.modules.staff.api.StaffPublicApi;
import com.restaurant.app.modules.staff.api.StaffStatus;
import com.restaurant.app.modules.subscriptions.api.GrantedAttendanceRecordDto;
import com.restaurant.app.modules.subscriptions.api.SubscriptionPublicApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
class CompensationServiceImpl implements CompensationPublicApi {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";
    private static final DateTimeFormatter UI_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final List<SettlementStatus> ACTIVE_SETTLEMENT_STATUSES = List.of(
        SettlementStatus.APPROVED,
        SettlementStatus.PAID
    );

    private final CompensationPolicyRepository catalogPolicyRepository;
    private final StaffPolicyAssignmentRepository assignmentRepository;
    private final StaffCompensationPolicyRepository legacyPolicyRepository;
    private final StaffSettlementBatchRepository batchRepository;
    private final StaffSettlementItemRepository itemRepository;
    private final CompensationStrategyRegistry strategyRegistry;
    private final StaffPublicApi staffPublicApi;
    private final SchedulingPublicApi schedulingPublicApi;
    private final SubscriptionPublicApi subscriptionPublicApi;
    private final BranchPublicApi branchPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;
    private final AttributionService attributionService;

    CompensationServiceImpl(
        CompensationPolicyRepository catalogPolicyRepository,
        StaffPolicyAssignmentRepository assignmentRepository,
        StaffCompensationPolicyRepository legacyPolicyRepository,
        StaffSettlementBatchRepository batchRepository,
        StaffSettlementItemRepository itemRepository,
        CompensationStrategyRegistry strategyRegistry,
        StaffPublicApi staffPublicApi,
        SchedulingPublicApi schedulingPublicApi,
        SubscriptionPublicApi subscriptionPublicApi,
        BranchPublicApi branchPublicApi,
        ConfigurationPublicApi configurationPublicApi,
        AttributionService attributionService
    ) {
        this.catalogPolicyRepository = catalogPolicyRepository;
        this.assignmentRepository = assignmentRepository;
        this.legacyPolicyRepository = legacyPolicyRepository;
        this.batchRepository = batchRepository;
        this.itemRepository = itemRepository;
        this.strategyRegistry = strategyRegistry;
        this.staffPublicApi = staffPublicApi;
        this.schedulingPublicApi = schedulingPublicApi;
        this.subscriptionPublicApi = subscriptionPublicApi;
        this.attributionService = attributionService;
        this.branchPublicApi = branchPublicApi;
        this.configurationPublicApi = configurationPublicApi;
    }

    // ==================== Catálogo Reutilizable de Políticas (1:N) ====================

    @Transactional(readOnly = true)
    public List<CompensationPolicyDto> listCatalogPolicies(boolean activeOnly) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<CompensationPolicy> rows = activeOnly
            ? catalogPolicyRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderByNameAsc(tenantId)
            : catalogPolicyRepository.findByTenantIdAndDeletedAtIsNullOrderByActiveDescNameAsc(tenantId);
        return rows.stream().map(p -> toCatalogPolicyDto(tenantId, p)).toList();
    }

    @Transactional
    public CompensationPolicyDto createCatalogPolicy(CreateCompensationPolicyRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }
        validatePolicyParams(req.compensationMode(), req.periodUnit(), req.rateAmount(), req.config());

        CompensationPolicy policy = new CompensationPolicy(
            UUID.randomUUID(),
            tenantId,
            req.branchId(),
            req.name().trim(),
            req.compensationMode(),
            req.compensationMode() == CompensationMode.FIXED_PERIOD ? req.periodUnit() : null,
            req.rateAmount().setScale(2, RoundingMode.HALF_UP),
            sanitizeConfig(req.compensationMode(), req.config()),
            trimOrNull(req.notes())
        );
        return toCatalogPolicyDto(tenantId, catalogPolicyRepository.save(policy));
    }

    @Transactional
    public CompensationPolicyDto updateCatalogPolicy(UUID policyId, UpdateCompensationPolicyRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        CompensationPolicy policy = catalogPolicyRepository.findByIdAndTenantIdAndDeletedAtIsNull(policyId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Política de compensación", policyId));
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }
        validatePolicyParams(req.compensationMode(), req.periodUnit(), req.rateAmount(), req.config());

        policy.setBranchId(req.branchId());
        policy.setName(req.name().trim());
        policy.setCompensationMode(req.compensationMode());
        policy.setPeriodUnit(req.compensationMode() == CompensationMode.FIXED_PERIOD ? req.periodUnit() : null);
        policy.setRateAmount(req.rateAmount().setScale(2, RoundingMode.HALF_UP));
        policy.setConfig(sanitizeConfig(req.compensationMode(), req.config()));
        policy.setNotes(trimOrNull(req.notes()));
        return toCatalogPolicyDto(tenantId, catalogPolicyRepository.save(policy));
    }

    @Transactional
    public CompensationPolicyDto updateCatalogPolicyStatus(UUID policyId, boolean active) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        CompensationPolicy policy = catalogPolicyRepository.findByIdAndTenantIdAndDeletedAtIsNull(policyId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Política de compensación", policyId));
        policy.setActive(active);
        return toCatalogPolicyDto(tenantId, catalogPolicyRepository.save(policy));
    }

    @Transactional
    public void deleteCatalogPolicy(UUID policyId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        CompensationPolicy policy = catalogPolicyRepository.findByIdAndTenantIdAndDeletedAtIsNull(policyId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Política de compensación", policyId));
        long activeCount = assignmentRepository.countByTenantIdAndPolicyIdAndEffectiveUntilIsNull(tenantId, policyId);
        if (activeCount > 0) {
            throw new BusinessRuleException(
                "No se puede archivar la política porque tiene " + activeCount + " asignación(es) vigente(s) en colaboradores."
            );
        }
        policy.setActive(false);
        policy.setDeletedAt(Instant.now());
        policy.setDeletedBy(TenantContextHolder.getUserId());
        catalogPolicyRepository.save(policy);
    }

    // ==================== Asignaciones Históricas por Colaborador ====================

    @Transactional(readOnly = true)
    public List<StaffPolicyAssignmentDto> listAssignments(UUID staffMemberId, boolean includeHistory) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<StaffPolicyAssignment> assignments = assignmentRepository.findAssignments(tenantId, staffMemberId, includeHistory);
        return enrichAssignments(tenantId, assignments);
    }

    @Transactional
    public StaffPolicyAssignmentDto assignPolicy(AssignStaffPolicyRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMemberDto staff = staffPublicApi.getStaffMember(tenantId, req.staffMemberId());
        CompensationPolicy policy = catalogPolicyRepository.findByIdAndTenantIdAndDeletedAtIsNull(req.policyId(), tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Política de compensación", req.policyId()));
        if (!policy.isActive()) {
            throw new BusinessRuleException("No se puede asignar una política desactivada.");
        }
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }

        UUID effectiveBranch = req.branchId() != null ? req.branchId() : staff.branchId();
        LocalDate effectiveFrom = req.effectiveFrom() != null
            ? req.effectiveFrom()
            : LocalDate.now(resolveBranchZone(effectiveBranch));

        Optional<StaffPolicyAssignment> openOpt = assignmentRepository.findOpenAssignment(
            tenantId, req.staffMemberId(), req.disciplineId()
        );
        if (openOpt.isPresent()) {
            StaffPolicyAssignment open = openOpt.get();
            if (open.getPolicyId().equals(req.policyId())) {
                if (req.notes() != null) {
                    open.setNotes(trimOrNull(req.notes()));
                    assignmentRepository.save(open);
                }
                return enrichAssignments(tenantId, List.of(open)).getFirst();
            }
            LocalDate closedUntil = effectiveFrom.isAfter(open.getEffectiveFrom())
                ? effectiveFrom.minusDays(1)
                : open.getEffectiveFrom();
            open.setEffectiveUntil(closedUntil);
            assignmentRepository.saveAndFlush(open);
        }

        StaffPolicyAssignment created = assignmentRepository.save(new StaffPolicyAssignment(
            UUID.randomUUID(),
            tenantId,
            effectiveBranch,
            req.staffMemberId(),
            req.disciplineId(),
            policy.getId(),
            effectiveFrom,
            trimOrNull(req.notes()),
            TenantContextHolder.getUserId()
        ));
        return enrichAssignments(tenantId, List.of(created)).getFirst();
    }

    @Transactional
    public void endAssignment(UUID assignmentId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffPolicyAssignment existing = assignmentRepository.findByIdAndTenantId(assignmentId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Asignación de política", assignmentId));
        if (existing.getEffectiveUntil() != null) {
            return;
        }
        LocalDate today = LocalDate.now(resolveBranchZone(existing.getBranchId()));
        LocalDate endDate = today.isBefore(existing.getEffectiveFrom()) ? existing.getEffectiveFrom() : today;
        existing.setEffectiveUntil(endDate);
        assignmentRepository.save(existing);
    }

    // ==================== Compatibilidad Endpoints Legacy /policies ====================

    @Transactional(readOnly = true)
    public List<StaffCompensationPolicyDto> listPolicies(UUID staffMemberId) {
        List<StaffPolicyAssignmentDto> current = listAssignments(staffMemberId, false);
        if (!current.isEmpty()) {
            return current.stream()
                .map(a -> new StaffCompensationPolicyDto(
                    a.policyId(),
                    a.tenantId(),
                    a.branchId(),
                    a.staffMemberId(),
                    a.staffMemberName(),
                    a.disciplineId(),
                    a.disciplineName(),
                    a.compensationMode(),
                    a.compensationModeLabel(),
                    a.periodUnit(),
                    a.periodUnitLabel(),
                    a.rateAmount(),
                    a.effectiveFrom(),
                    a.current(),
                    a.notes(),
                    a.createdAt(),
                    a.createdAt()
                ))
                .toList();
        }
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<StaffCompensationPolicy> legacy = legacyPolicyRepository.findActivePolicies(tenantId, staffMemberId);
        Map<UUID, String> staffNames = resolveStaffNames(tenantId);
        Map<UUID, String> disciplineNames = resolveDisciplineNames(tenantId);
        return legacy.stream().map(p -> toLegacyPolicyDto(p, staffNames, disciplineNames)).toList();
    }

    @Transactional
    public StaffCompensationPolicyDto upsertPolicy(UpsertCompensationPolicyRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMemberDto staff = staffPublicApi.getStaffMember(tenantId, req.staffMemberId());
        validatePolicyParams(req.compensationMode(), req.periodUnit(), req.rateAmount(), CompensationPolicyConfigDto.empty());

        CompensationPolicyDto createdPolicy = createCatalogPolicy(new CreateCompensationPolicyRequest(
            req.branchId(),
            staff.fullName() + " — " + req.compensationMode().displayName(),
            req.compensationMode(),
            req.periodUnit(),
            req.rateAmount(),
            CompensationPolicyConfigDto.empty(),
            req.notes()
        ));
        StaffPolicyAssignmentDto assigned = assignPolicy(new AssignStaffPolicyRequest(
            req.branchId(),
            req.staffMemberId(),
            req.disciplineId(),
            createdPolicy.id(),
            req.effectiveFrom(),
            req.notes()
        ));
        return new StaffCompensationPolicyDto(
            assigned.policyId(),
            assigned.tenantId(),
            assigned.branchId(),
            assigned.staffMemberId(),
            assigned.staffMemberName(),
            assigned.disciplineId(),
            assigned.disciplineName(),
            assigned.compensationMode(),
            assigned.compensationModeLabel(),
            assigned.periodUnit(),
            assigned.periodUnitLabel(),
            assigned.rateAmount(),
            assigned.effectiveFrom(),
            true,
            assigned.notes(),
            assigned.createdAt(),
            assigned.createdAt()
        );
    }

    // ==================== Evaluación Dinámica Al Vuelo (Solo Lectura) ====================

    @Transactional(readOnly = true)
    public StaffEvaluationSnapshotDto evaluateStaff(
        UUID branchId,
        UUID staffMemberId,
        LocalDate fromDate,
        LocalDate toDate,
        UUID disciplineId
    ) {
        return evaluateStaff(branchId, staffMemberId, fromDate, toDate, disciplineId, null);
    }

    @Transactional(readOnly = true)
    public StaffEvaluationSnapshotDto evaluateStaff(
        UUID branchId,
        UUID staffMemberId,
        LocalDate fromDate,
        LocalDate toDate,
        UUID disciplineId,
        String timeRangeLabel
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        if (staffMemberId == null) {
            throw new ValidationException("El colaborador es obligatorio para evaluar.");
        }
        if (fromDate == null || toDate == null) {
            throw new ValidationException("Las fechas inicial y final son obligatorias.");
        }
        if (fromDate.isAfter(toDate)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la fecha final.");
        }

        StaffMemberDto staff = staffPublicApi.getStaffMember(tenantId, staffMemberId);
        UUID effectiveBranchId = resolveEffectiveBranchId(tenantId, branchId, staff.branchId());
        if (effectiveBranchId == null) {
            throw new ValidationException("Debes seleccionar una sucursal para evaluar los turnos.");
        }
        branchPublicApi.getBranchById(tenantId, effectiveBranchId);
        ZoneId branchZone = resolveBranchZone(effectiveBranchId);

        int dedupMinutes = Math.max(
            0,
            configurationPublicApi.getInt(SystemParameter.SCHEDULING_ATTENDANCE_DEDUP_MINUTES, effectiveBranchId, tenantId)
        );
        String enforcementMode = configurationPublicApi.getString(
            SystemParameter.STAFF_ATTENDANCE_ENFORCEMENT_MODE, effectiveBranchId, tenantId
        );
        String enforcementLabel = "STRICT_CHECKIN".equalsIgnoreCase(enforcementMode)
            ? "Estricto por marcación de personal (Etapa 2)"
            : "Abierto por calendario (con excepciones)";

        List<CalendarShiftDto> branchShifts = schedulingPublicApi.listEffectiveShifts(
            tenantId, effectiveBranchId, fromDate, toDate, null, null, null
        );
        Instant fromUtc = fromDate.atStartOfDay(branchZone).toInstant();
        Instant toExclusiveUtc = toDate.plusDays(1).atStartOfDay(branchZone).toInstant();
        List<GrantedAttendanceRecordDto> rawAttendances = subscriptionPublicApi.listGrantedAttendances(
            tenantId, effectiveBranchId, fromUtc, toExclusiveUtc
        );

        AttributionService.Result attribution = attributionService.attribute(
            tenantId,
            effectiveBranchId,
            BranchActivityAdapter.visitsOf(rawAttendances),
            BranchActivityAdapter.worked(branchShifts)
        );

        ShiftAttendanceEvaluator.EvaluationResult eval = ShiftAttendanceEvaluator.evaluate(
            branchZone,
            branchShifts,
            rawAttendances,
            dedupMinutes,
            staffMemberId,
            disciplineId,
            timeRangeLabel,
            attribution.byVisit()
        );

        // Cargar asignaciones históricas del colaborador + políticas asociadas
        List<StaffPolicyAssignment> allAssignments = assignmentRepository.findAssignments(tenantId, staffMemberId, true);
        Map<UUID, CompensationPolicy> policyById = loadPoliciesById(tenantId, allAssignments);
        List<StaffPolicyAssignmentDto> currentAssignmentDtos = enrichAssignments(
            tenantId,
            allAssignments.stream().filter(StaffPolicyAssignment::isCurrent).toList()
        );

        CompensationPolicySnapshot primarySnapshot = resolvePrimaryPolicySnapshot(
            allAssignments, policyById, disciplineId, toDate
        );

        BigDecimal totalHours = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumLineAmounts = BigDecimal.ZERO;
        BigDecimal totalSessionValue = BigDecimal.ZERO;
        List<ShiftEvaluationLineDto> pricedLines = new ArrayList<>(eval.lines().size());
        List<ShiftPlanBreakdownDto> shiftBreakdowns = new ArrayList<>();
        Map<String, GlobalPlanAcc> globalPlanMap = new LinkedHashMap<>();

        for (ShiftEvaluationLineDto line : eval.lines()) {
            totalHours = totalHours.add(line.hoursWorked());
            CompensationPolicySnapshot linePolicy = resolvePolicyForShift(
                allAssignments, policyById, line.disciplineId(), line.shiftDate(), primarySnapshot
            );
            List<GrantedAttendanceRecordDto> shiftValidAttendances = eval.validAttendancesByShiftKey()
                .getOrDefault(line.shiftKey(), List.of());

            CompensationStrategy strategy = strategyRegistry.get(linePolicy.mode());
            CompensationStrategy.ShiftCalculationResult calc = strategy.evaluateShift(
                new CompensationStrategy.ShiftCalculationContext(
                    fromDate,
                    toDate,
                    linePolicy,
                    line.shiftKey(),
                    line.shiftDate(),
                    line.startTime(),
                    line.endTime(),
                    line.hoursWorked(),
                    line.disciplineId(),
                    line.disciplineName(),
                    line.disciplineMode(),
                    line.coverageStatus(),
                    shiftValidAttendances,
                    eval.globalValidAttendancesBySubscription(),
                    attribution.shares()
                )
            );

            sumLineAmounts = sumLineAmounts.add(calc.compensationAmount());
            totalSessionValue = totalSessionValue.add(calc.totalSessionValue());

            if (!calc.planBreakdown().isEmpty()) {
                shiftBreakdowns.add(new ShiftPlanBreakdownDto(
                    line.shiftKey(),
                    line.shiftDate(),
                    line.timeRangeLabel(),
                    line.disciplineId(),
                    line.disciplineName(),
                    linePolicy.policyName(),
                    linePolicy.mode(),
                    linePolicy.mode().displayName(),
                    line.validAttendances(),
                    line.uniqueCustomers(),
                    calc.totalSessionValue(),
                    calc.compensationAmount(),
                    line.overlapWarning(),
                    calc.planBreakdown()
                ));
                for (PlanSessionBreakdownDto pb : calc.planBreakdown()) {
                    String key = (pb.planId() != null ? pb.planId().toString() : pb.planName()) + "|" + pb.percentageApplied();
                    globalPlanMap.computeIfAbsent(key, ignored -> new GlobalPlanAcc(pb)).merge(pb);
                }
            }

            pricedLines.add(new ShiftEvaluationLineDto(
                line.shiftKey(),
                line.branchId(),
                line.shiftDate(),
                line.startTime(),
                line.endTime(),
                line.timeRangeLabel(),
                line.disciplineId(),
                line.disciplineName(),
                line.disciplineMode(),
                line.defaultOpenDiscipline(),
                line.staffMemberId(),
                line.staffMemberName(),
                line.coverageStatus(),
                line.coverageStatusLabel(),
                line.hoursWorked(),
                line.validAttendances(),
                line.uniqueCustomers(),
                line.rawCheckIns(),
                line.overlapWarning(),
                line.overlapNote(),
                calc.compensationAmount()
            ));
        }

        BigDecimal periodBase = strategyRegistry.get(primarySnapshot.mode()).evaluatePeriodBase(primarySnapshot);
        BigDecimal suggestedAmount = periodBase.add(sumLineAmounts).setScale(2, RoundingMode.HALF_UP);

        // Sugerencia de próximo corte + guarda de solapamiento con liquidaciones activas
        LocalDate suggestedNextFrom = batchRepository
            .findFirstByTenantIdAndStaffMemberIdAndStatusInOrderByPeriodToDesc(tenantId, staffMemberId, ACTIVE_SETTLEMENT_STATUSES)
            .map(b -> b.getPeriodTo().plusDays(1))
            .orElse(null);

        List<StaffSettlementBatch> overlapping = batchRepository.findOverlappingBatches(
            tenantId, staffMemberId, ACTIVE_SETTLEMENT_STATUSES, fromDate, toDate
        );
        boolean hasOverlap = !overlapping.isEmpty();
        String overlapWarning = null;
        if (hasOverlap) {
            StaffSettlementBatch first = overlapping.getFirst();
            overlapWarning = "Este rango se cruza con un corte existente ("
                + first.getPeriodFrom().format(UI_DATE_FMT) + " al " + first.getPeriodTo().format(UI_DATE_FMT)
                + ", estado: " + first.getStatus().displayName() + ").";
        }

        List<PlanSessionBreakdownDto> globalPlanBreakdown = globalPlanMap.values().stream()
            .map(GlobalPlanAcc::toDto)
            .toList();

        return new StaffEvaluationSnapshotDto(
            effectiveBranchId,
            staff.id(),
            staff.fullName(),
            fromDate,
            toDate,
            dedupMinutes,
            enforcementMode,
            enforcementLabel,
            pricedLines.size(),
            totalHours,
            eval.validAttendancesCount(),
            eval.uniqueCustomersCount(),
            eval.rawCheckInsCount(),
            eval.hadOverlaps(),
            primarySnapshot.mode(),
            primarySnapshot.mode().displayName(),
            suggestedAmount,
            pricedLines,
            primarySnapshot.policyId(),
            primarySnapshot.policyName(),
            primarySnapshot.config(),
            primarySnapshot.rateAmount(),
            primarySnapshot.periodUnit(),
            currentAssignmentDtos,
            suggestedNextFrom,
            hasOverlap,
            overlapWarning,
            totalSessionValue.setScale(2, RoundingMode.HALF_UP),
            globalPlanBreakdown,
            shiftBreakdowns
        );
    }

    // ==================== Cortes y Liquidaciones ====================

    @Transactional(readOnly = true)
    public List<StaffSettlementBatchDto> listSettlements(
        UUID branchId,
        UUID staffMemberId,
        SettlementStatus status,
        LocalDate fromDate,
        LocalDate toDate
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<StaffSettlementBatch> batches = batchRepository.searchBatches(
            tenantId, branchId, staffMemberId, status, fromDate, toDate
        );
        return enrichBatches(tenantId, batches);
    }

    @Transactional(readOnly = true)
    public StaffSettlementBatchDto getSettlementBatch(UUID batchId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffSettlementBatch batch = batchRepository.findByIdAndTenantId(batchId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Corte de compensación", batchId));
        return enrichBatches(tenantId, List.of(batch)).getFirst();
    }

    @Transactional
    public StaffSettlementBatchDto createSettlementBatch(CreateSettlementBatchRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMemberDto staff = staffPublicApi.getStaffMember(tenantId, req.staffMemberId());
        if (staff.status() != StaffStatus.ACTIVE) {
            throw new BusinessRuleException("No se pueden generar nuevos cortes para un colaborador inactivo.");
        }

        StaffEvaluationSnapshotDto eval = evaluateStaff(
            req.branchId(), req.staffMemberId(), req.periodFrom(), req.periodTo(), req.disciplineId()
        );

        List<SettlementManualLineRequest> manualLines = req.manualLines() != null ? req.manualLines() : List.of();
        BigDecimal manualAdjustment = !manualLines.isEmpty()
            ? sumManualLines(manualLines)
            : (req.manualAdjustment() != null
                ? req.manualAdjustment().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));

        BigDecimal finalAmount = eval.suggestedAmount().add(manualAdjustment).setScale(2, RoundingMode.HALF_UP);
        if (finalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El monto final del corte no puede ser negativo.");
        }

        UUID batchId = UUID.randomUUID();
        StaffSettlementBatch batch = new StaffSettlementBatch(
            batchId,
            tenantId,
            eval.branchId(),
            eval.staffMemberId(),
            req.periodFrom(),
            req.periodTo(),
            eval.shiftsCoveredCount(),
            eval.hoursWorked(),
            eval.validAttendancesCount(),
            eval.uniqueCustomersCount(),
            eval.hadOverlaps(),
            eval.dedupWindowMinutes(),
            eval.suggestedAmount(),
            manualAdjustment,
            finalAmount,
            trimOrNull(req.notes())
        );

        batch.setPolicyId(eval.appliedPolicyId());
        batch.setPolicyName(eval.appliedPolicyName());
        batch.setAppliedMode(eval.appliedMode());
        batch.setAppliedModeLabel(eval.appliedModeLabel());
        batch.setPolicyConfigSnapshot(eval.appliedPolicyConfig());
        batch.setEvidenceSnapshot(new SettlementEvidenceSnapshot(
            eval.totalSessionValue(),
            eval.planBreakdown(),
            eval.shiftPlanBreakdown()
        ));

        Instant now = Instant.now();
        UUID actor = TenantContextHolder.getUserId();
        if (Boolean.TRUE.equals(req.markAsPaid())) {
            batch.setStatus(SettlementStatus.PAID);
            batch.setApprovedAt(now);
            batch.setApprovedBy(actor);
            batch.setPaidAt(now);
            batch.setPaidBy(actor);
        } else if (Boolean.FALSE.equals(req.markAsPaid())) {
            batch.setStatus(SettlementStatus.APPROVED);
            batch.setApprovedAt(now);
            batch.setApprovedBy(actor);
        }

        StaffSettlementBatch savedBatch = batchRepository.save(batch);

        List<StaffSettlementItem> items = new ArrayList<>();
        for (ShiftEvaluationLineDto line : eval.lines()) {
            items.add(new StaffSettlementItem(
                UUID.randomUUID(),
                batchId,
                tenantId,
                SettlementItemType.SHIFT_EVALUATION,
                line.shiftDate(),
                line.disciplineName(),
                line.timeRangeLabel(),
                line.hoursWorked(),
                line.validAttendances(),
                line.uniqueCustomers(),
                line.overlapWarning(),
                line.suggestedAmount(),
                line.suggestedAmount(),
                line.overlapNote()
            ));
        }
        if (eval.appliedMode() == CompensationMode.FIXED_PERIOD && eval.suggestedAmount().compareTo(BigDecimal.ZERO) > 0) {
            items.add(new StaffSettlementItem(
                UUID.randomUUID(),
                batchId,
                tenantId,
                SettlementItemType.FIXED_PERIOD,
                req.periodTo(),
                "Sueldo / Monto fijo del período",
                req.periodFrom() + " al " + req.periodTo(),
                eval.hoursWorked(),
                eval.validAttendancesCount(),
                eval.uniqueCustomersCount(),
                false,
                eval.suggestedAmount(),
                eval.suggestedAmount(),
                null
            ));
        }
        if (!manualLines.isEmpty()) {
            items.addAll(buildManualItems(batchId, tenantId, req.periodTo(), manualLines));
        } else if (manualAdjustment.compareTo(BigDecimal.ZERO) != 0) {
            items.add(new StaffSettlementItem(
                UUID.randomUUID(),
                batchId,
                tenantId,
                SettlementItemType.MANUAL_ADJUSTMENT,
                req.periodTo(),
                "Ajuste manual",
                "Liquidación",
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0,
                0,
                false,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                manualAdjustment,
                trimOrNull(req.notes())
            ));
        }
        if (!items.isEmpty()) {
            itemRepository.saveAll(items);
        }

        return enrichBatches(tenantId, List.of(savedBatch)).getFirst();
    }

    @Transactional
    public StaffSettlementBatchDto updateSettlementDraft(UUID batchId, UpdateSettlementDraftRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffSettlementBatch existing = batchRepository.findByIdAndTenantId(batchId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Corte de compensación", batchId));
        if (existing.getStatus() != SettlementStatus.DRAFT && existing.getStatus() != SettlementStatus.APPROVED) {
            throw new BusinessRuleException("Solo se pueden modificar cortes en estado Borrador o Pendiente de pago.");
        }

        BigDecimal nextAdjustment;
        if (req.manualLines() != null) {
            nextAdjustment = sumManualLines(req.manualLines());
        } else if (req.manualAdjustment() != null) {
            nextAdjustment = req.manualAdjustment().setScale(2, RoundingMode.HALF_UP);
        } else {
            nextAdjustment = existing.getManualAdjustment();
        }

        BigDecimal nextFinal = existing.getCalculatedAmount().add(nextAdjustment).setScale(2, RoundingMode.HALF_UP);
        if (nextFinal.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El monto final del corte no puede ser negativo.");
        }
        existing.setManualAdjustment(nextAdjustment);
        existing.setFinalAmount(nextFinal);
        if (req.notes() != null) {
            existing.setNotes(trimOrNull(req.notes()));
        }

        if (req.manualLines() != null) {
            itemRepository.deleteBySettlementBatchIdAndItemTypeIn(
                batchId,
                List.of(SettlementItemType.MANUAL_ADJUSTMENT, SettlementItemType.MANUAL_BONUS, SettlementItemType.MANUAL_DEDUCTION)
            );
            List<StaffSettlementItem> manualItems = buildManualItems(batchId, tenantId, existing.getPeriodTo(), req.manualLines());
            if (!manualItems.isEmpty()) {
                itemRepository.saveAll(manualItems);
            }
        }

        StaffSettlementBatch saved = batchRepository.save(existing);
        return enrichBatches(tenantId, List.of(saved)).getFirst();
    }

    @Transactional
    public StaffSettlementBatchDto approveSettlement(UUID batchId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffSettlementBatch existing = batchRepository.findByIdAndTenantId(batchId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Corte de compensación", batchId));
        if (existing.getStatus() != SettlementStatus.DRAFT) {
            throw new BusinessRuleException("Solo un corte en Borrador puede pasar a Pendiente de pago.");
        }
        existing.setStatus(SettlementStatus.APPROVED);
        existing.setApprovedAt(Instant.now());
        existing.setApprovedBy(TenantContextHolder.getUserId());
        return enrichBatches(tenantId, List.of(batchRepository.save(existing))).getFirst();
    }

    @Transactional
    public StaffSettlementBatchDto paySettlement(UUID batchId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffSettlementBatch existing = batchRepository.findByIdAndTenantId(batchId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Corte de compensación", batchId));
        if (existing.getStatus() != SettlementStatus.DRAFT && existing.getStatus() != SettlementStatus.APPROVED) {
            throw new BusinessRuleException("Solo un corte en Borrador o Pendiente de pago puede marcarse como pagado.");
        }
        Instant now = Instant.now();
        UUID actor = TenantContextHolder.getUserId();
        if (existing.getApprovedAt() == null) {
            existing.setApprovedAt(now);
            existing.setApprovedBy(actor);
        }
        existing.setStatus(SettlementStatus.PAID);
        existing.setPaidAt(now);
        existing.setPaidBy(actor);
        return enrichBatches(tenantId, List.of(batchRepository.save(existing))).getFirst();
    }

    @Transactional
    public StaffSettlementBatchDto voidSettlement(UUID batchId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffSettlementBatch existing = batchRepository.findByIdAndTenantId(batchId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Corte de compensación", batchId));
        if (existing.getStatus() == SettlementStatus.PAID) {
            throw new BusinessRuleException("Un corte ya pagado no puede anularse.");
        }
        if (existing.getStatus() == SettlementStatus.VOIDED) {
            return enrichBatches(tenantId, List.of(existing)).getFirst();
        }
        existing.setStatus(SettlementStatus.VOIDED);
        return enrichBatches(tenantId, List.of(batchRepository.save(existing))).getFirst();
    }

    // ==================== Report Snapshot (.api para Analytics) ====================

    @Override
    @Transactional(readOnly = true)
    public CompensationReportSnapshotDto getCompensationReport(
        UUID tenantId,
        UUID branchId,
        LocalDate from,
        LocalDate to,
        UUID staffMemberId
    ) {
        List<StaffSettlementBatchDto> batches = enrichBatches(
            tenantId,
            batchRepository.searchBatches(tenantId, branchId, staffMemberId, null, from, to)
        );
        List<StaffMemberDto> staffList = staffPublicApi.listStaff(branchId, null, null, null);
        Map<UUID, StaffMemberDto> staffById = new HashMap<>();
        for (StaffMemberDto s : staffList) {
            staffById.put(s.id(), s);
        }

        Map<UUID, CompensationMode> primaryModeByStaff = new HashMap<>();
        List<StaffPolicyAssignment> currentAssignments = assignmentRepository.findAssignments(tenantId, null, false);
        Map<UUID, CompensationPolicy> polMap = loadPoliciesById(tenantId, currentAssignments);
        for (StaffPolicyAssignment a : currentAssignments) {
            CompensationPolicy pol = polMap.get(a.getPolicyId());
            if (pol == null) continue;
            if (a.getDisciplineId() == null) {
                primaryModeByStaff.put(a.getStaffMemberId(), pol.getCompensationMode());
            } else {
                primaryModeByStaff.putIfAbsent(a.getStaffMemberId(), pol.getCompensationMode());
            }
        }

        BigDecimal totalCalculated = BigDecimal.ZERO;
        BigDecimal totalFinal = BigDecimal.ZERO;
        BigDecimal pendingAmount = BigDecimal.ZERO;
        BigDecimal paidAmount = BigDecimal.ZERO;

        Map<UUID, SummaryAcc> summaryMap = new LinkedHashMap<>();
        for (StaffSettlementBatchDto b : batches) {
            if (b.status() == SettlementStatus.VOIDED) {
                continue;
            }
            totalCalculated = totalCalculated.add(b.calculatedAmount());
            totalFinal = totalFinal.add(b.finalAmount());
            if (b.status() == SettlementStatus.PAID) {
                paidAmount = paidAmount.add(b.finalAmount());
            } else {
                pendingAmount = pendingAmount.add(b.finalAmount());
            }

            SummaryAcc acc = summaryMap.computeIfAbsent(b.staffMemberId(), ignored -> new SummaryAcc(b.staffMemberId(), b.staffMemberName()));
            acc.batchesCount++;
            acc.shiftsCovered += b.shiftsCoveredCount();
            acc.hoursWorked = acc.hoursWorked.add(b.hoursWorked());
            acc.validAttendances += b.validAttendancesCount();
            acc.totalAmount = acc.totalAmount.add(b.finalAmount());
            if (b.status() == SettlementStatus.PAID) {
                acc.paidAmount = acc.paidAmount.add(b.finalAmount());
            } else if (b.status() == SettlementStatus.APPROVED) {
                acc.approvedAmount = acc.approvedAmount.add(b.finalAmount());
            } else {
                acc.pendingAmount = acc.pendingAmount.add(b.finalAmount());
            }
        }

        List<CompensationReportSummaryDto> summaries = summaryMap.values().stream()
            .map(acc -> {
                StaffMemberDto staff = staffById.get(acc.staffMemberId);
                CompensationMode mode = primaryModeByStaff.getOrDefault(acc.staffMemberId, CompensationMode.MANUAL_ONLY);
                return new CompensationReportSummaryDto(
                    acc.staffMemberId,
                    acc.staffMemberName,
                    staff != null ? staff.specialtySummary() : null,
                    mode,
                    mode.displayName(),
                    acc.batchesCount,
                    acc.shiftsCovered,
                    acc.hoursWorked.setScale(2, RoundingMode.HALF_UP),
                    acc.validAttendances,
                    acc.pendingAmount.setScale(2, RoundingMode.HALF_UP),
                    acc.approvedAmount.setScale(2, RoundingMode.HALF_UP),
                    acc.paidAmount.setScale(2, RoundingMode.HALF_UP),
                    acc.totalAmount.setScale(2, RoundingMode.HALF_UP)
                );
            })
            .toList();

        return new CompensationReportSnapshotDto(
            batches.stream().filter(b -> b.status() != SettlementStatus.VOIDED).count(),
            totalCalculated.setScale(2, RoundingMode.HALF_UP),
            totalFinal.setScale(2, RoundingMode.HALF_UP),
            pendingAmount.setScale(2, RoundingMode.HALF_UP),
            paidAmount.setScale(2, RoundingMode.HALF_UP),
            summaries,
            batches
        );
    }

    // ==================== Helpers privados ====================

    private void validatePolicyParams(
        CompensationMode mode,
        CompensationPeriodUnit periodUnit,
        BigDecimal rateAmount,
        CompensationPolicyConfigDto config
    ) {
        if (mode == CompensationMode.FIXED_PERIOD && periodUnit == null) {
            throw new ValidationException("Para modalidad fija por período debes indicar Diario, Semanal, Quincenal o Mensual.");
        }
        if (mode == CompensationMode.SUBSCRIPTION_SESSION_SHARE) {
            if (rateAmount == null || rateAmount.compareTo(HUNDRED) > 0) {
                throw new ValidationException("El porcentaje de participación del colaborador debe estar entre 0% y 100%.");
            }
            if (config != null && config.workingDaysDivisor() != null && config.workingDaysDivisor() <= 0) {
                throw new ValidationException("El divisor de días hábiles debe ser mayor a cero.");
            }
        }
    }

    private CompensationPolicyConfigDto sanitizeConfig(CompensationMode mode, CompensationPolicyConfigDto config) {
        if (mode != CompensationMode.SUBSCRIPTION_SESSION_SHARE) {
            return CompensationPolicyConfigDto.empty();
        }
        if (config == null) {
            return new CompensationPolicyConfigDto(
                com.restaurant.app.modules.compensation.api.SessionValuationBasis.EFFECTIVE_ATTENDANCES,
                null
            );
        }
        Integer workingDays = config.effectiveSessionValuationBasis()
            == com.restaurant.app.modules.compensation.api.SessionValuationBasis.ASSIGNED_CAPACITY
            ? config.workingDaysDivisor()
            : null;
        return new CompensationPolicyConfigDto(
            config.effectiveSessionValuationBasis(), workingDays, config.effectiveMultiAccessCapMode());
    }

    private BigDecimal sumManualLines(List<SettlementManualLineRequest> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (SettlementManualLineRequest line : lines) {
            if (line.itemType() != SettlementItemType.MANUAL_BONUS && line.itemType() != SettlementItemType.MANUAL_DEDUCTION) {
                throw new ValidationException("Cada ajuste manual debe ser Bono manual o Descuento manual.");
            }
            BigDecimal amt = line.amount().setScale(2, RoundingMode.HALF_UP);
            total = line.itemType() == SettlementItemType.MANUAL_DEDUCTION
                ? total.subtract(amt)
                : total.add(amt);
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private List<StaffSettlementItem> buildManualItems(
        UUID batchId,
        UUID tenantId,
        LocalDate refDate,
        List<SettlementManualLineRequest> lines
    ) {
        List<StaffSettlementItem> result = new ArrayList<>(lines.size());
        for (SettlementManualLineRequest line : lines) {
            BigDecimal signed = line.itemType() == SettlementItemType.MANUAL_DEDUCTION
                ? line.amount().negate().setScale(2, RoundingMode.HALF_UP)
                : line.amount().setScale(2, RoundingMode.HALF_UP);
            result.add(new StaffSettlementItem(
                UUID.randomUUID(),
                batchId,
                tenantId,
                line.itemType(),
                refDate,
                line.concept().trim(),
                line.itemType().displayName(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0,
                0,
                false,
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                signed,
                line.concept().trim()
            ));
        }
        return result;
    }

    private Map<UUID, CompensationPolicy> loadPoliciesById(UUID tenantId, List<StaffPolicyAssignment> assignments) {
        Map<UUID, CompensationPolicy> map = new HashMap<>();
        Set<UUID> ids = assignments.stream().map(StaffPolicyAssignment::getPolicyId).collect(java.util.stream.Collectors.toSet());
        if (ids.isEmpty()) {
            return map;
        }
        for (CompensationPolicy p : catalogPolicyRepository.findAllById(ids)) {
            if (tenantId.equals(p.getTenantId())) {
                map.put(p.getId(), p);
            }
        }
        return map;
    }

    private CompensationPolicySnapshot resolvePrimaryPolicySnapshot(
        List<StaffPolicyAssignment> allAssignments,
        Map<UUID, CompensationPolicy> policyById,
        UUID disciplineFilterId,
        LocalDate refDate
    ) {
        if (disciplineFilterId != null) {
            CompensationPolicySnapshot specific = findEffectivePolicy(allAssignments, policyById, disciplineFilterId, refDate);
            if (specific != null) {
                return specific;
            }
        }
        CompensationPolicySnapshot general = findEffectivePolicy(allAssignments, policyById, null, refDate);
        if (general != null) {
            return general;
        }
        // Fallback: cualquier asignación vigente actual
        return allAssignments.stream()
            .filter(StaffPolicyAssignment::isCurrent)
            .map(a -> policyById.get(a.getPolicyId()))
            .filter(p -> p != null)
            .findFirst()
            .map(CompensationPolicy::toSnapshot)
            .orElseGet(CompensationPolicySnapshot::manualDefault);
    }

    private CompensationPolicySnapshot resolvePolicyForShift(
        List<StaffPolicyAssignment> allAssignments,
        Map<UUID, CompensationPolicy> policyById,
        UUID shiftDisciplineId,
        LocalDate shiftDate,
        CompensationPolicySnapshot fallback
    ) {
        if (shiftDisciplineId != null) {
            CompensationPolicySnapshot specific = findEffectivePolicy(allAssignments, policyById, shiftDisciplineId, shiftDate);
            if (specific != null) {
                return specific;
            }
        }
        CompensationPolicySnapshot general = findEffectivePolicy(allAssignments, policyById, null, shiftDate);
        return general != null ? general : fallback;
    }

    private CompensationPolicySnapshot findEffectivePolicy(
        List<StaffPolicyAssignment> assignments,
        Map<UUID, CompensationPolicy> policyById,
        UUID disciplineId,
        LocalDate date
    ) {
        return assignments.stream()
            .filter(a -> disciplineId == null ? a.getDisciplineId() == null : disciplineId.equals(a.getDisciplineId()))
            .filter(a -> a.isEffectiveOn(date))
            .max(Comparator.comparing(StaffPolicyAssignment::getEffectiveFrom).thenComparing(StaffPolicyAssignment::getCreatedAt))
            .map(a -> policyById.get(a.getPolicyId()))
            .map(CompensationPolicy::toSnapshot)
            .orElse(null);
    }

    private CompensationPolicyDto toCatalogPolicyDto(UUID tenantId, CompensationPolicy p) {
        long activeCount = assignmentRepository.countByTenantIdAndPolicyIdAndEffectiveUntilIsNull(tenantId, p.getId());
        return new CompensationPolicyDto(
            p.getId(),
            p.getTenantId(),
            p.getBranchId(),
            p.getName(),
            p.getCompensationMode(),
            p.getCompensationMode().displayName(),
            p.getPeriodUnit(),
            p.getPeriodUnit() != null ? p.getPeriodUnit().displayName() : null,
            p.getRateAmount(),
            p.getConfig(),
            p.isActive(),
            activeCount,
            p.getNotes(),
            p.getCreatedAt(),
            p.getUpdatedAt()
        );
    }

    private List<StaffPolicyAssignmentDto> enrichAssignments(UUID tenantId, List<StaffPolicyAssignment> assignments) {
        if (assignments.isEmpty()) {
            return List.of();
        }
        Map<UUID, CompensationPolicy> policyById = loadPoliciesById(tenantId, assignments);
        Map<UUID, String> staffNames = resolveStaffNames(tenantId);
        Map<UUID, String> disciplineNames = resolveDisciplineNames(tenantId);

        return assignments.stream().map(a -> {
            CompensationPolicy pol = policyById.get(a.getPolicyId());
            CompensationMode mode = pol != null ? pol.getCompensationMode() : CompensationMode.MANUAL_ONLY;
            CompensationPeriodUnit unit = pol != null ? pol.getPeriodUnit() : null;
            return new StaffPolicyAssignmentDto(
                a.getId(),
                a.getTenantId(),
                a.getBranchId(),
                a.getStaffMemberId(),
                staffNames.getOrDefault(a.getStaffMemberId(), "Colaborador"),
                a.getDisciplineId(),
                a.getDisciplineId() != null ? disciplineNames.getOrDefault(a.getDisciplineId(), "Disciplina") : "Contrato general (todas las disciplinas)",
                a.getPolicyId(),
                pol != null ? pol.getName() : "Política archivada",
                mode,
                mode.displayName(),
                unit,
                unit != null ? unit.displayName() : null,
                pol != null ? pol.getRateAmount() : BigDecimal.ZERO,
                pol != null ? pol.getConfig() : CompensationPolicyConfigDto.empty(),
                a.getEffectiveFrom(),
                a.getEffectiveUntil(),
                a.isCurrent(),
                a.getNotes(),
                a.getCreatedAt()
            );
        }).toList();
    }

    private List<StaffSettlementBatchDto> enrichBatches(UUID tenantId, List<StaffSettlementBatch> batches) {
        if (batches.isEmpty()) {
            return List.of();
        }
        List<UUID> batchIds = batches.stream().map(StaffSettlementBatch::getId).toList();
        Map<UUID, List<StaffSettlementItemDto>> itemsByBatch = new HashMap<>();
        for (StaffSettlementItem item : itemRepository.findBySettlementBatchIdInOrderByShiftDateAscCreatedAtAsc(batchIds)) {
            itemsByBatch.computeIfAbsent(item.getSettlementBatchId(), ignored -> new ArrayList<>())
                .add(toItemDto(item));
        }

        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        List<UUID> staffIds = batches.stream().map(StaffSettlementBatch::getStaffMemberId).distinct().toList();
        Map<UUID, StaffMemberDto> staffMap = staffPublicApi.mapStaffByIds(tenantId, staffIds);

        return batches.stream().map(b -> {
            StaffMemberDto s = staffMap.get(b.getStaffMemberId());
            String staffName = s != null
                ? s.fullName()
                : staffPublicApi.findStaffMember(tenantId, b.getStaffMemberId())
                    .map(StaffMemberDto::fullName)
                    .orElse("Colaborador archivado");
            SettlementEvidenceSnapshot ev = b.getEvidenceSnapshot() != null
                ? b.getEvidenceSnapshot()
                : SettlementEvidenceSnapshot.empty();
            return new StaffSettlementBatchDto(
                b.getId(),
                b.getTenantId(),
                b.getBranchId(),
                branchNames.getOrDefault(b.getBranchId(), "Sucursal"),
                b.getStaffMemberId(),
                staffName,
                b.getPeriodFrom(),
                b.getPeriodTo(),
                b.getShiftsCoveredCount(),
                b.getHoursWorked(),
                b.getValidAttendancesCount(),
                b.getUniqueCustomersCount(),
                b.isHadOverlaps(),
                b.getDedupWindowMinutes(),
                b.getCalculatedAmount(),
                b.getManualAdjustment(),
                b.getFinalAmount(),
                b.getStatus(),
                b.getStatus().displayName(),
                b.getApprovedAt(),
                b.getApprovedBy(),
                b.getPaidAt(),
                b.getPaidBy(),
                b.getNotes(),
                b.getCreatedAt(),
                b.getUpdatedAt(),
                itemsByBatch.getOrDefault(b.getId(), List.of()),
                b.getPolicyId(),
                b.getPolicyName(),
                b.getAppliedMode(),
                b.getAppliedModeLabel() != null
                    ? b.getAppliedModeLabel()
                    : (b.getAppliedMode() != null ? b.getAppliedMode().displayName() : null),
                b.getPolicyConfigSnapshot(),
                ev.totalSessionValue(),
                ev.planBreakdown(),
                ev.shiftPlanBreakdown()
            );
        }).toList();
    }

    private StaffSettlementItemDto toItemDto(StaffSettlementItem i) {
        return new StaffSettlementItemDto(
            i.getId(),
            i.getSettlementBatchId(),
            i.getItemType(),
            i.getItemType().displayName(),
            i.getShiftDate(),
            i.getDisciplineName(),
            i.getTimeRangeLabel(),
            i.getHoursWorked(),
            i.getValidAttendances(),
            i.getUniqueCustomers(),
            i.isOverlapWarning(),
            i.getSuggestedAmount(),
            i.getFinalAmount(),
            i.getNotes(),
            i.getCreatedAt()
        );
    }

    private StaffCompensationPolicyDto toLegacyPolicyDto(
        StaffCompensationPolicy p,
        Map<UUID, String> staffNames,
        Map<UUID, String> disciplineNames
    ) {
        return new StaffCompensationPolicyDto(
            p.getId(),
            p.getTenantId(),
            p.getBranchId(),
            p.getStaffMemberId(),
            staffNames.getOrDefault(p.getStaffMemberId(), "Colaborador"),
            p.getDisciplineId(),
            p.getDisciplineId() != null ? disciplineNames.getOrDefault(p.getDisciplineId(), "Disciplina") : "General (todas las áreas)",
            p.getCompensationMode(),
            p.getCompensationMode().displayName(),
            p.getPeriodUnit(),
            p.getPeriodUnit() != null ? p.getPeriodUnit().displayName() : null,
            p.getRateAmount(),
            p.getEffectiveFrom(),
            p.isActive(),
            p.getNotes(),
            p.getCreatedAt(),
            p.getUpdatedAt()
        );
    }

    private Map<UUID, String> resolveStaffNames(UUID tenantId) {
        Map<UUID, String> map = new HashMap<>();
        for (StaffMemberDto s : staffPublicApi.listStaff(null, null, null, null)) {
            map.put(s.id(), s.fullName());
        }
        return map;
    }

    private Map<UUID, String> resolveDisciplineNames(UUID tenantId) {
        Map<UUID, String> map = new HashMap<>();
        for (DisciplineDto d : schedulingPublicApi.listDisciplines(tenantId, null, null)) {
            map.put(d.id(), d.name());
        }
        return map;
    }

    private Map<UUID, String> resolveBranchNames(UUID tenantId) {
        Map<UUID, String> map = new HashMap<>();
        for (BranchDto b : branchPublicApi.getBranchesByTenant(tenantId)) {
            map.put(b.id(), b.name());
        }
        return map;
    }

    private UUID resolveEffectiveBranchId(UUID tenantId, UUID requested, UUID fallbackStaffBranch) {
        if (requested != null) return requested;
        if (fallbackStaffBranch != null) return fallbackStaffBranch;
        UUID ctxBranch = TenantContextHolder.getBranchId();
        if (ctxBranch != null) return ctxBranch;
        List<BranchDto> branches = branchPublicApi.getBranchesByTenant(tenantId);
        return branches.isEmpty() ? null : branches.getFirst().id();
    }

    private ZoneId resolveBranchZone(UUID branchId) {
        if (branchId == null) return ZoneId.of(DEFAULT_TIMEZONE);
        try {
            String tz = branchPublicApi.getBranchTimezone(branchId);
            return ZoneId.of(tz != null && !tz.isBlank() ? tz.trim() : DEFAULT_TIMEZONE);
        } catch (Exception _) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    private static String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class GlobalPlanAcc {
        private final UUID planId;
        private final String planName;
        private final String planModeLabel;
        private final BigDecimal percentageApplied;
        private int validAttendances;
        private int uniqueCustomers;
        private boolean courtesy;
        private boolean catalogFallbackUsed;
        private BigDecimal minVrs;
        private BigDecimal maxVrs;
        private BigDecimal totalSession = BigDecimal.ZERO;
        private BigDecimal totalComp = BigDecimal.ZERO;

        private GlobalPlanAcc(PlanSessionBreakdownDto first) {
            this.planId = first.planId();
            this.planName = first.planName();
            this.planModeLabel = first.planModeLabel();
            this.percentageApplied = first.percentageApplied();
            this.courtesy = first.courtesy();
        }

        private void merge(PlanSessionBreakdownDto pb) {
            this.validAttendances += pb.validAttendances();
            this.uniqueCustomers += pb.uniqueCustomers();
            this.courtesy = this.courtesy && pb.courtesy();
            this.catalogFallbackUsed = this.catalogFallbackUsed || pb.catalogFallbackUsed();
            if (minVrs == null || pb.sessionReferenceValueMin().compareTo(minVrs) < 0) {
                minVrs = pb.sessionReferenceValueMin();
            }
            if (maxVrs == null || pb.sessionReferenceValueMax().compareTo(maxVrs) > 0) {
                maxVrs = pb.sessionReferenceValueMax();
            }
            this.totalSession = this.totalSession.add(pb.totalSessionValue());
            this.totalComp = this.totalComp.add(pb.calculatedCompensation());
        }

        private PlanSessionBreakdownDto toDto() {
            return new PlanSessionBreakdownDto(
                planId,
                planName,
                planModeLabel,
                validAttendances,
                uniqueCustomers,
                courtesy,
                catalogFallbackUsed,
                (minVrs != null ? minVrs : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                (maxVrs != null ? maxVrs : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP),
                totalSession.setScale(2, RoundingMode.HALF_UP),
                percentageApplied.setScale(2, RoundingMode.HALF_UP),
                totalComp.setScale(2, RoundingMode.HALF_UP)
            );
        }
    }

    private static final class SummaryAcc {
        final UUID staffMemberId;
        final String staffMemberName;
        long batchesCount;
        int shiftsCovered;
        BigDecimal hoursWorked = BigDecimal.ZERO;
        int validAttendances;
        BigDecimal pendingAmount = BigDecimal.ZERO;
        BigDecimal approvedAmount = BigDecimal.ZERO;
        BigDecimal paidAmount = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;

        SummaryAcc(UUID staffMemberId, String staffMemberName) {
            this.staffMemberId = staffMemberId;
            this.staffMemberName = staffMemberName;
        }
    }
}

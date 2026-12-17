package com.restaurant.app.modules.compensation.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.compensation.api.CompensationMode;
import com.restaurant.app.modules.compensation.api.CompensationPeriodUnit;
import com.restaurant.app.modules.compensation.api.CompensationPublicApi;
import com.restaurant.app.modules.compensation.api.CompensationReportSnapshotDto;
import com.restaurant.app.modules.compensation.api.CompensationReportSummaryDto;
import com.restaurant.app.modules.compensation.api.CreateSettlementBatchRequest;
import com.restaurant.app.modules.compensation.api.SettlementItemType;
import com.restaurant.app.modules.compensation.api.SettlementStatus;
import com.restaurant.app.modules.compensation.api.ShiftEvaluationLineDto;
import com.restaurant.app.modules.compensation.api.StaffCompensationPolicyDto;
import com.restaurant.app.modules.compensation.api.StaffEvaluationSnapshotDto;
import com.restaurant.app.modules.compensation.api.StaffSettlementBatchDto;
import com.restaurant.app.modules.compensation.api.StaffSettlementItemDto;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class CompensationServiceImpl implements CompensationPublicApi {

    private static final String DEFAULT_TIMEZONE = "America/La_Paz";

    private final StaffCompensationPolicyRepository policyRepository;
    private final StaffSettlementBatchRepository batchRepository;
    private final StaffSettlementItemRepository itemRepository;
    private final StaffPublicApi staffPublicApi;
    private final SchedulingPublicApi schedulingPublicApi;
    private final SubscriptionPublicApi subscriptionPublicApi;
    private final BranchPublicApi branchPublicApi;
    private final ConfigurationPublicApi configurationPublicApi;

    CompensationServiceImpl(
        StaffCompensationPolicyRepository policyRepository,
        StaffSettlementBatchRepository batchRepository,
        StaffSettlementItemRepository itemRepository,
        StaffPublicApi staffPublicApi,
        SchedulingPublicApi schedulingPublicApi,
        SubscriptionPublicApi subscriptionPublicApi,
        BranchPublicApi branchPublicApi,
        ConfigurationPublicApi configurationPublicApi
    ) {
        this.policyRepository = policyRepository;
        this.batchRepository = batchRepository;
        this.itemRepository = itemRepository;
        this.staffPublicApi = staffPublicApi;
        this.schedulingPublicApi = schedulingPublicApi;
        this.subscriptionPublicApi = subscriptionPublicApi;
        this.branchPublicApi = branchPublicApi;
        this.configurationPublicApi = configurationPublicApi;
    }

    // ==================== Políticas ====================

    @Transactional(readOnly = true)
    public List<StaffCompensationPolicyDto> listPolicies(UUID staffMemberId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<StaffCompensationPolicy> policies = policyRepository.findActivePolicies(tenantId, staffMemberId);
        Map<UUID, String> staffNames = resolveStaffNames(tenantId);
        Map<UUID, String> disciplineNames = resolveDisciplineNames(tenantId);
        return policies.stream()
            .map(p -> toPolicyDto(p, staffNames, disciplineNames))
            .toList();
    }

    @Transactional
    public StaffCompensationPolicyDto upsertPolicy(UpsertCompensationPolicyRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMemberDto staff = staffPublicApi.getStaffMember(tenantId, req.staffMemberId());
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }
        if (req.compensationMode() == CompensationMode.FIXED_PERIOD && req.periodUnit() == null) {
            throw new ValidationException("Para modalidad fija por período debes indicar Diario, Semanal, Quincenal o Mensual.");
        }
        LocalDate effectiveFrom = req.effectiveFrom() != null
            ? req.effectiveFrom()
            : LocalDate.now(resolveBranchZone(req.branchId() != null ? req.branchId() : staff.branchId()));

        StaffCompensationPolicy policy = policyRepository
            .findActiveForStaffAndDiscipline(tenantId, req.staffMemberId(), req.disciplineId())
            .orElseGet(() -> new StaffCompensationPolicy(
                UUID.randomUUID(),
                tenantId,
                req.branchId(),
                req.staffMemberId(),
                req.disciplineId(),
                req.compensationMode(),
                req.periodUnit(),
                req.rateAmount().setScale(2, RoundingMode.HALF_UP),
                effectiveFrom,
                trimOrNull(req.notes())
            ));

        policy.setBranchId(req.branchId());
        policy.setCompensationMode(req.compensationMode());
        policy.setPeriodUnit(req.compensationMode() == CompensationMode.FIXED_PERIOD ? req.periodUnit() : null);
        policy.setRateAmount(req.rateAmount().setScale(2, RoundingMode.HALF_UP));
        policy.setEffectiveFrom(effectiveFrom);
        policy.setNotes(trimOrNull(req.notes()));

        StaffCompensationPolicy saved = policyRepository.save(policy);
        return toPolicyDto(saved, resolveStaffNames(tenantId), resolveDisciplineNames(tenantId));
    }

    // ==================== Evaluación Turnos × Asistencias ====================

    @Transactional(readOnly = true)
    public StaffEvaluationSnapshotDto evaluateStaff(
        UUID branchId,
        UUID staffMemberId,
        LocalDate fromDate,
        LocalDate toDate,
        UUID disciplineId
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

        // Proyectar todos los turnos de la sucursal en el rango para detectar solapamientos correctamente
        List<CalendarShiftDto> branchShifts = schedulingPublicApi.listEffectiveShifts(
            tenantId, effectiveBranchId, fromDate, toDate, null, null, null
        );
        Instant fromUtc = fromDate.atStartOfDay(branchZone).toInstant();
        Instant toExclusiveUtc = toDate.plusDays(1).atStartOfDay(branchZone).toInstant();
        List<GrantedAttendanceRecordDto> rawAttendances = subscriptionPublicApi.listGrantedAttendances(
            tenantId, effectiveBranchId, fromUtc, toExclusiveUtc
        );

        ShiftAttendanceEvaluator.EvaluationResult eval = ShiftAttendanceEvaluator.evaluate(
            branchZone,
            branchShifts,
            rawAttendances,
            dedupMinutes,
            staffMemberId,
            disciplineId
        );

        List<StaffCompensationPolicy> policies = policyRepository.findActivePolicies(tenantId, staffMemberId);
        StaffCompensationPolicy generalPolicy = policies.stream()
            .filter(p -> p.getDisciplineId() == null)
            .findFirst()
            .orElse(null);

        Map<UUID, StaffCompensationPolicy> policyByDiscipline = new HashMap<>();
        for (StaffCompensationPolicy p : policies) {
            if (p.getDisciplineId() != null) {
                policyByDiscipline.put(p.getDisciplineId(), p);
            }
        }

        BigDecimal totalHours = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<ShiftEvaluationLineDto> pricedLines = new ArrayList<>(eval.lines().size());
        BigDecimal sumLineAmounts = BigDecimal.ZERO;
        boolean usesFixedPeriodGeneral = generalPolicy != null && generalPolicy.getCompensationMode() == CompensationMode.FIXED_PERIOD;

        for (ShiftEvaluationLineDto line : eval.lines()) {
            totalHours = totalHours.add(line.hoursWorked());
            StaffCompensationPolicy linePolicy = policyByDiscipline.getOrDefault(line.disciplineId(), generalPolicy);
            BigDecimal lineSuggested = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            if (linePolicy != null && linePolicy.getCompensationMode() != CompensationMode.FIXED_PERIOD) {
                lineSuggested = CompensationCalculator.calculate(
                    linePolicy.getCompensationMode(),
                    linePolicy.getRateAmount(),
                    1,
                    line.hoursWorked(),
                    line.validAttendances()
                );
            }
            sumLineAmounts = sumLineAmounts.add(lineSuggested);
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
                lineSuggested
            ));
        }

        CompensationMode appliedMode = generalPolicy != null
            ? generalPolicy.getCompensationMode()
            : (!policies.isEmpty() ? policies.getFirst().getCompensationMode() : CompensationMode.MANUAL_ONLY);

        BigDecimal suggestedAmount = usesFixedPeriodGeneral
            ? CompensationCalculator.calculate(
                CompensationMode.FIXED_PERIOD,
                generalPolicy.getRateAmount(),
                pricedLines.size(),
                totalHours,
                eval.validAttendancesCount()
            ).add(sumLineAmounts).setScale(2, RoundingMode.HALF_UP)
            : sumLineAmounts.setScale(2, RoundingMode.HALF_UP);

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
            appliedMode,
            appliedMode.displayName(),
            suggestedAmount,
            pricedLines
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
        BigDecimal manualAdjustment = req.manualAdjustment() != null
            ? req.manualAdjustment().setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal finalAmount = eval.suggestedAmount().add(manualAdjustment).setScale(2, RoundingMode.HALF_UP);
        if (finalAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El monto final del corte no puede ser negativo.");
        }

        UUID batchId = UUID.randomUUID();
        StaffSettlementBatch savedBatch = batchRepository.save(new StaffSettlementBatch(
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
        ));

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
        if (manualAdjustment.compareTo(BigDecimal.ZERO) != 0) {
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
        if (existing.getStatus() != SettlementStatus.DRAFT) {
            throw new BusinessRuleException("Solo se pueden editar cortes en estado Borrador.");
        }
        BigDecimal nextAdjustment = req.manualAdjustment() != null
            ? req.manualAdjustment().setScale(2, RoundingMode.HALF_UP)
            : existing.getManualAdjustment();
        BigDecimal nextFinal = existing.getCalculatedAmount().add(nextAdjustment).setScale(2, RoundingMode.HALF_UP);
        if (nextFinal.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El monto final del corte no puede ser negativo.");
        }
        existing.setManualAdjustment(nextAdjustment);
        existing.setFinalAmount(nextFinal);
        if (req.notes() != null) {
            existing.setNotes(trimOrNull(req.notes()));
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
            throw new BusinessRuleException("Solo un corte en Borrador puede ser aprobado.");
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
            throw new BusinessRuleException("Solo un corte en Borrador o Aprobado puede marcarse como pagado.");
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
        for (StaffCompensationPolicy p : policyRepository.findActivePolicies(tenantId, null)) {
            if (p.getDisciplineId() == null) {
                primaryModeByStaff.put(p.getStaffMemberId(), p.getCompensationMode());
            } else {
                primaryModeByStaff.putIfAbsent(p.getStaffMemberId(), p.getCompensationMode());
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
                itemsByBatch.getOrDefault(b.getId(), List.of())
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

    private StaffCompensationPolicyDto toPolicyDto(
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
        if (requested != null) {
            return requested;
        }
        if (fallbackStaffBranch != null) {
            return fallbackStaffBranch;
        }
        UUID ctxBranch = TenantContextHolder.getBranchId();
        if (ctxBranch != null) {
            return ctxBranch;
        }
        List<BranchDto> branches = branchPublicApi.getBranchesByTenant(tenantId);
        return branches.isEmpty() ? null : branches.getFirst().id();
    }

    private ZoneId resolveBranchZone(UUID branchId) {
        if (branchId == null) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
        try {
            String tz = branchPublicApi.getBranchTimezone(branchId);
            return ZoneId.of(tz != null && !tz.isBlank() ? tz.trim() : DEFAULT_TIMEZONE);
        } catch (Exception _) {
            return ZoneId.of(DEFAULT_TIMEZONE);
        }
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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

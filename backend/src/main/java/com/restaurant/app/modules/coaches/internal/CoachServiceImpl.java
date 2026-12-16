package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.coaches.api.CoachCommissionEntryDto;
import com.restaurant.app.modules.coaches.api.CoachCommissionReportSnapshotDto;
import com.restaurant.app.modules.coaches.api.CoachDto;
import com.restaurant.app.modules.coaches.api.CoachPublicApi;
import com.restaurant.app.modules.coaches.api.CoachSettlementSummaryDto;
import com.restaurant.app.modules.coaches.api.CoachStatus;
import com.restaurant.app.modules.coaches.api.CommissionSettlementStatus;
import com.restaurant.app.modules.coaches.api.CommissionSourceType;
import com.restaurant.app.modules.coaches.api.CommissionType;
import com.restaurant.app.modules.coaches.api.CreateCoachRequest;
import com.restaurant.app.modules.coaches.api.RecordCoachCommissionRequest;
import com.restaurant.app.modules.coaches.api.SettleCommissionsRequest;
import com.restaurant.app.modules.coaches.api.UpdateCoachRequest;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class CoachServiceImpl implements CoachPublicApi {

    private final CoachRepository coachRepository;
    private final CoachCommissionEntryRepository entryRepository;
    private final BranchPublicApi branchPublicApi;

    CoachServiceImpl(
        CoachRepository coachRepository,
        CoachCommissionEntryRepository entryRepository,
        BranchPublicApi branchPublicApi
    ) {
        this.coachRepository = coachRepository;
        this.entryRepository = entryRepository;
        this.branchPublicApi = branchPublicApi;
    }

    @Transactional(readOnly = true)
    public List<CoachDto> listCoaches(UUID branchId, CoachStatus status) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return coachRepository.searchCoaches(tenantId, branchId, status).stream()
            .map(this::toCoachDto)
            .toList();
    }

    @Transactional
    public CoachDto createCoach(CreateCoachRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        validatePolicyValue(req.commissionType(), req.commissionValue());
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }

        Coach coach = new Coach(
            UUID.randomUUID(),
            tenantId,
            req.branchId(),
            req.userId(),
            req.fullName().trim(),
            trimOrNull(req.documentNumber()),
            trimOrNull(req.phone()),
            trimOrNull(req.email()),
            trimOrNull(req.specialty()),
            req.scheduleMode(),
            req.commissionType(),
            req.commissionValue().setScale(2, RoundingMode.HALF_UP),
            req.baseSalary() != null ? req.baseSalary().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
            trimOrNull(req.notes())
        );
        return toCoachDto(coachRepository.save(coach));
    }

    @Transactional
    public CoachDto updateCoach(UUID coachId, UpdateCoachRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        validatePolicyValue(req.commissionType(), req.commissionValue());
        Coach coach = coachRepository.findByIdAndTenantIdAndDeletedAtIsNull(coachId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Coach", coachId));

        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }

        coach.setBranchId(req.branchId());
        coach.setUserId(req.userId());
        coach.setFullName(req.fullName().trim());
        coach.setDocumentNumber(trimOrNull(req.documentNumber()));
        coach.setPhone(trimOrNull(req.phone()));
        coach.setEmail(trimOrNull(req.email()));
        coach.setSpecialty(trimOrNull(req.specialty()));
        coach.setScheduleMode(req.scheduleMode());
        coach.setCommissionType(req.commissionType());
        coach.setCommissionValue(req.commissionValue().setScale(2, RoundingMode.HALF_UP));
        coach.setBaseSalary(
            req.baseSalary() != null
                ? req.baseSalary().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        );
        coach.setNotes(trimOrNull(req.notes()));

        return toCoachDto(coachRepository.save(coach));
    }

    @Transactional
    public CoachDto updateCoachStatus(UUID coachId, CoachStatus status) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Coach coach = coachRepository.findByIdAndTenantIdAndDeletedAtIsNull(coachId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Coach", coachId));
        coach.setStatus(status);
        return toCoachDto(coachRepository.save(coach));
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateImpact(UUID coachId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Coach coach = coachRepository.findByIdAndTenantIdAndDeletedAtIsNull(coachId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Coach", coachId));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.COACH,
            coach.getId(),
            coach.getFullName(),
            action
        );
        long pendingCommissions = entryRepository.countByTenantIdAndCoachIdAndSettlementStatus(
            tenantId, coachId, CommissionSettlementStatus.PENDING
        );
        if (action == LifecycleAction.DISABLE && pendingCommissions > 0) {
            acc.addWarning("El coach tiene " + pendingCommissions + " comisión(es) pendientes de liquidar; podrá regularizarlas mientras permanece inactivo.");
        } else if (action == LifecycleAction.DELETE) {
            if (pendingCommissions > 0) {
                acc.addBlocker(
                    "PENDING_COMMISSIONS",
                    "No se puede archivar el coach porque tiene " + pendingCommissions
                        + " comisión(es) en estado PENDING. Liquídalas o anúlalas antes de archivar."
                );
            }
            acc.addWarning("Las comisiones históricas liquidadas (PAID) o anuladas (VOIDED) se conservarán intactas para auditoría.");
        }
        return acc.build();
    }

    @Transactional
    public void deleteCoach(UUID coachId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Coach coach = coachRepository.findByIdAndTenantIdAndDeletedAtIsNull(coachId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Coach", coachId));
        long pendingCommissions = entryRepository.countByTenantIdAndCoachIdAndSettlementStatus(
            tenantId, coachId, CommissionSettlementStatus.PENDING
        );
        if (pendingCommissions > 0) {
            throw new BusinessRuleException(
                "No se puede archivar el coach porque tiene " + pendingCommissions + " comisión(es) pendientes de liquidar."
            );
        }
        coach.markDeleted(TenantContextHolder.getUserId());
        coachRepository.save(coach);
    }

    @Transactional(readOnly = true)
    List<Coach> listArchived(UUID tenantId) {
        return coachRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional
    void restoreCoach(UUID tenantId, UUID coachId) {
        Coach coach = coachRepository.findByIdAndTenantId(coachId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Coach", coachId));
        if (!coach.isDeleted()) {
            return;
        }
        coach.restoreInactive();
        coachRepository.save(coach);
    }

    @Transactional(readOnly = true)
    public List<CoachCommissionEntryDto> listCommissions(
        UUID branchId,
        UUID coachId,
        CommissionSettlementStatus status,
        LocalDate from,
        LocalDate to
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Map<UUID, String> coachNames = buildCoachNameMap(tenantId);
        return entryRepository.searchEntries(tenantId, branchId, coachId, status, from, to).stream()
            .map(entry -> toEntryDto(entry, coachNames.getOrDefault(entry.getCoachId(), "Coach")))
            .toList();
    }

    @Transactional
    public CoachCommissionEntryDto recordCommission(RecordCoachCommissionRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Coach coach = coachRepository.findByIdAndTenantIdAndDeletedAtIsNull(req.coachId(), tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Coach", req.coachId()));

        if (coach.getStatus() != CoachStatus.ACTIVE) {
            throw new BusinessRuleException("No se pueden registrar comisiones para un coach inactivo.");
        }

        UUID effectiveBranchId = resolveEffectiveBranchId(tenantId, req.branchId(), coach.getBranchId());
        LocalDate entryDate = req.entryDate() != null
            ? req.entryDate()
            : resolveBranchToday(effectiveBranchId);

        BigDecimal commissionAmount = CommissionCalculator.calculate(
            coach.getCommissionType(),
            coach.getCommissionValue(),
            req.grossAmount(),
            req.overrideCommissionAmount()
        );

        CoachCommissionEntry saved = entryRepository.save(new CoachCommissionEntry(
            UUID.randomUUID(),
            tenantId,
            effectiveBranchId,
            coach.getId(),
            entryDate,
            req.sourceType() != null ? req.sourceType() : CommissionSourceType.SESSION,
            trimOrNull(req.sourceReference()),
            trimOrNull(req.customerName()),
            req.serviceName().trim(),
            req.grossAmount().setScale(2, RoundingMode.HALF_UP),
            coach.getCommissionValue().setScale(2, RoundingMode.HALF_UP),
            commissionAmount,
            trimOrNull(req.notes())
        ));
        return toEntryDto(saved, coach.getFullName());
    }

    @Transactional
    public List<CoachCommissionEntryDto> settleCommissions(SettleCommissionsRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID actorId = TenantContextHolder.getUserId();
        List<CoachCommissionEntry> entries = entryRepository.findByTenantIdAndIdIn(tenantId, req.entryIds());
        if (entries.isEmpty()) {
            throw new EntityNotFoundException("Registros de comisión", req.entryIds().getFirst());
        }

        Instant now = Instant.now();
        String settlementNotes = trimOrNull(req.notes());
        for (CoachCommissionEntry entry : entries) {
            if (entry.getSettlementStatus() == CommissionSettlementStatus.VOIDED) {
                throw new BusinessRuleException("No es posible liquidar una comisión anulada.");
            }
            if (entry.getSettlementStatus() == CommissionSettlementStatus.PENDING) {
                entry.setSettlementStatus(CommissionSettlementStatus.PAID);
                entry.setSettledAt(now);
                entry.setSettledBy(actorId);
                if (settlementNotes != null) {
                    String prev = entry.getNotes();
                    entry.setNotes(prev != null && !prev.isBlank() ? prev + " | " + settlementNotes : settlementNotes);
                }
            }
        }

        List<CoachCommissionEntry> saved = entryRepository.saveAll(entries);
        Map<UUID, String> coachNames = buildCoachNameMap(tenantId);
        return saved.stream()
            .map(entry -> toEntryDto(entry, coachNames.getOrDefault(entry.getCoachId(), "Coach")))
            .toList();
    }

    @Transactional
    public CoachCommissionEntryDto voidCommission(UUID entryId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        CoachCommissionEntry entry = entryRepository.findByIdAndTenantId(entryId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Comisión de coach", entryId));

        if (entry.getSettlementStatus() == CommissionSettlementStatus.PAID) {
            throw new BusinessRuleException("No se puede anular una comisión que ya fue liquidada.");
        }
        entry.setSettlementStatus(CommissionSettlementStatus.VOIDED);
        CoachCommissionEntry saved = entryRepository.save(entry);
        Map<UUID, String> coachNames = buildCoachNameMap(tenantId);
        return toEntryDto(saved, coachNames.getOrDefault(saved.getCoachId(), "Coach"));
    }

    @Override
    @Transactional(readOnly = true)
    public CoachCommissionReportSnapshotDto getCommissionReport(
        UUID tenantId,
        UUID branchId,
        LocalDate from,
        LocalDate to,
        UUID coachId
    ) {
        List<Coach> coaches = coachRepository.searchCoaches(tenantId, null, null);
        Map<UUID, Coach> coachById = new LinkedHashMap<>();
        for (Coach c : coaches) {
            coachById.put(c.getId(), c);
        }

        List<CoachCommissionEntry> rawEntries = entryRepository.searchEntries(tenantId, branchId, coachId, null, from, to);
        List<CoachCommissionEntryDto> entryDtos = new ArrayList<>(rawEntries.size());

        Map<UUID, CoachTotals> totalsByCoach = new LinkedHashMap<>();
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalCommission = BigDecimal.ZERO;
        BigDecimal pendingTotal = BigDecimal.ZERO;
        BigDecimal paidTotal = BigDecimal.ZERO;
        long activeEntriesCount = 0L;

        for (CoachCommissionEntry entry : rawEntries) {
            Coach owner = coachById.get(entry.getCoachId());
            String coachName = owner != null ? owner.getFullName() : "Coach";
            entryDtos.add(toEntryDto(entry, coachName));

            if (entry.getSettlementStatus() == CommissionSettlementStatus.VOIDED) {
                continue;
            }
            activeEntriesCount++;
            totalGross = totalGross.add(entry.getGrossAmount());
            totalCommission = totalCommission.add(entry.getCommissionAmount());
            if (entry.getSettlementStatus() == CommissionSettlementStatus.PENDING) {
                pendingTotal = pendingTotal.add(entry.getCommissionAmount());
            } else if (entry.getSettlementStatus() == CommissionSettlementStatus.PAID) {
                paidTotal = paidTotal.add(entry.getCommissionAmount());
            }

            CoachTotals acc = totalsByCoach.computeIfAbsent(entry.getCoachId(), k -> new CoachTotals());
            acc.entriesCount++;
            acc.grossAmount = acc.grossAmount.add(entry.getGrossAmount());
            acc.totalCommission = acc.totalCommission.add(entry.getCommissionAmount());
            if (entry.getSettlementStatus() == CommissionSettlementStatus.PENDING) {
                acc.pendingCommission = acc.pendingCommission.add(entry.getCommissionAmount());
            } else if (entry.getSettlementStatus() == CommissionSettlementStatus.PAID) {
                acc.paidCommission = acc.paidCommission.add(entry.getCommissionAmount());
            }
        }

        List<CoachSettlementSummaryDto> summaries = new ArrayList<>();
        for (Map.Entry<UUID, CoachTotals> item : totalsByCoach.entrySet()) {
            Coach owner = coachById.get(item.getKey());
            CoachTotals t = item.getValue();
            summaries.add(new CoachSettlementSummaryDto(
                item.getKey(),
                owner != null ? owner.getFullName() : "Coach",
                owner != null ? owner.getSpecialty() : null,
                owner != null ? owner.getScheduleMode() : null,
                owner != null ? owner.getCommissionType() : null,
                owner != null ? owner.getCommissionValue() : BigDecimal.ZERO,
                t.entriesCount,
                t.grossAmount.setScale(2, RoundingMode.HALF_UP),
                t.totalCommission.setScale(2, RoundingMode.HALF_UP),
                t.pendingCommission.setScale(2, RoundingMode.HALF_UP),
                t.paidCommission.setScale(2, RoundingMode.HALF_UP)
            ));
        }

        return new CoachCommissionReportSnapshotDto(
            activeEntriesCount,
            totalGross.setScale(2, RoundingMode.HALF_UP),
            totalCommission.setScale(2, RoundingMode.HALF_UP),
            pendingTotal.setScale(2, RoundingMode.HALF_UP),
            paidTotal.setScale(2, RoundingMode.HALF_UP),
            summaries,
            entryDtos
        );
    }

    private void validatePolicyValue(CommissionType type, BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El valor de comisión debe ser mayor o igual a cero.");
        }
        if (type == CommissionType.PERCENTAGE && value.compareTo(new BigDecimal("100")) > 0) {
            throw new ValidationException("El porcentaje de comisión no puede exceder el 100%.");
        }
    }

    private UUID resolveEffectiveBranchId(UUID tenantId, UUID requestedBranchId, UUID coachBranchId) {
        UUID branchId = requestedBranchId != null
            ? requestedBranchId
            : (TenantContextHolder.getBranchId() != null ? TenantContextHolder.getBranchId() : coachBranchId);
        if (branchId == null) {
            var branches = branchPublicApi.getBranchesByTenant(tenantId);
            if (branches.isEmpty()) {
                throw new ValidationException("No existe una sucursal válida para imputar la comisión.");
            }
            return branches.getFirst().id();
        }
        branchPublicApi.getBranchById(tenantId, branchId);
        return branchId;
    }

    private LocalDate resolveBranchToday(UUID branchId) {
        String tz = branchPublicApi.getBranchTimezone(branchId);
        ZoneId zoneId;
        try {
            zoneId = ZoneId.of(tz != null && !tz.isBlank() ? tz : "America/La_Paz");
        } catch (Exception _) {
            zoneId = ZoneId.of("America/La_Paz");
        }
        return LocalDate.now(zoneId);
    }

    private Map<UUID, String> buildCoachNameMap(UUID tenantId) {
        Map<UUID, String> names = new LinkedHashMap<>();
        for (Coach c : coachRepository.searchCoaches(tenantId, null, null)) {
            names.put(c.getId(), c.getFullName());
        }
        return names;
    }

    private CoachDto toCoachDto(Coach c) {
        return new CoachDto(
            c.getId(),
            c.getTenantId(),
            c.getBranchId(),
            c.getUserId(),
            c.getFullName(),
            c.getDocumentNumber(),
            c.getPhone(),
            c.getEmail(),
            c.getSpecialty(),
            c.getScheduleMode(),
            c.getCommissionType(),
            c.getCommissionValue(),
            c.getBaseSalary(),
            c.getStatus(),
            c.getNotes(),
            c.getCreatedAt(),
            c.getUpdatedAt()
        );
    }

    private CoachCommissionEntryDto toEntryDto(CoachCommissionEntry e, String coachName) {
        return new CoachCommissionEntryDto(
            e.getId(),
            e.getTenantId(),
            e.getBranchId(),
            e.getCoachId(),
            coachName,
            e.getEntryDate(),
            e.getSourceType(),
            e.getSourceReference(),
            e.getCustomerName(),
            e.getServiceName(),
            e.getGrossAmount(),
            e.getCommissionRateOrFixed(),
            e.getCommissionAmount(),
            e.getSettlementStatus(),
            e.getSettledAt(),
            e.getSettledBy(),
            e.getNotes(),
            e.getCreatedAt()
        );
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class CoachTotals {
        long entriesCount = 0L;
        BigDecimal grossAmount = BigDecimal.ZERO;
        BigDecimal totalCommission = BigDecimal.ZERO;
        BigDecimal pendingCommission = BigDecimal.ZERO;
        BigDecimal paidCommission = BigDecimal.ZERO;
    }
}

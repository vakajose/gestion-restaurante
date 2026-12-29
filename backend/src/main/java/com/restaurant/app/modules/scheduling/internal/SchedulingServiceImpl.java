package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.CreateDisciplineRequest;
import com.restaurant.app.modules.scheduling.api.CreateScheduleSpaceRequest;
import com.restaurant.app.modules.scheduling.api.CreateShiftTemplateRequest;
import com.restaurant.app.modules.scheduling.api.DisciplineDto;
import com.restaurant.app.modules.scheduling.api.ScheduleSpaceDto;
import com.restaurant.app.modules.scheduling.api.SchedulingPublicApi;
import com.restaurant.app.modules.scheduling.api.SchedulingStatus;
import com.restaurant.app.modules.scheduling.api.ShiftCoverageStatus;
import com.restaurant.app.modules.scheduling.api.ShiftTemplateDto;
import com.restaurant.app.modules.scheduling.api.UpdateDisciplineRequest;
import com.restaurant.app.modules.scheduling.api.UpdateScheduleSpaceRequest;
import com.restaurant.app.modules.scheduling.api.UpdateShiftTemplateRequest;
import com.restaurant.app.modules.scheduling.api.UpsertShiftOccurrenceRequest;
import com.restaurant.app.modules.staff.api.StaffMemberDto;
import com.restaurant.app.modules.staff.api.StaffPublicApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
class SchedulingServiceImpl implements SchedulingPublicApi {

    private final DisciplineRepository disciplineRepository;
    private final ScheduleSpaceRepository spaceRepository;
    private final ShiftTemplateRepository templateRepository;
    private final ShiftOccurrenceRepository occurrenceRepository;
    private final StaffPublicApi staffPublicApi;
    private final BranchPublicApi branchPublicApi;

    SchedulingServiceImpl(
        DisciplineRepository disciplineRepository,
        ScheduleSpaceRepository spaceRepository,
        ShiftTemplateRepository templateRepository,
        ShiftOccurrenceRepository occurrenceRepository,
        StaffPublicApi staffPublicApi,
        BranchPublicApi branchPublicApi
    ) {
        this.disciplineRepository = disciplineRepository;
        this.spaceRepository = spaceRepository;
        this.templateRepository = templateRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.staffPublicApi = staffPublicApi;
        this.branchPublicApi = branchPublicApi;
    }

    // ==================== Disciplinas ====================

    @Override
    @Transactional(readOnly = true)
    public List<DisciplineDto> listDisciplines(UUID tenantId, UUID branchId, SchedulingStatus status) {
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        return disciplineRepository.searchDisciplines(tenantId, branchId, status).stream()
            .map(d -> toDisciplineDto(d, branchNames))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<DisciplineDto> listDisciplines(UUID branchId, SchedulingStatus status) {
        return listDisciplines(TenantContextHolder.getRequiredTenantId(), branchId, status);
    }

    @Transactional
    public DisciplineDto createDiscipline(CreateDisciplineRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }
        if (req.isDefaultOpen()) {
            clearPreviousDefaultOpen(tenantId, req.branchId(), null);
        }
        Discipline entity = new Discipline(
            UUID.randomUUID(),
            tenantId,
            req.branchId(),
            req.name().trim(),
            trimOrNull(req.code()),
            req.colorHex(),
            req.icon(),
            req.disciplineMode(),
            req.isDefaultOpen(),
            trimOrNull(req.notes())
        );
        return toDisciplineDto(disciplineRepository.save(entity), resolveBranchNames(tenantId));
    }

    @Transactional
    public DisciplineDto updateDiscipline(UUID disciplineId, UpdateDisciplineRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Discipline existing = disciplineRepository.findByIdAndTenantIdAndDeletedAtIsNull(disciplineId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Disciplina", disciplineId));
        if (req.branchId() != null) {
            branchPublicApi.getBranchById(tenantId, req.branchId());
        }
        if (req.isDefaultOpen()) {
            clearPreviousDefaultOpen(tenantId, req.branchId(), disciplineId);
        }
        existing.setBranchId(req.branchId());
        existing.setName(req.name().trim());
        existing.setCode(trimOrNull(req.code()));
        existing.setColorHex(req.colorHex() != null && !req.colorHex().isBlank() ? req.colorHex().trim() : "#0EA5E9");
        existing.setIcon(req.icon() != null && !req.icon().isBlank() ? req.icon().trim() : "fitness");
        existing.setDisciplineMode(req.disciplineMode());
        existing.setDefaultOpen(req.isDefaultOpen());
        existing.setNotes(trimOrNull(req.notes()));
        return toDisciplineDto(disciplineRepository.save(existing), resolveBranchNames(tenantId));
    }

    @Transactional
    public DisciplineDto updateDisciplineStatus(UUID disciplineId, SchedulingStatus status) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Discipline existing = disciplineRepository.findByIdAndTenantIdAndDeletedAtIsNull(disciplineId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Disciplina", disciplineId));
        existing.setStatus(status);
        if (status == SchedulingStatus.INACTIVE) {
            existing.setDefaultOpen(false);
        }
        return toDisciplineDto(disciplineRepository.save(existing), resolveBranchNames(tenantId));
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateDisciplineImpact(UUID disciplineId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Discipline existing = disciplineRepository.findByIdAndTenantIdAndDeletedAtIsNull(disciplineId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Disciplina", disciplineId));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.DISCIPLINE, existing.getId(), existing.getName(), action
        );
        List<ShiftTemplate> dependents = templateRepository.findByTenantIdAndDisciplineIdAndDeletedAtIsNull(tenantId, disciplineId);
        if (!dependents.isEmpty()) {
            if (action == LifecycleAction.DISABLE) {
                acc.addWarning("Existen " + dependents.size() + " plantilla(s) asociadas a esta disciplina.");
            } else {
                acc.addBlocker(
                    "DISCIPLINE_TEMPLATES",
                    "No se puede archivar la disciplina porque está usada por " + dependents.size() + " plantilla(s) de turno."
                );
                for (ShiftTemplate tpl : dependents) {
                    acc.addStrictDependent(
                        "SHIFT_TEMPLATE",
                        tpl.getId(),
                        tpl.getTitle() != null ? tpl.getTitle() : existing.getName(),
                        "Plantilla de turno que utiliza esta disciplina.",
                        "Archivar o reasignar las plantillas asociadas."
                    );
                }
            }
        }
        return acc.build();
    }

    @Transactional
    public void archiveDiscipline(UUID disciplineId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Discipline existing = disciplineRepository.findByIdAndTenantIdAndDeletedAtIsNull(disciplineId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Disciplina", disciplineId));
        LifecycleImpactDto impact = evaluateDisciplineImpact(disciplineId, LifecycleAction.DELETE);
        if (!impact.canProceed()) {
            throw new BusinessRuleException(impact.blockers().getFirst().message());
        }
        existing.markDeleted(TenantContextHolder.getUserId());
        disciplineRepository.save(existing);
    }

    @Transactional(readOnly = true)
    List<Discipline> listArchivedDisciplines(UUID tenantId) {
        return disciplineRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional
    void restoreDiscipline(UUID tenantId, UUID disciplineId) {
        Discipline existing = disciplineRepository.findByIdAndTenantId(disciplineId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Disciplina", disciplineId));
        if (!existing.isDeleted()) {
            return;
        }
        existing.restoreInactive();
        disciplineRepository.save(existing);
    }

    // ==================== Salones / Espacios ====================

    @Transactional(readOnly = true)
    public List<ScheduleSpaceDto> listSpaces(UUID branchId, SchedulingStatus status) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        return spaceRepository.searchSpaces(tenantId, branchId, status).stream()
            .map(s -> toSpaceDto(s, branchNames))
            .toList();
    }

    @Transactional
    public ScheduleSpaceDto createSpace(CreateScheduleSpaceRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        branchPublicApi.getBranchById(tenantId, req.branchId());
        ScheduleSpace entity = new ScheduleSpace(
            UUID.randomUUID(),
            tenantId,
            req.branchId(),
            req.name().trim(),
            req.capacity(),
            trimOrNull(req.notes())
        );
        return toSpaceDto(spaceRepository.save(entity), resolveBranchNames(tenantId));
    }

    @Transactional
    public ScheduleSpaceDto updateSpace(UUID spaceId, UpdateScheduleSpaceRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ScheduleSpace existing = spaceRepository.findByIdAndTenantIdAndDeletedAtIsNull(spaceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Salón", spaceId));
        existing.setName(req.name().trim());
        existing.setCapacity(req.capacity());
        existing.setNotes(trimOrNull(req.notes()));
        return toSpaceDto(spaceRepository.save(existing), resolveBranchNames(tenantId));
    }

    @Transactional
    public ScheduleSpaceDto updateSpaceStatus(UUID spaceId, SchedulingStatus status) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ScheduleSpace existing = spaceRepository.findByIdAndTenantIdAndDeletedAtIsNull(spaceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Salón", spaceId));
        existing.setStatus(status);
        return toSpaceDto(spaceRepository.save(existing), resolveBranchNames(tenantId));
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateSpaceImpact(UUID spaceId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ScheduleSpace existing = spaceRepository.findByIdAndTenantIdAndDeletedAtIsNull(spaceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Salón", spaceId));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.SCHEDULE_SPACE, existing.getId(), existing.getName(), action
        );
        List<ShiftTemplate> dependents = templateRepository.findByTenantIdAndSpaceIdAndDeletedAtIsNull(tenantId, spaceId);
        if (!dependents.isEmpty()) {
            if (action == LifecycleAction.DISABLE) {
                acc.addWarning("Existen " + dependents.size() + " plantilla(s) asignadas a este salón.");
            } else {
                acc.addBlocker(
                    "SPACE_TEMPLATES",
                    "No se puede archivar el salón porque está asignado en " + dependents.size() + " plantilla(s) de turno."
                );
                for (ShiftTemplate tpl : dependents) {
                    acc.addStrictDependent(
                        "SHIFT_TEMPLATE",
                        tpl.getId(),
                        tpl.getTitle() != null ? tpl.getTitle() : existing.getName(),
                        "Plantilla de turno ubicada en este salón.",
                        "Cambiar el salón de la plantilla o archivarla primero."
                    );
                }
            }
        }
        return acc.build();
    }

    @Transactional
    public void archiveSpace(UUID spaceId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ScheduleSpace existing = spaceRepository.findByIdAndTenantIdAndDeletedAtIsNull(spaceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Salón", spaceId));
        LifecycleImpactDto impact = evaluateSpaceImpact(spaceId, LifecycleAction.DELETE);
        if (!impact.canProceed()) {
            throw new BusinessRuleException(impact.blockers().getFirst().message());
        }
        existing.markDeleted(TenantContextHolder.getUserId());
        spaceRepository.save(existing);
    }

    @Transactional(readOnly = true)
    List<ScheduleSpace> listArchivedSpaces(UUID tenantId) {
        return spaceRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional
    void restoreSpace(UUID tenantId, UUID spaceId) {
        ScheduleSpace existing = spaceRepository.findByIdAndTenantId(spaceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Salón", spaceId));
        if (!existing.isDeleted()) {
            return;
        }
        existing.restoreInactive();
        spaceRepository.save(existing);
    }

    // ==================== Plantillas de Turno ====================

    @Transactional(readOnly = true)
    public List<ShiftTemplateDto> listTemplates(UUID branchId, Boolean activeOnly) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<ShiftTemplate> templates = templateRepository.searchTemplates(tenantId, branchId, activeOnly);
        return mapTemplates(tenantId, templates);
    }

    @Transactional
    public ShiftTemplateDto createTemplate(CreateShiftTemplateRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        branchPublicApi.getBranchById(tenantId, req.branchId());
        validateTimeAndDates(req.startTime(), req.endTime(), req.effectiveFrom(), req.effectiveUntil());
        validateDiscipline(tenantId, req.disciplineId());
        validateSpace(tenantId, req.branchId(), req.spaceId());
        validateStaff(tenantId, req.defaultStaffId());

        ShiftTemplate saved = templateRepository.save(new ShiftTemplate(
            UUID.randomUUID(),
            tenantId,
            req.branchId(),
            req.disciplineId(),
            req.spaceId(),
            req.defaultStaffId(),
            trimOrNull(req.title()),
            req.daysOfWeekMask(),
            req.startTime(),
            req.endTime(),
            req.effectiveFrom(),
            req.effectiveUntil(),
            trimOrNull(req.notes())
        ));
        return mapTemplates(tenantId, List.of(saved)).getFirst();
    }

    @Transactional
    public ShiftTemplateDto updateTemplate(UUID templateId, UpdateShiftTemplateRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ShiftTemplate existing = templateRepository.findByIdAndTenantIdAndDeletedAtIsNull(templateId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de turno", templateId));
        validateTimeAndDates(req.startTime(), req.endTime(), req.effectiveFrom(), req.effectiveUntil());
        validateDiscipline(tenantId, req.disciplineId());
        validateSpace(tenantId, existing.getBranchId(), req.spaceId());
        validateStaff(tenantId, req.defaultStaffId());

        existing.setDisciplineId(req.disciplineId());
        existing.setSpaceId(req.spaceId());
        existing.setDefaultStaffId(req.defaultStaffId());
        existing.setTitle(trimOrNull(req.title()));
        existing.setDaysOfWeekMask(req.daysOfWeekMask());
        existing.setStartTime(req.startTime());
        existing.setEndTime(req.endTime());
        existing.setEffectiveFrom(req.effectiveFrom());
        existing.setEffectiveUntil(req.effectiveUntil());
        existing.setNotes(trimOrNull(req.notes()));

        ShiftTemplate saved = templateRepository.save(existing);
        return mapTemplates(tenantId, List.of(saved)).getFirst();
    }

    @Transactional
    public ShiftTemplateDto updateTemplateActive(UUID templateId, boolean active) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ShiftTemplate existing = templateRepository.findByIdAndTenantIdAndDeletedAtIsNull(templateId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de turno", templateId));
        existing.setActive(active);
        ShiftTemplate saved = templateRepository.save(existing);
        return mapTemplates(tenantId, List.of(saved)).getFirst();
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateTemplateImpact(UUID templateId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ShiftTemplate existing = templateRepository.findByIdAndTenantIdAndDeletedAtIsNull(templateId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de turno", templateId));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.SHIFT_TEMPLATE,
            existing.getId(),
            existing.getTitle() != null ? existing.getTitle() : "Plantilla de turno",
            action
        );
        if (action == LifecycleAction.DELETE) {
            acc.addWarning("Las liquidaciones o cortes históricos ya generados conservarán sus snapshots intactos.");
        }
        return acc.build();
    }

    @Transactional
    public void archiveTemplate(UUID templateId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ShiftTemplate existing = templateRepository.findByIdAndTenantIdAndDeletedAtIsNull(templateId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de turno", templateId));
        existing.markDeleted(TenantContextHolder.getUserId());
        templateRepository.save(existing);
    }

    @Transactional(readOnly = true)
    List<ShiftTemplate> listArchivedTemplates(UUID tenantId) {
        return templateRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional
    void restoreTemplate(UUID tenantId, UUID templateId) {
        ShiftTemplate existing = templateRepository.findByIdAndTenantId(templateId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Plantilla de turno", templateId));
        if (!existing.isDeleted()) {
            return;
        }
        existing.restoreInactive();
        templateRepository.save(existing);
    }

    // ==================== Calendario y Excepciones ====================

    @Override
    @Transactional(readOnly = true)
    public List<CalendarShiftDto> listEffectiveShifts(
        UUID tenantId,
        UUID branchId,
        LocalDate fromDate,
        LocalDate toDate,
        UUID staffMemberId,
        UUID disciplineId,
        UUID spaceId
    ) {
        if (fromDate == null || toDate == null) {
            throw new ValidationException("El rango de fechas del calendario es obligatorio.");
        }
        if (fromDate.isAfter(toDate)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la fecha final.");
        }
        List<ShiftTemplate> templates = templateRepository.findEffectiveTemplatesInRange(tenantId, branchId, fromDate, toDate);
        List<ShiftOccurrence> occurrences = occurrenceRepository.findInRange(tenantId, branchId, fromDate, toDate);

        Map<UUID, Discipline> disciplinesById = new HashMap<>();
        for (Discipline d : disciplineRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId)) {
            disciplinesById.put(d.getId(), d);
        }
        // Incluir posibles disciplinas archivadas referenciadas por ocurrencias históricas
        for (ShiftOccurrence occ : occurrences) {
            disciplinesById.computeIfAbsent(occ.getDisciplineId(), id -> disciplineRepository.findByIdAndTenantId(id, tenantId).orElse(null));
        }

        Map<UUID, String> spaceNamesById = new HashMap<>();
        for (ScheduleSpace s : spaceRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId)) {
            spaceNamesById.put(s.getId(), s.getName());
        }

        Set<UUID> staffIds = new HashSet<>();
        for (ShiftTemplate tpl : templates) {
            if (tpl.getDefaultStaffId() != null) {
                staffIds.add(tpl.getDefaultStaffId());
            }
        }
        for (ShiftOccurrence occ : occurrences) {
            if (occ.getAssignedStaffId() != null) {
                staffIds.add(occ.getAssignedStaffId());
            }
            if (occ.getOriginalStaffId() != null) {
                staffIds.add(occ.getOriginalStaffId());
            }
        }
        Map<UUID, String> staffNames = new HashMap<>();
        for (Map.Entry<UUID, StaffMemberDto> entry : staffPublicApi.mapStaffByIds(tenantId, staffIds).entrySet()) {
            staffNames.put(entry.getKey(), entry.getValue().fullName());
        }

        List<CalendarShiftDto> projected = ScheduleCalendarProjector.project(
            fromDate,
            toDate,
            templates,
            occurrences,
            disciplinesById,
            spaceNamesById,
            staffNames
        );

        return projected.stream()
            .filter(item -> staffMemberId == null || staffMemberId.equals(item.assignedStaffId()))
            .filter(item -> disciplineId == null || disciplineId.equals(item.disciplineId()))
            .filter(item -> spaceId == null || spaceId.equals(item.spaceId()))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CalendarShiftDto> getCalendar(
        UUID branchId,
        LocalDate fromDate,
        LocalDate toDate,
        UUID staffMemberId,
        UUID disciplineId,
        UUID spaceId
    ) {
        return listEffectiveShifts(
            TenantContextHolder.getRequiredTenantId(),
            branchId,
            fromDate,
            toDate,
            staffMemberId,
            disciplineId,
            spaceId
        );
    }

    @Transactional
    public CalendarShiftDto upsertOccurrence(UpsertShiftOccurrenceRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ShiftOccurrence entity;
        if (req.templateId() != null) {
            ShiftTemplate template = templateRepository.findByIdAndTenantIdAndDeletedAtIsNull(req.templateId(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("Plantilla de turno", req.templateId()));
            UUID disciplineId = req.disciplineId() != null ? req.disciplineId() : template.getDisciplineId();
            validateDiscipline(tenantId, disciplineId);
            UUID spaceId = req.spaceId() != null ? req.spaceId() : template.getSpaceId();
            validateSpace(tenantId, template.getBranchId(), spaceId);
            LocalTime startTime = req.startTime() != null ? req.startTime() : template.getStartTime();
            LocalTime endTime = req.endTime() != null ? req.endTime() : template.getEndTime();
            if (!startTime.isBefore(endTime)) {
                throw new ValidationException("La hora de inicio debe ser menor a la hora de fin.");
            }
            UUID assignedStaffId = req.assignedStaffId() != null ? req.assignedStaffId() : template.getDefaultStaffId();
            if (req.coverageStatus() == ShiftCoverageStatus.SUBSTITUTED && assignedStaffId == null) {
                throw new ValidationException("Debes seleccionar al colaborador suplente.");
            }
            if (assignedStaffId != null) {
                validateStaff(tenantId, assignedStaffId);
            }

            entity = occurrenceRepository.findByTemplateIdAndShiftDate(template.getId(), req.shiftDate())
                .orElseGet(() -> new ShiftOccurrence(
                    UUID.randomUUID(),
                    tenantId,
                    template.getBranchId(),
                    template.getId(),
                    req.shiftDate(),
                    startTime,
                    endTime,
                    disciplineId,
                    spaceId,
                    assignedStaffId,
                    template.getDefaultStaffId(),
                    req.coverageStatus(),
                    trimOrNull(req.notes())
                ));
            entity.setStartTime(startTime);
            entity.setEndTime(endTime);
            entity.setDisciplineId(disciplineId);
            entity.setSpaceId(spaceId);
            entity.setAssignedStaffId(assignedStaffId);
            entity.setOriginalStaffId(template.getDefaultStaffId());
            entity.setCoverageStatus(req.coverageStatus());
            entity.setNotes(trimOrNull(req.notes()));
        } else {
            if (req.branchId() == null || req.disciplineId() == null || req.startTime() == null || req.endTime() == null) {
                throw new ValidationException("Para un turno extraordinario debes indicar sucursal, disciplina y rango horario.");
            }
            branchPublicApi.getBranchById(tenantId, req.branchId());
            validateDiscipline(tenantId, req.disciplineId());
            validateSpace(tenantId, req.branchId(), req.spaceId());
            validateStaff(tenantId, req.assignedStaffId());
            if (!req.startTime().isBefore(req.endTime())) {
                throw new ValidationException("La hora de inicio debe ser menor a la hora de fin.");
            }
            entity = new ShiftOccurrence(
                UUID.randomUUID(),
                tenantId,
                req.branchId(),
                null,
                req.shiftDate(),
                req.startTime(),
                req.endTime(),
                req.disciplineId(),
                req.spaceId(),
                req.assignedStaffId(),
                null,
                req.coverageStatus(),
                trimOrNull(req.notes())
            );
        }
        ShiftOccurrence saved = occurrenceRepository.save(entity);
        return listEffectiveShifts(tenantId, saved.getBranchId(), saved.getShiftDate(), saved.getShiftDate(), null, null, null)
            .stream()
            .filter(item -> saved.getId().equals(item.occurrenceId()))
            .findFirst()
            .orElseThrow();
    }

    @Transactional
    public void deleteOccurrence(UUID occurrenceId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ShiftOccurrence existing = occurrenceRepository.findByIdAndTenantId(occurrenceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Ajuste de turno", occurrenceId));
        occurrenceRepository.delete(existing);
    }

    // ==================== Helpers privados ====================

    private void clearPreviousDefaultOpen(UUID tenantId, UUID branchId, UUID excludeId) {
        for (Discipline other : disciplineRepository.findOtherDefaultOpen(tenantId, branchId, excludeId)) {
            other.setDefaultOpen(false);
            disciplineRepository.save(other);
        }
    }

    private void validateTimeAndDates(LocalTime start, LocalTime end, LocalDate effectiveFrom, LocalDate effectiveUntil) {
        if (!start.isBefore(end)) {
            throw new ValidationException("La hora de inicio debe ser anterior a la hora de fin.");
        }
        if (effectiveUntil != null && effectiveUntil.isBefore(effectiveFrom)) {
            throw new ValidationException("La fecha de fin de vigencia no puede ser anterior al inicio.");
        }
    }

    private void validateDiscipline(UUID tenantId, UUID disciplineId) {
        Discipline d = disciplineRepository.findByIdAndTenantIdAndDeletedAtIsNull(disciplineId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Disciplina", disciplineId));
        if (d.getStatus() != SchedulingStatus.ACTIVE) {
            throw new BusinessRuleException("La disciplina seleccionada está inactiva.");
        }
    }

    private void validateSpace(UUID tenantId, UUID branchId, UUID spaceId) {
        if (spaceId == null) {
            return;
        }
        ScheduleSpace s = spaceRepository.findByIdAndTenantIdAndDeletedAtIsNull(spaceId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Salón", spaceId));
        if (!s.getBranchId().equals(branchId)) {
            throw new ValidationException("El salón seleccionado pertenece a otra sucursal.");
        }
        if (s.getStatus() != SchedulingStatus.ACTIVE) {
            throw new BusinessRuleException("El salón seleccionado está inactivo.");
        }
    }

    private void validateStaff(UUID tenantId, UUID staffMemberId) {
        if (staffMemberId == null) {
            return;
        }
        staffPublicApi.getStaffMember(tenantId, staffMemberId);
    }

    private List<ShiftTemplateDto> mapTemplates(UUID tenantId, List<ShiftTemplate> templates) {
        if (templates.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        Map<UUID, Discipline> disciplines = new HashMap<>();
        for (Discipline d : disciplineRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId)) {
            disciplines.put(d.getId(), d);
        }
        Map<UUID, String> spaces = new HashMap<>();
        for (ScheduleSpace s : spaceRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId)) {
            spaces.put(s.getId(), s.getName());
        }
        Set<UUID> staffIds = new HashSet<>();
        for (ShiftTemplate t : templates) {
            if (t.getDefaultStaffId() != null) {
                staffIds.add(t.getDefaultStaffId());
            }
        }
        Map<UUID, StaffMemberDto> staffMap = staffPublicApi.mapStaffByIds(tenantId, staffIds);

        return templates.stream().map(t -> {
            Discipline d = disciplines.computeIfAbsent(
                t.getDisciplineId(),
                id -> disciplineRepository.findByIdAndTenantId(id, tenantId).orElse(null)
            );
            StaffMemberDto staff = t.getDefaultStaffId() != null ? staffMap.get(t.getDefaultStaffId()) : null;
            return new ShiftTemplateDto(
                t.getId(),
                t.getTenantId(),
                t.getBranchId(),
                branchNames.getOrDefault(t.getBranchId(), "Sucursal"),
                t.getDisciplineId(),
                d != null ? d.getName() : "Disciplina",
                d != null ? d.getColorHex() : "#0EA5E9",
                d != null ? d.getDisciplineMode() : null,
                d != null && d.isDefaultOpen(),
                t.getSpaceId(),
                t.getSpaceId() != null ? spaces.getOrDefault(t.getSpaceId(), "Salón") : null,
                t.getDefaultStaffId(),
                staff != null ? staff.fullName() : null,
                t.getTitle(),
                t.getDaysOfWeekMask(),
                ScheduleCalendarProjector.decodeDayLabels(t.getDaysOfWeekMask()),
                t.getStartTime(),
                t.getEndTime(),
                t.getEffectiveFrom(),
                t.getEffectiveUntil(),
                t.isActive(),
                t.getNotes(),
                t.getCreatedAt(),
                t.getUpdatedAt()
            );
        }).toList();
    }

    private Map<UUID, String> resolveBranchNames(UUID tenantId) {
        Map<UUID, String> map = new HashMap<>();
        for (BranchDto b : branchPublicApi.getBranchesByTenant(tenantId)) {
            map.put(b.id(), b.name());
        }
        return map;
    }

    private DisciplineDto toDisciplineDto(Discipline d, Map<UUID, String> branchNames) {
        String branchName = d.getBranchId() != null ? branchNames.getOrDefault(d.getBranchId(), "Sucursal") : "Todas las sedes";
        return new DisciplineDto(
            d.getId(),
            d.getTenantId(),
            d.getBranchId(),
            branchName,
            d.getName(),
            d.getCode(),
            d.getColorHex(),
            d.getIcon(),
            d.getDisciplineMode(),
            d.getDisciplineMode().displayName(),
            d.isDefaultOpen(),
            d.getStatus(),
            d.getStatus().displayName(),
            d.getNotes(),
            d.getCreatedAt(),
            d.getUpdatedAt()
        );
    }

    private ScheduleSpaceDto toSpaceDto(ScheduleSpace s, Map<UUID, String> branchNames) {
        return new ScheduleSpaceDto(
            s.getId(),
            s.getTenantId(),
            s.getBranchId(),
            branchNames.getOrDefault(s.getBranchId(), "Sucursal"),
            s.getName(),
            s.getCapacity(),
            s.getStatus(),
            s.getStatus().displayName(),
            s.getNotes(),
            s.getCreatedAt(),
            s.getUpdatedAt()
        );
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

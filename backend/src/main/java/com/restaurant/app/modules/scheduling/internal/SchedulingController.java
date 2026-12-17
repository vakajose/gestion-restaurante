package com.restaurant.app.modules.scheduling.internal;

import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.modules.scheduling.api.CalendarShiftDto;
import com.restaurant.app.modules.scheduling.api.CreateDisciplineRequest;
import com.restaurant.app.modules.scheduling.api.CreateScheduleSpaceRequest;
import com.restaurant.app.modules.scheduling.api.CreateShiftTemplateRequest;
import com.restaurant.app.modules.scheduling.api.DisciplineDto;
import com.restaurant.app.modules.scheduling.api.ScheduleSpaceDto;
import com.restaurant.app.modules.scheduling.api.SchedulingStatus;
import com.restaurant.app.modules.scheduling.api.ShiftTemplateDto;
import com.restaurant.app.modules.scheduling.api.UpdateDisciplineRequest;
import com.restaurant.app.modules.scheduling.api.UpdateScheduleSpaceRequest;
import com.restaurant.app.modules.scheduling.api.UpdateShiftTemplateRequest;
import com.restaurant.app.modules.scheduling.api.UpsertShiftOccurrenceRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/scheduling")
class SchedulingController {

    private final SchedulingServiceImpl schedulingService;

    SchedulingController(SchedulingServiceImpl schedulingService) {
        this.schedulingService = schedulingService;
    }

    record UpdateStatusRequest(@NotNull SchedulingStatus status) {
    }

    record UpdateActiveRequest(boolean active) {
    }

    // ==================== Disciplinas ====================

    @GetMapping("/disciplines")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'compensation:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<DisciplineDto>> listDisciplines(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) SchedulingStatus status
    ) {
        return ResponseEntity.ok(schedulingService.listDisciplines(branchId, status));
    }

    @PostMapping("/disciplines")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<DisciplineDto> createDiscipline(@Valid @RequestBody CreateDisciplineRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(schedulingService.createDiscipline(req));
    }

    @PutMapping("/disciplines/{disciplineId}")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<DisciplineDto> updateDiscipline(
        @PathVariable UUID disciplineId,
        @Valid @RequestBody UpdateDisciplineRequest req
    ) {
        return ResponseEntity.ok(schedulingService.updateDiscipline(disciplineId, req));
    }

    @PatchMapping("/disciplines/{disciplineId}/status")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<DisciplineDto> updateDisciplineStatus(
        @PathVariable UUID disciplineId,
        @Valid @RequestBody UpdateStatusRequest req
    ) {
        return ResponseEntity.ok(schedulingService.updateDisciplineStatus(disciplineId, req.status()));
    }

    @GetMapping("/disciplines/{disciplineId}/lifecycle-impact")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'scheduling:write', 'scheduling:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> evaluateDisciplineImpact(
        @PathVariable UUID disciplineId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(schedulingService.evaluateDisciplineImpact(disciplineId, action));
    }

    @DeleteMapping("/disciplines/{disciplineId}")
    @PreAuthorize("hasAuthority('scheduling:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> archiveDiscipline(@PathVariable UUID disciplineId) {
        schedulingService.archiveDiscipline(disciplineId);
        return ResponseEntity.noContent().build();
    }

    // ==================== Salones ====================

    @GetMapping("/spaces")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'compensation:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<ScheduleSpaceDto>> listSpaces(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) SchedulingStatus status
    ) {
        return ResponseEntity.ok(schedulingService.listSpaces(branchId, status));
    }

    @PostMapping("/spaces")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ScheduleSpaceDto> createSpace(@Valid @RequestBody CreateScheduleSpaceRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(schedulingService.createSpace(req));
    }

    @PutMapping("/spaces/{spaceId}")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ScheduleSpaceDto> updateSpace(
        @PathVariable UUID spaceId,
        @Valid @RequestBody UpdateScheduleSpaceRequest req
    ) {
        return ResponseEntity.ok(schedulingService.updateSpace(spaceId, req));
    }

    @PatchMapping("/spaces/{spaceId}/status")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ScheduleSpaceDto> updateSpaceStatus(
        @PathVariable UUID spaceId,
        @Valid @RequestBody UpdateStatusRequest req
    ) {
        return ResponseEntity.ok(schedulingService.updateSpaceStatus(spaceId, req.status()));
    }

    @GetMapping("/spaces/{spaceId}/lifecycle-impact")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'scheduling:write', 'scheduling:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> evaluateSpaceImpact(
        @PathVariable UUID spaceId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(schedulingService.evaluateSpaceImpact(spaceId, action));
    }

    @DeleteMapping("/spaces/{spaceId}")
    @PreAuthorize("hasAuthority('scheduling:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> archiveSpace(@PathVariable UUID spaceId) {
        schedulingService.archiveSpace(spaceId);
        return ResponseEntity.noContent().build();
    }

    // ==================== Plantillas ====================

    @GetMapping("/templates")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'compensation:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<ShiftTemplateDto>> listTemplates(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(required = false) Boolean activeOnly
    ) {
        return ResponseEntity.ok(schedulingService.listTemplates(branchId, activeOnly));
    }

    @PostMapping("/templates")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ShiftTemplateDto> createTemplate(@Valid @RequestBody CreateShiftTemplateRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(schedulingService.createTemplate(req));
    }

    @PutMapping("/templates/{templateId}")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ShiftTemplateDto> updateTemplate(
        @PathVariable UUID templateId,
        @Valid @RequestBody UpdateShiftTemplateRequest req
    ) {
        return ResponseEntity.ok(schedulingService.updateTemplate(templateId, req));
    }

    @PatchMapping("/templates/{templateId}/status")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<ShiftTemplateDto> updateTemplateStatus(
        @PathVariable UUID templateId,
        @Valid @RequestBody UpdateActiveRequest req
    ) {
        return ResponseEntity.ok(schedulingService.updateTemplateActive(templateId, req.active()));
    }

    @GetMapping("/templates/{templateId}/lifecycle-impact")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'scheduling:write', 'scheduling:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<LifecycleImpactDto> evaluateTemplateImpact(
        @PathVariable UUID templateId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        return ResponseEntity.ok(schedulingService.evaluateTemplateImpact(templateId, action));
    }

    @DeleteMapping("/templates/{templateId}")
    @PreAuthorize("hasAuthority('scheduling:delete') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> archiveTemplate(@PathVariable UUID templateId) {
        schedulingService.archiveTemplate(templateId);
        return ResponseEntity.noContent().build();
    }

    // ==================== Calendario y Excepciones ====================

    @GetMapping("/calendar")
    @PreAuthorize("hasAnyAuthority('scheduling:read', 'staff:read', 'compensation:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<List<CalendarShiftDto>> getCalendar(
        @RequestParam(required = false) UUID branchId,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) UUID staffMemberId,
        @RequestParam(required = false) UUID disciplineId,
        @RequestParam(required = false) UUID spaceId
    ) {
        return ResponseEntity.ok(schedulingService.getCalendar(branchId, from, to, staffMemberId, disciplineId, spaceId));
    }

    @PostMapping("/occurrences")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<CalendarShiftDto> upsertOccurrence(@Valid @RequestBody UpsertShiftOccurrenceRequest req) {
        return ResponseEntity.ok(schedulingService.upsertOccurrence(req));
    }

    @DeleteMapping("/occurrences/{occurrenceId}")
    @PreAuthorize("hasAuthority('scheduling:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<Void> deleteOccurrence(@PathVariable UUID occurrenceId) {
        schedulingService.deleteOccurrence(occurrenceId);
        return ResponseEntity.noContent().build();
    }
}

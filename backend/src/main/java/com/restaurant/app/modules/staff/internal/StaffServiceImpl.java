package com.restaurant.app.modules.staff.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactAccumulator;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.company.api.BranchDto;
import com.restaurant.app.modules.company.api.BranchPublicApi;
import com.restaurant.app.modules.staff.api.CreateStaffMemberRequest;
import com.restaurant.app.modules.staff.api.EngagementType;
import com.restaurant.app.modules.staff.api.StaffArchiveGuard;
import com.restaurant.app.modules.staff.api.StaffCategory;
import com.restaurant.app.modules.staff.api.StaffMemberDto;
import com.restaurant.app.modules.staff.api.StaffPublicApi;
import com.restaurant.app.modules.staff.api.StaffStatus;
import com.restaurant.app.modules.staff.api.UpdateStaffMemberRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
class StaffServiceImpl implements StaffPublicApi {

    private final StaffMemberRepository staffRepository;
    private final BranchPublicApi branchPublicApi;
    private final UserPublicApi userPublicApi;
    private final List<StaffArchiveGuard> archiveGuards;

    StaffServiceImpl(
        StaffMemberRepository staffRepository,
        BranchPublicApi branchPublicApi,
        UserPublicApi userPublicApi,
        List<StaffArchiveGuard> archiveGuards
    ) {
        this.staffRepository = staffRepository;
        this.branchPublicApi = branchPublicApi;
        this.userPublicApi = userPublicApi;
        this.archiveGuards = archiveGuards != null ? archiveGuards : List.of();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffMemberDto> listStaff(
        UUID branchId,
        StaffStatus status,
        StaffCategory category,
        EngagementType engagementType
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        List<StaffMember> members = staffRepository.searchStaff(tenantId, branchId, status, category, engagementType);
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        Map<UUID, String> usernames = resolveUsernames(tenantId);
        return members.stream()
            .map(m -> toDto(m, branchNames, usernames))
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public StaffMemberDto getStaffMember(UUID tenantId, UUID staffMemberId) {
        StaffMember member = staffRepository.findByIdAndTenantIdAndDeletedAtIsNull(staffMemberId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Colaborador", staffMemberId));
        return toDto(member, resolveBranchNames(tenantId), resolveUsernames(tenantId));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StaffMemberDto> findStaffMember(UUID tenantId, UUID staffMemberId) {
        return staffRepository.findByIdAndTenantIdAndDeletedAtIsNull(staffMemberId, tenantId)
            .map(m -> toDto(m, resolveBranchNames(tenantId), resolveUsernames(tenantId)));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, StaffMemberDto> mapStaffByIds(UUID tenantId, Collection<UUID> staffMemberIds) {
        if (staffMemberIds == null || staffMemberIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> branchNames = resolveBranchNames(tenantId);
        Map<UUID, String> usernames = resolveUsernames(tenantId);
        Map<UUID, StaffMemberDto> result = new HashMap<>();
        for (StaffMember m : staffRepository.findByTenantIdAndIdInAndDeletedAtIsNull(tenantId, staffMemberIds)) {
            result.put(m.getId(), toDto(m, branchNames, usernames));
        }
        return Map.copyOf(result);
    }

    @Transactional
    public StaffMemberDto createStaffMember(CreateStaffMemberRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        String documentNumber = trimOrNull(req.documentNumber());
        validateReferencesAndUniqueness(tenantId, req.branchId(), req.userId(), documentNumber, null);

        StaffMember entity = new StaffMember(
            UUID.randomUUID(),
            tenantId,
            req.branchId(),
            req.userId(),
            req.fullName().trim(),
            documentNumber,
            trimOrNull(req.phone()),
            trimOrNull(req.email()),
            req.staffCategory(),
            req.engagementType(),
            trimOrNull(req.specialtySummary()),
            req.requireAttendanceOverride(),
            trimOrNull(req.notes())
        );
        StaffMember saved = staffRepository.save(entity);
        return toDto(saved, resolveBranchNames(tenantId), resolveUsernames(tenantId));
    }

    @Transactional
    public StaffMemberDto updateStaffMember(UUID staffMemberId, UpdateStaffMemberRequest req) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMember existing = staffRepository.findByIdAndTenantIdAndDeletedAtIsNull(staffMemberId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Colaborador", staffMemberId));

        String documentNumber = trimOrNull(req.documentNumber());
        validateReferencesAndUniqueness(tenantId, req.branchId(), req.userId(), documentNumber, staffMemberId);

        existing.setBranchId(req.branchId());
        existing.setUserId(req.userId());
        existing.setFullName(req.fullName().trim());
        existing.setDocumentNumber(documentNumber);
        existing.setPhone(trimOrNull(req.phone()));
        existing.setEmail(trimOrNull(req.email()));
        existing.setStaffCategory(req.staffCategory());
        existing.setEngagementType(req.engagementType());
        existing.setSpecialtySummary(trimOrNull(req.specialtySummary()));
        existing.setRequireAttendanceOverride(req.requireAttendanceOverride());
        existing.setNotes(trimOrNull(req.notes()));

        StaffMember saved = staffRepository.save(existing);
        return toDto(saved, resolveBranchNames(tenantId), resolveUsernames(tenantId));
    }

    @Transactional
    public StaffMemberDto updateStatus(UUID staffMemberId, StaffStatus status) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMember existing = staffRepository.findByIdAndTenantIdAndDeletedAtIsNull(staffMemberId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Colaborador", staffMemberId));
        existing.setStatus(status);
        StaffMember saved = staffRepository.save(existing);
        return toDto(saved, resolveBranchNames(tenantId), resolveUsernames(tenantId));
    }

    @Transactional(readOnly = true)
    public LifecycleImpactDto evaluateImpact(UUID staffMemberId, LifecycleAction action) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMember existing = staffRepository.findByIdAndTenantIdAndDeletedAtIsNull(staffMemberId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Colaborador", staffMemberId));
        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.STAFF_MEMBER,
            existing.getId(),
            existing.getFullName(),
            action
        );
        for (StaffArchiveGuard guard : archiveGuards) {
            guard.contributeImpact(tenantId, staffMemberId, action, acc);
        }
        return acc.build();
    }

    @Transactional
    public void archiveStaffMember(UUID staffMemberId) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        StaffMember existing = staffRepository.findByIdAndTenantIdAndDeletedAtIsNull(staffMemberId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Colaborador", staffMemberId));

        LifecycleImpactAccumulator acc = new LifecycleImpactAccumulator(
            LifecycleEntityType.STAFF_MEMBER,
            existing.getId(),
            existing.getFullName(),
            LifecycleAction.DELETE
        );
        for (StaffArchiveGuard guard : archiveGuards) {
            guard.contributeImpact(tenantId, staffMemberId, LifecycleAction.DELETE, acc);
        }
        LifecycleImpactDto impact = acc.build();
        if (!impact.canProceed()) {
            String message = impact.blockers().isEmpty()
                ? "El colaborador tiene dependencias activas que impiden archivarlo."
                : impact.blockers().getFirst().message();
            throw new BusinessRuleException(message);
        }

        existing.markDeleted(TenantContextHolder.getUserId());
        staffRepository.save(existing);
    }

    @Transactional(readOnly = true)
    List<StaffMember> listArchived(UUID tenantId) {
        return staffRepository.findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(tenantId);
    }

    @Transactional(readOnly = true)
    Optional<String> findRestoreConflictReason(UUID tenantId, UUID staffMemberId) {
        Optional<StaffMember> opt = staffRepository.findByIdAndTenantId(staffMemberId, tenantId);
        if (opt.isEmpty()) {
            return Optional.empty();
        }
        StaffMember candidate = opt.get();
        if (!candidate.isDeleted()) {
            return Optional.empty();
        }
        if (candidate.getDocumentNumber() != null
            && !candidate.getDocumentNumber().isBlank()
            && staffRepository.existsActiveByDocumentNumber(tenantId, candidate.getDocumentNumber(), candidate.getId())) {
            return Optional.of("Ya existe otro colaborador activo con el documento '" + candidate.getDocumentNumber() + "'.");
        }
        if (candidate.getUserId() != null
            && staffRepository.existsActiveByUserId(tenantId, candidate.getUserId(), candidate.getId())) {
            return Optional.of("El usuario del sistema vinculado ya está asignado a otro colaborador activo.");
        }
        return Optional.empty();
    }

    @Transactional
    void restoreStaffMember(UUID tenantId, UUID staffMemberId) {
        StaffMember existing = staffRepository.findByIdAndTenantId(staffMemberId, tenantId)
            .orElseThrow(() -> new EntityNotFoundException("Colaborador", staffMemberId));
        if (!existing.isDeleted()) {
            return;
        }
        Optional<String> conflict = findRestoreConflictReason(tenantId, staffMemberId);
        if (conflict.isPresent()) {
            throw new ResourceConflictException(conflict.get());
        }
        existing.restoreInactive();
        staffRepository.save(existing);
    }

    private void validateReferencesAndUniqueness(
        UUID tenantId,
        UUID branchId,
        UUID userId,
        String documentNumber,
        UUID excludeId
    ) {
        if (branchId != null) {
            branchPublicApi.getBranchById(tenantId, branchId);
        }
        if (userId != null) {
            userPublicApi.getUserById(tenantId, userId);
            if (staffRepository.existsActiveByUserId(tenantId, userId, excludeId)) {
                throw new ResourceConflictException("Este usuario del sistema ya está vinculado a otro colaborador activo.");
            }
        }
        if (documentNumber != null && staffRepository.existsActiveByDocumentNumber(tenantId, documentNumber, excludeId)) {
            throw new ResourceConflictException("Ya existe un colaborador activo con el documento '" + documentNumber + "'.");
        }
    }

    private Map<UUID, String> resolveBranchNames(UUID tenantId) {
        Map<UUID, String> map = new HashMap<>();
        for (BranchDto b : branchPublicApi.getBranchesByTenant(tenantId)) {
            map.put(b.id(), b.name());
        }
        return map;
    }

    private Map<UUID, String> resolveUsernames(UUID tenantId) {
        Map<UUID, String> map = new HashMap<>();
        for (UserSummaryDto u : userPublicApi.getUsersByTenant(tenantId)) {
            map.put(u.id(), u.username());
        }
        return map;
    }

    private StaffMemberDto toDto(
        StaffMember m,
        Map<UUID, String> branchNames,
        Map<UUID, String> usernames
    ) {
        String branchName = m.getBranchId() != null
            ? branchNames.getOrDefault(m.getBranchId(), "Sucursal")
            : "Todas las sedes";
        String linkedUsername = m.getUserId() != null ? usernames.get(m.getUserId()) : null;
        return new StaffMemberDto(
            m.getId(),
            m.getTenantId(),
            m.getBranchId(),
            branchName,
            m.getUserId(),
            linkedUsername,
            m.getFullName(),
            m.getDocumentNumber(),
            m.getPhone(),
            m.getEmail(),
            m.getStaffCategory(),
            m.getStaffCategory().displayName(),
            m.getEngagementType(),
            m.getEngagementType().displayName(),
            m.getSpecialtySummary(),
            m.getRequireAttendanceOverride(),
            m.getStatus(),
            m.getStatus().displayName(),
            m.getNotes(),
            m.getCreatedAt(),
            m.getUpdatedAt()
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

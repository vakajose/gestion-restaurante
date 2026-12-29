package com.restaurant.app.modules.staff.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface StaffPublicApi {

    List<StaffMemberDto> listStaff(
        UUID branchId,
        StaffStatus status,
        StaffCategory category,
        EngagementType engagementType
    );

    StaffMemberDto getStaffMember(UUID tenantId, UUID staffMemberId);

    Optional<StaffMemberDto> findStaffMember(UUID tenantId, UUID staffMemberId);

    Map<UUID, StaffMemberDto> mapStaffByIds(UUID tenantId, Collection<UUID> staffMemberIds);
}

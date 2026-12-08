package com.restaurant.app.modules.coaches.api;

import java.time.LocalDate;
import java.util.UUID;

public interface CoachPublicApi {

    CoachCommissionReportSnapshotDto getCommissionReport(
        UUID tenantId,
        UUID branchId,
        LocalDate from,
        LocalDate to,
        UUID coachId
    );
}

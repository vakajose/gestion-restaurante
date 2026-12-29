package com.restaurant.app.modules.compensation.api;

import java.time.LocalDate;
import java.util.UUID;

public interface CompensationPublicApi {

    CompensationReportSnapshotDto getCompensationReport(
        UUID tenantId,
        UUID branchId,
        LocalDate from,
        LocalDate to,
        UUID staffMemberId
    );
}

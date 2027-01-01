package com.restaurant.app.core.recovery.internal.infrastructure;

import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface FailedProcessRepository extends JpaRepository<FailedProcessEntity, UUID> {

    Optional<FailedProcessEntity> findByTenantIdAndReferenceIdAndProcess(UUID tenantId, UUID referenceId, String process);

    List<FailedProcessEntity> findTop100ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
        ProcessStatus status, Instant now);

    /** Solo cambia la fila si sigue como se leyó: así una sola instancia toma cada intento. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        UPDATE FailedProcessEntity p
        SET p.status = :status, p.retries = :retries, p.attemptStartedAt = :attemptStartedAt,
            p.nextAttemptAt = :nextAttemptAt, p.lastError = :lastError, p.resolvedAt = :resolvedAt
        WHERE p.id = :id AND p.status = :expectedStatus AND p.retries = :expectedRetries
          AND p.nextAttemptAt IS NOT DISTINCT FROM :expectedNextAttemptAt
        """)
    int replace(
        @Param("id") UUID id,
        @Param("expectedStatus") ProcessStatus expectedStatus,
        @Param("expectedRetries") int expectedRetries,
        @Param("expectedNextAttemptAt") Instant expectedNextAttemptAt,
        @Param("status") ProcessStatus status,
        @Param("retries") int retries,
        @Param("attemptStartedAt") Instant attemptStartedAt,
        @Param("nextAttemptAt") Instant nextAttemptAt,
        @Param("lastError") String lastError,
        @Param("resolvedAt") Instant resolvedAt
    );

    @Modifying(flushAutomatically = true)
    @Query("""
        UPDATE FailedProcessEntity p
        SET p.status = com.restaurant.app.core.recovery.internal.domain.ProcessStatus.RESOLVED,
            p.attemptStartedAt = NULL, p.nextAttemptAt = NULL, p.resolvedAt = :now
        WHERE p.tenantId = :tenantId AND p.referenceId = :referenceId AND p.process = :process
          AND p.status <> com.restaurant.app.core.recovery.internal.domain.ProcessStatus.RESOLVED
        """)
    int resolve(
        @Param("process") String process,
        @Param("tenantId") UUID tenantId,
        @Param("referenceId") UUID referenceId,
        @Param("now") Instant now
    );

    @Query("""
        SELECT p FROM FailedProcessEntity p
        WHERE p.status IN :statuses
          AND (:anyTenant = TRUE OR p.tenantId = :tenantId)
          AND (:anyBranch = TRUE OR p.branchId = :branchId)
          AND (:anyProcess = TRUE OR p.process IN :processes)
        """)
    Page<FailedProcessEntity> search(
        @Param("statuses") Collection<ProcessStatus> statuses,
        @Param("anyTenant") boolean anyTenant,
        @Param("tenantId") UUID tenantId,
        @Param("anyBranch") boolean anyBranch,
        @Param("branchId") UUID branchId,
        @Param("anyProcess") boolean anyProcess,
        @Param("processes") Collection<String> processes,
        Pageable pageable
    );

    List<FailedProcessEntity> findByTenantIdAndProcessInAndReferenceIdInAndStatusInOrderByOccurredAtDesc(
        UUID tenantId, Collection<String> processes, Collection<UUID> referenceIds, Collection<ProcessStatus> statuses);
}

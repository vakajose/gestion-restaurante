package com.restaurant.app.core.recovery.internal.infrastructure;

import com.restaurant.app.core.recovery.api.FailedProcessDto;
import com.restaurant.app.core.recovery.api.FailedProcessStatus;
import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import com.restaurant.app.core.recovery.internal.domain.RecoverableProcess;
import com.restaurant.app.core.recovery.internal.domain.Subject;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "failed_processes", uniqueConstraints =
    @UniqueConstraint(name = "uq_failed_process_reference", columnNames = {"tenant_id", "reference_id", "process"}))
class FailedProcessEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "branch_id", updatable = false)
    private UUID branchId;

    @Column(name = "process", nullable = false, updatable = false, length = 80)
    private String process;

    @Column(name = "reference_id", nullable = false, updatable = false)
    private UUID referenceId;

    @Column(name = "label", updatable = false, length = 200)
    private String label;

    @Column(name = "detail", updatable = false, length = 500)
    private String detail;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "policy", updatable = false, length = 40)
    private String policy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ProcessStatus status;

    @Column(name = "retries", nullable = false)
    private int retries;

    @Column(name = "failed_at", nullable = false, updatable = false)
    private Instant failedAt;

    @Column(name = "attempt_started_at")
    private Instant attemptStartedAt;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected FailedProcessEntity() {
    }

    FailedProcessEntity(RecoverableProcess source) {
        Subject subject = source.subject();
        this.tenantId = subject.tenantId();
        this.branchId = subject.branchId();
        this.process = source.process();
        this.referenceId = subject.referenceId();
        this.label = truncate(subject.label(), 200);
        this.detail = truncate(subject.detail(), 500);
        this.occurredAt = subject.occurredAt();
        this.policy = source.policy();
        this.status = source.status();
        this.retries = source.retries();
        this.failedAt = source.failedAt();
        this.attemptStartedAt = source.attemptStartedAt();
        this.nextAttemptAt = source.nextAttemptAt();
        this.lastError = truncate(source.lastError(), 500);
        this.resolvedAt = source.resolvedAt();
    }

    RecoverableProcess toDomain() {
        return new RecoverableProcess(
            id, process, new Subject(tenantId, branchId, referenceId, label, detail, occurredAt), policy,
            status, retries, failedAt, attemptStartedAt, nextAttemptAt, lastError, resolvedAt
        );
    }

    FailedProcessDto toDto() {
        return new FailedProcessDto(
            id, tenantId, branchId, process, referenceId, label, detail, occurredAt, failedAt,
            FailedProcessStatus.valueOf(status.name()), retries, nextAttemptAt, lastError
        );
    }

    static String truncate(String value, int max) {
        return value != null && value.length() > max ? value.substring(0, max) : value;
    }
}

package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailMessageStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface MailMessageRepository extends JpaRepository<MailMessage, UUID>, JpaSpecificationExecutor<MailMessage> {

    Optional<MailMessage> findByIdempotencyKey(String idempotencyKey);

    @Query("""
        SELECT m FROM MailMessage m
        WHERE m.status IN :statuses
          AND (m.nextAttemptAt IS NULL OR m.nextAttemptAt <= :now)
        ORDER BY m.createdAt ASC
        """)
    Page<MailMessage> findDueMessages(
        @Param("statuses") List<MailMessageStatus> statuses,
        @Param("now") Instant now,
        Pageable pageable
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        UPDATE MailMessage m
        SET m.status = com.restaurant.app.core.mail.api.MailMessageStatus.SENDING,
            m.updatedAt = :now
        WHERE m.id = :id
          AND m.status IN (
              com.restaurant.app.core.mail.api.MailMessageStatus.QUEUED,
              com.restaurant.app.core.mail.api.MailMessageStatus.RETRY_SCHEDULED
          )
        """)
    int claimForSending(@Param("id") UUID id, @Param("now") Instant now);

    long countByStatusAndSentAtGreaterThanEqual(MailMessageStatus status, Instant since);

    long countByStatusIn(List<MailMessageStatus> statuses);

    long countByStatusAndUpdatedAtGreaterThanEqual(MailMessageStatus status, Instant since);
}

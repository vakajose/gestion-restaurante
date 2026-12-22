package com.restaurant.app.core.mail.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface MailDeliveryAttemptRepository extends JpaRepository<MailDeliveryAttempt, UUID> {

    List<MailDeliveryAttempt> findByMailMessageIdOrderByAttemptNumberAsc(UUID mailMessageId);
}

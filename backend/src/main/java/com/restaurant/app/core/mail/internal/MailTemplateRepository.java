package com.restaurant.app.core.mail.internal;

import org.springframework.data.jpa.repository.JpaRepository;

interface MailTemplateRepository extends JpaRepository<MailTemplate, String> {
}

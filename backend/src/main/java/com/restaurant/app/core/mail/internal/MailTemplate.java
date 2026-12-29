package com.restaurant.app.core.mail.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mail_templates")
class MailTemplate {

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 400)
    private String description;

    @Column(name = "subject_template", nullable = false, length = 255)
    private String subjectTemplate;

    @Column(name = "html_body", nullable = false, columnDefinition = "TEXT")
    private String htmlBody;

    @Column(name = "text_body", columnDefinition = "TEXT")
    private String textBody;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Version
    private long version;

    protected MailTemplate() {
    }

    MailTemplate(
        String code,
        String name,
        String description,
        String subjectTemplate,
        String htmlBody,
        String textBody,
        boolean active
    ) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.subjectTemplate = subjectTemplate;
        this.htmlBody = htmlBody;
        this.textBody = textBody;
        this.active = active;
        this.updatedAt = Instant.now();
    }

    String getCode() { return code; }
    String getName() { return name; }
    void setName(String name) { this.name = name; }
    String getDescription() { return description; }
    void setDescription(String description) { this.description = description; }
    String getSubjectTemplate() { return subjectTemplate; }
    void setSubjectTemplate(String subjectTemplate) { this.subjectTemplate = subjectTemplate; }
    String getHtmlBody() { return htmlBody; }
    void setHtmlBody(String htmlBody) { this.htmlBody = htmlBody; }
    String getTextBody() { return textBody; }
    void setTextBody(String textBody) { this.textBody = textBody; }
    boolean isActive() { return active; }
    void setActive(boolean active) { this.active = active; }
    Instant getUpdatedAt() { return updatedAt; }
    void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    UUID getUpdatedBy() { return updatedBy; }
    void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
}

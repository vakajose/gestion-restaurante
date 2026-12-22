package com.restaurant.app.modules.backoffice.internal;

import com.restaurant.app.core.mail.api.MailAdminService;
import com.restaurant.app.core.mail.api.MailAdminService.MailConfigDto;
import com.restaurant.app.core.mail.api.MailAdminService.MailMessageDetailDto;
import com.restaurant.app.core.mail.api.MailAdminService.MailMessageSummaryDto;
import com.restaurant.app.core.mail.api.MailAdminService.MailQueueStatsDto;
import com.restaurant.app.core.mail.api.MailAdminService.MailTemplateCatalogEntryDto;
import com.restaurant.app.core.mail.api.MailAdminService.MailTemplateDto;
import com.restaurant.app.core.mail.api.MailAdminService.MailTemplatePreviewResponse;
import com.restaurant.app.core.mail.api.MailAdminService.MailTestResultDto;
import com.restaurant.app.core.mail.api.MailAdminService.PreviewMailTemplateRequest;
import com.restaurant.app.core.mail.api.MailAdminService.UpdateMailConfigRequest;
import com.restaurant.app.core.mail.api.MailAdminService.UpdateMailTemplateRequest;
import com.restaurant.app.core.mail.api.MailMessageStatus;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/backoffice/mail")
class BackofficeMailController {

    private final MailAdminService mailAdminService;
    private final PlatformAuditService platformAuditService;

    BackofficeMailController(MailAdminService mailAdminService, PlatformAuditService platformAuditService) {
        this.mailAdminService = mailAdminService;
        this.platformAuditService = platformAuditService;
    }

    record SendTestEmailRequest(String recipientEmail) {
    }

    @GetMapping("/config")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<MailConfigDto> getConfig() {
        return ResponseEntity.ok(mailAdminService.getConfig());
    }

    @PutMapping("/config")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<MailConfigDto> updateConfig(
        @RequestBody UpdateMailConfigRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        UUID adminId = actor != null ? actor.adminId() : null;
        MailConfigDto updated = mailAdminService.updateConfig(request, adminId);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("enabled", updated.enabled());
        details.put("provider", updated.provider().name());
        details.put("fromAddress", updated.fromAddress());
        details.put("smtpHost", updated.smtpHost());
        details.put("smtpPort", updated.smtpPort());
        details.put("dailyQuotaLimit", updated.dailyQuotaLimit());
        details.put("retryMaxAttempts", updated.retryMaxAttempts());
        details.put("retryInitialDelaySeconds", updated.retryInitialDelaySeconds());
        details.put("retryBackoffMultiplier", updated.retryBackoffMultiplier());
        details.put("retryMaxDelaySeconds", updated.retryMaxDelaySeconds());
        platformAuditService.record(
            actor,
            "MAIL_CONFIG_UPDATED",
            "MAIL_CONFIG",
            "singleton",
            details,
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/test")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<MailTestResultDto> sendTestEmail(
        @RequestBody SendTestEmailRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        String recipient = request != null ? request.recipientEmail() : null;
        MailTestResultDto result = mailAdminService.sendTestEmail(recipient);
        platformAuditService.record(
            actor,
            "MAIL_TEST_SENT",
            "MAIL_CONFIG",
            "TEST_EMAIL",
            Map.of(
                "success", result.success(),
                "provider", result.provider().name(),
                "recipient", result.recipientEmail(),
                "effectiveRecipient", result.effectiveRecipientEmail()
            ),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(result);
    }

    @GetMapping("/catalog")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<List<MailTemplateCatalogEntryDto>> listCatalog() {
        return ResponseEntity.ok(mailAdminService.listCatalog());
    }

    @GetMapping("/templates")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<List<MailTemplateDto>> listTemplates() {
        return ResponseEntity.ok(mailAdminService.listTemplates());
    }

    @PutMapping("/templates/{code}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<MailTemplateDto> updateTemplate(
        @PathVariable String code,
        @RequestBody UpdateMailTemplateRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        UUID adminId = actor != null ? actor.adminId() : null;
        MailTemplateDto updated = mailAdminService.updateTemplate(code, request, adminId);
        platformAuditService.record(
            actor,
            "MAIL_TEMPLATE_UPDATED",
            "MAIL_TEMPLATE",
            updated.code(),
            Map.of("active", updated.active(), "name", updated.name()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/templates/{code}/reset")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<MailTemplateDto> resetTemplate(
        @PathVariable String code,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        UUID adminId = actor != null ? actor.adminId() : null;
        MailTemplateDto reset = mailAdminService.resetTemplate(code, adminId);
        platformAuditService.record(
            actor,
            "MAIL_TEMPLATE_RESET",
            "MAIL_TEMPLATE",
            reset.code(),
            Map.of("code", reset.code()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(reset);
    }

    @PostMapping("/templates/{code}/preview")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<MailTemplatePreviewResponse> previewTemplate(
        @PathVariable String code,
        @RequestBody(required = false) PreviewMailTemplateRequest request
    ) {
        return ResponseEntity.ok(mailAdminService.previewTemplate(code, request));
    }

    @PostMapping("/templates/{code}/test")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<MailTestResultDto> sendTemplateTestEmail(
        @PathVariable String code,
        @RequestBody SendTestEmailRequest request,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        String recipient = request != null ? request.recipientEmail() : null;
        MailTestResultDto result = mailAdminService.sendTemplateTestEmail(code, recipient);
        platformAuditService.record(
            actor,
            "MAIL_TEST_SENT",
            "MAIL_TEMPLATE",
            code,
            Map.of("success", result.success(), "recipient", result.recipientEmail()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(result);
    }

    @GetMapping("/messages")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<Page<MailMessageSummaryDto>> searchMessages(
        @RequestParam(required = false) MailMessageStatus status,
        @RequestParam(required = false) String templateCode,
        @RequestParam(required = false) String recipient,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(mailAdminService.searchMessages(status, templateCode, recipient, page, size));
    }

    @GetMapping("/messages/stats")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<MailQueueStatsDto> queueStats() {
        return ResponseEntity.ok(mailAdminService.getQueueStats());
    }

    @GetMapping("/messages/{id}")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'PLATFORM_OPERATOR')")
    ResponseEntity<MailMessageDetailDto> messageDetail(@PathVariable UUID id) {
        return ResponseEntity.ok(mailAdminService.getMessageDetail(id));
    }

    @PostMapping("/messages/{id}/retry")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<MailMessageDetailDto> retryMessage(
        @PathVariable UUID id,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        MailMessageDetailDto retried = mailAdminService.retryMessage(id);
        platformAuditService.record(
            actor,
            "MAIL_MESSAGE_RETRIED",
            "MAIL_MESSAGE",
            id.toString(),
            Map.of("status", retried.status().name()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(retried);
    }

    @PostMapping("/messages/{id}/cancel")
    @PreAuthorize("hasRole('SUPERADMIN')")
    ResponseEntity<MailMessageDetailDto> cancelMessage(
        @PathVariable UUID id,
        @AuthenticationPrincipal PlatformPrincipal actor,
        HttpServletRequest servletRequest
    ) {
        MailMessageDetailDto cancelled = mailAdminService.cancelMessage(id);
        platformAuditService.record(
            actor,
            "MAIL_MESSAGE_CANCELLED",
            "MAIL_MESSAGE",
            id.toString(),
            Map.of("status", cancelled.status().name()),
            PlatformAuditService.resolveClientIp(servletRequest)
        );
        return ResponseEntity.ok(cancelled);
    }
}

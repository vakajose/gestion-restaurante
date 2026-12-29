package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailProviderType;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;

/**
 * Adaptador SMTP agnóstico STARTTLS/Auth compatible con Brevo, SES, ZeptoMail, Resend y SMTP2GO.
 */
@Component
class SmtpMailProvider implements MailProviderStrategy {

    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 10_000;
    private static final int WRITE_TIMEOUT_MS = 10_000;

    @Override
    public MailProviderType supports() {
        return MailProviderType.SMTP;
    }

    @Override
    public DeliveryOutcome send(EffectiveConfig config, MailSendPayload payload) {
        if (config.smtpHost() == null || config.smtpHost().isBlank()) {
            return DeliveryOutcome.permanentError("SMTP_HOST_MISSING", "El host SMTP no está configurado.");
        }
        if (config.fromAddress() == null || config.fromAddress().isBlank()) {
            return DeliveryOutcome.permanentError("FROM_ADDRESS_MISSING", "La dirección remitente no está configurada.");
        }

        try {
            JavaMailSenderImpl sender = buildSender(config);
            MimeMessage mimeMessage = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());

            String safeFromAddress = stripLineBreaks(config.fromAddress());
            String safeFromName = stripLineBreaks(config.fromName());
            helper.setFrom(new InternetAddress(safeFromAddress, safeFromName, StandardCharsets.UTF_8.name()));
            helper.setTo(new InternetAddress(stripLineBreaks(payload.toEmail())));
            if (config.replyTo() != null && !config.replyTo().isBlank()) {
                helper.setReplyTo(new InternetAddress(stripLineBreaks(config.replyTo())));
            }
            helper.setSubject(stripLineBreaks(payload.subject()));
            String plainText = (payload.textBody() != null && !payload.textBody().isBlank())
                ? payload.textBody()
                : payload.subject();
            String html = (payload.htmlBody() != null && !payload.htmlBody().isBlank())
                ? payload.htmlBody()
                : plainText;
            helper.setText(plainText, html);

            sender.send(mimeMessage);
            String messageId = mimeMessage.getMessageID();
            if (messageId == null || messageId.isBlank()) {
                messageId = "<" + UUID.randomUUID() + "@tecton.work>";
            }
            return DeliveryOutcome.ok(messageId);
        } catch (MailParseException ex) {
            return DeliveryOutcome.permanentError("MAIL_PARSE_ERROR", sanitizeMessage(ex));
        } catch (MailAuthenticationException ex) {
            return DeliveryOutcome.transientError("SMTP_AUTH_FAILED", sanitizeMessage(ex));
        } catch (MailSendException ex) {
            String msg = sanitizeMessage(ex);
            if (isPermanentSmtpError(msg)) {
                return DeliveryOutcome.permanentError("SMTP_REJECTED", msg);
            }
            return DeliveryOutcome.transientError("SMTP_SEND_FAILED", msg);
        } catch (Exception ex) {
            String msg = sanitizeMessage(ex);
            if (isPermanentSmtpError(msg)) {
                return DeliveryOutcome.permanentError("SMTP_PERMANENT_ERROR", msg);
            }
            return DeliveryOutcome.transientError("SMTP_UNEXPECTED_ERROR", msg);
        }
    }

    protected JavaMailSenderImpl buildSender(EffectiveConfig config) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(config.smtpHost().trim());
        sender.setPort(config.smtpPort());
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        if (config.smtpUsername() != null && !config.smtpUsername().isBlank()) {
            sender.setUsername(config.smtpUsername().trim());
        }
        if (config.smtpPasswordPlain() != null && !config.smtpPasswordPlain().isBlank()) {
            sender.setPassword(config.smtpPasswordPlain());
        }

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", Boolean.toString(config.smtpAuth()));
        props.put("mail.smtp.starttls.enable", Boolean.toString(config.smtpStarttls()));
        props.put("mail.smtp.starttls.required", Boolean.toString(config.smtpStarttls()));
        props.put("mail.smtp.connectiontimeout", Integer.toString(CONNECT_TIMEOUT_MS));
        props.put("mail.smtp.timeout", Integer.toString(READ_TIMEOUT_MS));
        props.put("mail.smtp.writetimeout", Integer.toString(WRITE_TIMEOUT_MS));
        props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        return sender;
    }

    private static boolean isPermanentSmtpError(String msg) {
        if (msg == null) {
            return false;
        }
        String lower = msg.toLowerCase(Locale.ROOT);
        return lower.contains(" 550 ")
            || lower.contains(" 551 ")
            || lower.contains(" 552 ")
            || lower.contains(" 553 ")
            || lower.contains(" 554 ")
            || lower.contains("550-")
            || lower.contains("553-")
            || lower.contains("invalid address")
            || lower.contains("user unknown")
            || lower.contains("mailbox unavailable");
    }

    private static String stripLineBreaks(String raw) {
        return raw == null ? "" : raw.replace("\r", "").replace("\n", "").trim();
    }

    private static String sanitizeMessage(Throwable ex) {
        String msg = ex.getMessage();
        if (msg == null || msg.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        return msg.length() > 800 ? msg.substring(0, 800) : msg;
    }
}

package com.restaurant.app.core.mail.api;

public enum MailMessageStatus {
    QUEUED,
    SENDING,
    SENT,
    RETRY_SCHEDULED,
    FAILED,
    CANCELLED
}

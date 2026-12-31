package com.restaurant.app.core.common.exception;

/** Qué clase de problema ocurrió, sin decir cómo se responde. HTTP se asigna en GlobalExceptionHandler. */
public enum ErrorKind {
    NOT_FOUND,
    CONFLICT,
    RULE_VIOLATION,
    INVALID,
    FORBIDDEN,
    TOO_LARGE
}

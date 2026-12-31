package com.restaurant.app.core.common.exception;

import java.net.URI;
import java.util.Objects;

/**
 * Clase base de los errores de negocio. Es Java puro para que el dominio pueda lanzarla;
 * GlobalExceptionHandler la convierte en una respuesta ProblemDetail (RFC 7807).
 */
public abstract class DomainException extends RuntimeException {

    private final ErrorKind kind;
    private final String errorCode;
    private final URI typeUri;
    private final String title;

    protected DomainException(ErrorKind kind, String errorCode, String message, URI typeUri) {
        this(kind, errorCode, message, typeUri, null);
    }

    protected DomainException(ErrorKind kind, String errorCode, String message, URI typeUri, String title) {
        super(message);
        this.kind = Objects.requireNonNull(kind);
        this.errorCode = errorCode;
        this.typeUri = typeUri;
        this.title = title;
    }

    public ErrorKind getKind() {
        return kind;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public URI getTypeUri() {
        return typeUri;
    }

    public String getTitle() {
        return title;
    }
}

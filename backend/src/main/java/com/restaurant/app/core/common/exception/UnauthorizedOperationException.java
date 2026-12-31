package com.restaurant.app.core.common.exception;

import java.net.URI;

/**
 * Excepción lanzada cuando el usuario no cuenta con autorización o contexto para realizar la operación.
 */
public class UnauthorizedOperationException extends DomainException {

    private static final URI DEFAULT_TYPE = URI.create("https://restaurant.com/errors/forbidden");
    private static final String DEFAULT_ERROR_CODE = "FORBIDDEN_OPERATION";

    public UnauthorizedOperationException(String message) {
        super(ErrorKind.FORBIDDEN, DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }

    public UnauthorizedOperationException(String errorCode, String message) {
        super(ErrorKind.FORBIDDEN, errorCode != null ? errorCode : DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }
}

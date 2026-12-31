package com.restaurant.app.core.common.exception;

import java.net.URI;

/**
 * Excepción lanzada cuando los datos de entrada o parámetros de la petición son semánticamente inválidos.
 */
public class ValidationException extends DomainException {

    private static final URI DEFAULT_TYPE = URI.create("https://restaurant.com/errors/bad-request");
    private static final String DEFAULT_ERROR_CODE = "VALIDATION_ERROR";

    public ValidationException(String message) {
        super(ErrorKind.INVALID, DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }

    public ValidationException(String errorCode, String message) {
        super(ErrorKind.INVALID, errorCode != null ? errorCode : DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }
}

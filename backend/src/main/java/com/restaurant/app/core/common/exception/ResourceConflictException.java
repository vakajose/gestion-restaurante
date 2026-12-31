package com.restaurant.app.core.common.exception;

import java.net.URI;

/**
 * Excepción lanzada ante colisiones de unicidad o conflictos de estado en el recurso.
 */
public class ResourceConflictException extends DomainException {

    private static final URI DEFAULT_TYPE = URI.create("https://restaurant.com/errors/conflict");
    private static final String DEFAULT_ERROR_CODE = "RESOURCE_CONFLICT";

    public ResourceConflictException(String message) {
        super(ErrorKind.CONFLICT, DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }

    public ResourceConflictException(String errorCode, String message) {
        super(ErrorKind.CONFLICT, errorCode != null ? errorCode : DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }
}

package com.restaurant.app.core.common.exception;

import java.net.URI;

/**
 * Excepción lanzada cuando el tamaño de un archivo adjunto excede el límite permitido.
 */
public class PayloadTooLargeException extends DomainException {

    private static final URI DEFAULT_TYPE = URI.create("https://restaurant.com/errors/payload-too-large");
    private static final String DEFAULT_ERROR_CODE = "PAYLOAD_TOO_LARGE";

    public PayloadTooLargeException(String message) {
        super(ErrorKind.TOO_LARGE, DEFAULT_ERROR_CODE, message, DEFAULT_TYPE, "Archivo demasiado grande");
    }
}

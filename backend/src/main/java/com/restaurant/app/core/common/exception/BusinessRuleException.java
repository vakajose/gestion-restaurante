package com.restaurant.app.core.common.exception;

import java.net.URI;

/**
 * Excepción lanzada cuando una operación viola una regla de negocio o invariante del dominio.
 */
public class BusinessRuleException extends DomainException {

    private static final URI DEFAULT_TYPE = URI.create("https://restaurant.com/errors/business-rule-violation");
    private static final String DEFAULT_ERROR_CODE = "BUSINESS_RULE_VIOLATION";

    public BusinessRuleException(String message) {
        super(ErrorKind.RULE_VIOLATION, DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }

    public BusinessRuleException(String errorCode, String message) {
        super(ErrorKind.RULE_VIOLATION, errorCode != null ? errorCode : DEFAULT_ERROR_CODE, message, DEFAULT_TYPE);
    }
}

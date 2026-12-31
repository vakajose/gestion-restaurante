package com.restaurant.app.core.common;

import com.restaurant.app.core.common.exception.DomainException;
import com.restaurant.app.core.common.exception.ErrorKind;
import com.restaurant.app.core.security.TenantContextHolder;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ProblemDetail> handleDomainException(DomainException ex, HttpServletRequest request) {
        log.warn("Regla de negocio/Validación en [{}] ({}): {}",
            request.getRequestURI(), ex.getErrorCode(), ex.getMessage());

        HttpStatus status = statusOf(ex.getKind());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());

        problem.setTitle(ex.getTitle() != null ? ex.getTitle() : defaultTitleOf(ex.getKind()));
        problem.setType(ex.getTypeUri() != null ? ex.getTypeUri() : URI.create("https://restaurant.com/errors/domain"));
        problem.setInstance(URI.create(request.getRequestURI()));

        attachMetadata(problem, ex.getErrorCode());
        return ResponseEntity.status(status).body(problem);
    }

    /** Único punto donde un error de negocio se convierte en un código HTTP. */
    private static HttpStatus statusOf(ErrorKind kind) {
        return switch (kind) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case RULE_VIOLATION -> HttpStatus.UNPROCESSABLE_ENTITY;
            case INVALID -> HttpStatus.BAD_REQUEST;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case TOO_LARGE -> HttpStatus.PAYLOAD_TOO_LARGE;
        };
    }

    private static String defaultTitleOf(ErrorKind kind) {
        return switch (kind) {
            case NOT_FOUND -> "Recurso no encontrado";
            case CONFLICT -> "Conflicto de recurso";
            case RULE_VIOLATION -> "Regla de negocio no procesable";
            case INVALID -> "Solicitud inválida";
            case FORBIDDEN -> "Operación no autorizada";
            case TOO_LARGE -> "Contenido demasiado grande";
        };
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest request) {
        log.warn("Solicitud inválida (IllegalArgument) en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Solicitud inválida");
        problem.setType(URI.create("https://restaurant.com/errors/bad-request"));
        problem.setInstance(URI.create(request.getRequestURI()));

        attachMetadata(problem, "BAD_REQUEST");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ProblemDetail> handleIllegalState(IllegalStateException ex, HttpServletRequest request) {
        log.warn("Conflicto de estado (IllegalState) en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflicto de estado");
        problem.setType(URI.create("https://restaurant.com/errors/conflict"));
        problem.setInstance(URI.create(request.getRequestURI()));

        attachMetadata(problem, "CONFLICT");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleBadCredentials(BadCredentialsException ex, HttpServletRequest request) {
        log.warn("Autenticación fallida en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Autenticación fallida");
        problem.setType(URI.create("https://restaurant.com/errors/unauthorized"));
        problem.setInstance(URI.create(request.getRequestURI()));

        attachMetadata(problem, "AUTHENTICATION_FAILED");
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Acceso denegado en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Acceso denegado");
        problem.setType(URI.create("https://restaurant.com/errors/forbidden"));
        problem.setInstance(URI.create(request.getRequestURI()));

        attachMetadata(problem, "ACCESS_DENIED");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> invalidParams = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            invalidParams.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        String detail = invalidParams.isEmpty()
            ? "Error de validación en la solicitud"
            : "Uno o más campos presentan inconsistencias: " + invalidParams;

        log.warn("Error de validación en [{}] ({} campos inválidos): {}",
            request.getRequestURI(), invalidParams.size(), invalidParams);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setTitle("Error de validación");
        problem.setType(URI.create("https://restaurant.com/errors/validation"));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("invalidParams", invalidParams);

        attachMetadata(problem, "VALIDATION_ERROR");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("Recurso no encontrado en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.NOT_FOUND,
            "El recurso solicitado no existe"
        );
        problem.setTitle("Recurso no encontrado");
        problem.setType(URI.create("https://restaurant.com/errors/not-found"));
        problem.setInstance(safeInstanceUri(request.getRequestURI()));

        attachMetadata(problem, "RESOURCE_NOT_FOUND");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
        HttpRequestMethodNotSupportedException ex,
        HttpServletRequest request
    ) {
        log.warn("Método HTTP no permitido en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.METHOD_NOT_ALLOWED,
            "El método HTTP utilizado no está soportado para este recurso"
        );
        problem.setTitle("Método no permitido");
        problem.setType(URI.create("https://restaurant.com/errors/method-not-allowed"));
        problem.setInstance(safeInstanceUri(request.getRequestURI()));

        attachMetadata(problem, "METHOD_NOT_ALLOWED");
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(problem);
    }

    @ExceptionHandler({
        ObjectOptimisticLockingFailureException.class,
        OptimisticLockingFailureException.class,
        OptimisticLockException.class
    })
    public ResponseEntity<ProblemDetail> handleOptimisticLocking(Exception ex, HttpServletRequest request) {
        log.warn("Conflicto de concurrencia optimista en [{}]: {}", request.getRequestURI(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.CONFLICT,
            "El registro fue modificado concurrentemente por otro usuario o terminal. Recarga los datos e intenta nuevamente."
        );
        problem.setTitle("Conflicto de concurrencia");
        problem.setType(URI.create("https://restaurant.com/errors/concurrent-modification"));
        problem.setInstance(safeInstanceUri(request.getRequestURI()));

        attachMetadata(problem, "CONCURRENT_MODIFICATION");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnhandled(Exception ex, HttpServletRequest request) {
        Throwable rootCause = org.springframework.core.NestedExceptionUtils.getMostSpecificCause(ex);
        if (rootCause instanceof OptimisticLockingFailureException || rootCause instanceof OptimisticLockException) {
            return handleOptimisticLocking((Exception) rootCause, request);
        }
        if (rootCause instanceof DomainException domainEx) {
            return handleDomainException(domainEx, request);
        }
        if (rootCause instanceof AccessDeniedException accessEx) {
            return handleAccessDenied(accessEx, request);
        }
        if (rootCause instanceof BadCredentialsException credsEx) {
            return handleBadCredentials(credsEx, request);
        }
        if (rootCause instanceof IllegalArgumentException illegalArg) {
            return handleIllegalArgument(illegalArg, request);
        }
        if (rootCause instanceof IllegalStateException illegalState) {
            return handleIllegalState(illegalState, request);
        }
        if (rootCause instanceof NoResourceFoundException notFoundEx) {
            return handleNoResourceFound(notFoundEx, request);
        }
        if (rootCause instanceof HttpRequestMethodNotSupportedException methodEx) {
            return handleMethodNotSupported(methodEx, request);
        }

        log.error("Excepción no controlada en [{}]: ", request.getRequestURI(), ex);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Ha ocurrido un error interno inesperado en el servidor"
        );
        problem.setTitle("Error interno del servidor");
        problem.setType(URI.create("https://restaurant.com/errors/internal-error"));
        problem.setInstance(safeInstanceUri(request.getRequestURI()));

        attachMetadata(problem, "INTERNAL_SERVER_ERROR");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    private URI safeInstanceUri(String requestUri) {
        if (requestUri == null || requestUri.isBlank()) {
            return URI.create("/");
        }
        try {
            return URI.create(requestUri);
        } catch (IllegalArgumentException ex) {
            return URI.create("/");
        }
    }

    private void attachMetadata(ProblemDetail problem, String errorCode) {
        problem.setProperty("errorCode", errorCode);
        problem.setProperty("timestamp", Instant.now().toString());

        UUID tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null) {
            problem.setProperty("tenantId", tenantId.toString());
        }
    }
}

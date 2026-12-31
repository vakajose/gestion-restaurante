package com.restaurant.app.core.common;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.DomainException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.core.common.exception.InsufficientStockException;
import com.restaurant.app.core.common.exception.ItemSoldOutException;
import com.restaurant.app.core.common.exception.PayloadTooLargeException;
import com.restaurant.app.core.common.exception.ResourceConflictException;
import com.restaurant.app.core.common.exception.ShiftRequiredException;
import com.restaurant.app.core.common.exception.UnauthorizedOperationException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.entitlements.api.EntitlementBlockedException;
import com.restaurant.app.core.security.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler exceptionHandler;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("POST", "/api/v1/orders");
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    static Stream<Arguments> domainExceptions() {
        return Stream.of(
            arguments(new EntityNotFoundException("x"), 404, "Recurso no encontrado"),
            arguments(new ResourceConflictException("x"), 409, "Conflicto de recurso"),
            arguments(new ShiftRequiredException("x"), 409, "Turno de Caja Requerido"),
            arguments(new InsufficientStockException("x"), 409, "Stock Insuficiente en Almacén"),
            arguments(new ItemSoldOutException("x"), 409, "Ítem Agotado o Cupo Insuficiente"),
            arguments(new BusinessRuleException("x"), 422, "Regla de negocio no procesable"),
            arguments(new ValidationException("x"), 400, "Solicitud inválida"),
            arguments(new UnauthorizedOperationException("x"), 403, "Operación no autorizada"),
            arguments(EntitlementBlockedException.totalSuspension("x"), 403, "Empresa suspendida"),
            arguments(new PayloadTooLargeException("x"), 413, "Archivo demasiado grande")
        );
    }

    @ParameterizedTest
    @MethodSource("domainExceptions")
    void shouldTranslateEachDomainExceptionToItsHttpStatus(DomainException ex, int status, String title) {
        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(response.getBody().getStatus()).isEqualTo(status);
        assertThat(response.getBody().getTitle()).isEqualTo(title);
    }

    @Test
    void shouldHandleEntityNotFoundExceptionAs404ProblemDetail() {
        UUID id = UUID.randomUUID();
        EntityNotFoundException ex = new EntityNotFoundException("Sucursal", id);

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Recurso no encontrado");
        assertThat(response.getBody().getStatus()).isEqualTo(404);
        assertThat(response.getBody().getDetail()).contains("Sucursal no encontrado con identificador: " + id);
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "RESOURCE_NOT_FOUND");
        assertThat(response.getBody().getProperties()).containsKey("timestamp");
    }

    @Test
    void shouldHandleResourceConflictExceptionAs409ProblemDetail() {
        ResourceConflictException ex = new ResourceConflictException("El código ya se encuentra en uso");

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Conflicto de recurso");
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getDetail()).isEqualTo("El código ya se encuentra en uso");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "RESOURCE_CONFLICT");
    }

    @Test
    void shouldHandleShiftRequiredExceptionAs409ProblemDetail() {
        ShiftRequiredException ex = new ShiftRequiredException();

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Turno de Caja Requerido");
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getDetail()).isEqualTo("No es posible registrar ventas: la caja de la sucursal se encuentra cerrada.");
        assertThat(response.getBody().getType().toString()).isEqualTo("https://api.restaurant.com/errors/shift-required");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "SHIFT_REQUIRED_ERROR");
    }

    @Test
    void shouldHandleBusinessRuleExceptionAs422ProblemDetail() {
        BusinessRuleException ex = new BusinessRuleException("El turno de caja ya se encuentra cerrado");

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Regla de negocio no procesable");
        assertThat(response.getBody().getStatus()).isEqualTo(422);
        assertThat(response.getBody().getDetail()).isEqualTo("El turno de caja ya se encuentra cerrado");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "BUSINESS_RULE_VIOLATION");
    }

    @Test
    void shouldHandleValidationExceptionAs400ProblemDetail() {
        ValidationException ex = new ValidationException("El branchId es obligatorio");

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Solicitud inválida");
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getDetail()).isEqualTo("El branchId es obligatorio");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "VALIDATION_ERROR");
    }

    @Test
    void shouldHandleUnauthorizedOperationExceptionAs403ProblemDetail() {
        UnauthorizedOperationException ex = new UnauthorizedOperationException("No autorizado para acceder a esta sucursal");

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Operación no autorizada");
        assertThat(response.getBody().getStatus()).isEqualTo(403);
        assertThat(response.getBody().getDetail()).isEqualTo("No autorizado para acceder a esta sucursal");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "FORBIDDEN_OPERATION");
    }

    @Test
    void shouldIncludeTenantIdInProblemPropertiesWhenPresent() {
        UUID tenantId = UUID.randomUUID();
        TenantContextHolder.set(new com.restaurant.app.core.security.TenantContext(
            tenantId, UUID.randomUUID(), UUID.randomUUID(), "admin", "ADMIN_TENANT"
        ));

        EntityNotFoundException ex = new EntityNotFoundException("Plato no existe");
        ResponseEntity<ProblemDetail> response = exceptionHandler.handleDomainException(ex, request);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProperties()).containsEntry("tenantId", tenantId.toString());
    }

    @Test
    void shouldUnwrapDomainExceptionWhenCaughtInHandleUnhandled() {
        BusinessRuleException root = new BusinessRuleException("Stock insuficiente para el insumo");
        RuntimeException wrapped = new RuntimeException("Transaction error", root);

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleUnhandled(wrapped, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Regla de negocio no procesable");
        assertThat(response.getBody().getDetail()).isEqualTo("Stock insuficiente para el insumo");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "BUSINESS_RULE_VIOLATION");
    }

    @Test
    void shouldHandleUnexpectedExceptionAs500ProblemDetail() {
        NullPointerException ex = new NullPointerException("Null pointer reference");

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleUnhandled(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Error interno del servidor");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "INTERNAL_SERVER_ERROR");
    }

    @Test
    void shouldHandleNoResourceFoundExceptionAs404ProblemDetail() {
        MockHttpServletRequest getRequest = new MockHttpServletRequest("GET", "/uploads/dishes/.env");
        NoResourceFoundException ex = new NoResourceFoundException(
            HttpMethod.GET,
            "/var/www/app/uploads/dishes/.env",
            "/uploads/dishes/.env"
        );

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleNoResourceFound(ex, getRequest);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(404);
        assertThat(response.getBody().getTitle()).isEqualTo("Recurso no encontrado");
        assertThat(response.getBody().getDetail()).isEqualTo("El recurso solicitado no existe");
        assertThat(response.getBody().getDetail()).doesNotContain("/var/www/app");
        assertThat(response.getBody().getDetail()).doesNotContain("NoResourceFoundException");
        assertThat(response.getBody().getType().toString()).isEqualTo("https://restaurant.com/errors/not-found");
        assertThat(response.getBody().getInstance().toString()).isEqualTo("/uploads/dishes/.env");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "RESOURCE_NOT_FOUND");
        assertThat(response.getBody().getProperties()).containsKey("timestamp");
    }

    @Test
    void shouldHandleMethodNotSupportedExceptionAs405ProblemDetail() {
        MockHttpServletRequest deleteRequest = new MockHttpServletRequest("DELETE", "/api/v1/public/menu");
        HttpRequestMethodNotSupportedException ex =
            new HttpRequestMethodNotSupportedException("DELETE", List.of("GET", "HEAD"));

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleMethodNotSupported(ex, deleteRequest);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(405);
        assertThat(response.getBody().getTitle()).isEqualTo("Método no permitido");
        assertThat(response.getBody().getDetail())
            .isEqualTo("El método HTTP utilizado no está soportado para este recurso");
        assertThat(response.getBody().getDetail()).doesNotContain("HttpRequestMethodNotSupportedException");
        assertThat(response.getBody().getDetail()).doesNotContain("at com.");
        assertThat(response.getBody().getType().toString()).isEqualTo("https://restaurant.com/errors/method-not-allowed");
        assertThat(response.getBody().getInstance().toString()).isEqualTo("/api/v1/public/menu");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "METHOD_NOT_ALLOWED");
        assertThat(response.getBody().getProperties()).containsKey("timestamp");
    }

    @Test
    void shouldHandleOptimisticLockingFailureAs409ConflictProblemDetail() {
        ObjectOptimisticLockingFailureException ex =
            new ObjectOptimisticLockingFailureException("Order", UUID.randomUUID());

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleOptimisticLocking(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
        assertThat(response.getBody().getTitle()).isEqualTo("Conflicto de concurrencia");
        assertThat(response.getBody().getType().toString()).isEqualTo("https://restaurant.com/errors/concurrent-modification");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "CONCURRENT_MODIFICATION");
    }

    @Test
    void shouldUnwrapWrappedOptimisticLockingExceptionInHandleUnhandled() {
        RuntimeException wrapped = new RuntimeException(
            "Commit failed",
            new OptimisticLockingFailureException("Row was updated or deleted by another transaction")
        );

        ResponseEntity<ProblemDetail> response = exceptionHandler.handleUnhandled(wrapped, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "CONCURRENT_MODIFICATION");
    }
}

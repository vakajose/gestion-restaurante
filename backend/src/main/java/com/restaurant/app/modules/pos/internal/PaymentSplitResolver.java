package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.pos.api.CreateOrderPaymentRequest;
import com.restaurant.app.modules.pos.api.OrderPaymentDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PaymentSplitResolver {

    static final Set<String> CANONICAL_METHODS = Set.of("CASH", "QR", "CARD", "TRANSFER");

    record ResolvedPayment(
        boolean paid,
        String summaryMethod,
        List<OrderPaymentDto> payments,
        BigDecimal changeAmount
    ) {}

    private PaymentSplitResolver() {
    }

    static Set<String> parseEnabledMethods(String csv) {
        Set<String> enabled = new LinkedHashSet<>();
        if (csv != null && !csv.isBlank()) {
            for (String token : csv.split(",")) {
                String normalized = token.trim().toUpperCase();
                if (CANONICAL_METHODS.contains(normalized)) {
                    enabled.add(normalized);
                }
            }
        }
        return enabled.isEmpty() ? CANONICAL_METHODS : Set.copyOf(enabled);
    }

    static ResolvedPayment resolve(
        String rawPaymentMethod,
        List<CreateOrderPaymentRequest> rawPayments,
        BigDecimal totalAmount,
        Set<String> enabledMethods,
        boolean mixedPaymentEnabled
    ) {
        BigDecimal safeTotal = (totalAmount != null ? totalAmount : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        Set<String> allowed = (enabledMethods != null && !enabledMethods.isEmpty()) ? enabledMethods : CANONICAL_METHODS;

        List<CreateOrderPaymentRequest> splitRequests = rawPayments != null ? rawPayments : List.of();
        String trimmedMethod = rawPaymentMethod != null ? rawPaymentMethod.trim().toUpperCase() : null;

        if (splitRequests.isEmpty()) {
            if (trimmedMethod == null || trimmedMethod.isBlank()) {
                return new ResolvedPayment(false, null, List.of(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            }
            if ("MIXED".equals(trimmedMethod)) {
                throw new ValidationException("El pago mixto requiere al menos dos métodos de pago con sus montos");
            }
            assertValidAndEnabledMethod(trimmedMethod, allowed);
            List<OrderPaymentDto> single = safeTotal.compareTo(BigDecimal.ZERO) > 0
                ? List.of(new OrderPaymentDto(trimmedMethod, safeTotal))
                : List.of();
            return new ResolvedPayment(true, trimmedMethod, single, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }

        Map<String, BigDecimal> consolidated = new LinkedHashMap<>();
        for (CreateOrderPaymentRequest line : splitRequests) {
            if (line == null || line.paymentMethod() == null || line.paymentMethod().isBlank()) {
                throw new ValidationException("Cada línea de pago debe indicar un método de pago válido");
            }
            if (line.amount() == null || line.amount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ValidationException("Cada línea de pago debe tener un monto mayor a 0");
            }
            String method = line.paymentMethod().trim().toUpperCase();
            assertValidAndEnabledMethod(method, allowed);
            BigDecimal amount = line.amount().setScale(2, RoundingMode.HALF_UP);
            consolidated.merge(method, amount, BigDecimal::add);
        }

        if (consolidated.size() > 1 && !mixedPaymentEnabled) {
            throw new BusinessRuleException("El pago mixto está deshabilitado para esta sucursal");
        }

        BigDecimal sumTendered = consolidated.values().stream()
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

        if (sumTendered.compareTo(safeTotal) < 0) {
            throw new ValidationException("Monto de pago insuficiente. Recibido: " + sumTendered + ", Total: " + safeTotal);
        }

        BigDecimal changeAmount = sumTendered.subtract(safeTotal).setScale(2, RoundingMode.HALF_UP);
        if (changeAmount.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal cashTendered = consolidated.getOrDefault("CASH", BigDecimal.ZERO);
            if (cashTendered.compareTo(changeAmount) <= 0) {
                throw new ValidationException("El vuelto solo puede originarse por un monto en Efectivo (CASH) superior al saldo");
            }
            consolidated.put("CASH", cashTendered.subtract(changeAmount).setScale(2, RoundingMode.HALF_UP));
        }

        List<OrderPaymentDto> appliedPayments = new ArrayList<>(consolidated.size());
        for (Map.Entry<String, BigDecimal> entry : consolidated.entrySet()) {
            if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) {
                appliedPayments.add(new OrderPaymentDto(entry.getKey(), entry.getValue()));
            }
        }

        if (appliedPayments.size() == 1) {
            String singleMethod = appliedPayments.getFirst().paymentMethod();
            return new ResolvedPayment(true, singleMethod, List.copyOf(appliedPayments), changeAmount);
        }
        return new ResolvedPayment(true, "MIXED", List.copyOf(appliedPayments), changeAmount);
    }

    private static void assertValidAndEnabledMethod(String method, Set<String> enabledMethods) {
        if (!CANONICAL_METHODS.contains(method)) {
            throw new ValidationException("Método de pago inválido: " + method + ". Valores permitidos: " + CANONICAL_METHODS);
        }
        if (!enabledMethods.contains(method)) {
            throw new BusinessRuleException("El método de pago '" + method + "' no está habilitado para esta sucursal");
        }
    }
}

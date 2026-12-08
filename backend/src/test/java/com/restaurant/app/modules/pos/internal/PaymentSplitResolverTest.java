package com.restaurant.app.modules.pos.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.pos.api.CreateOrderPaymentRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentSplitResolverTest {

    private static final Set<String> ALL_ENABLED = Set.of("CASH", "QR", "CARD", "TRANSFER");

    @Test
    @DisplayName("Orden sin método ni pagos queda en estado WAITING sin líneas de pago")
    void unresolvedWhenNoPaymentProvided() {
        PaymentSplitResolver.ResolvedPayment result = PaymentSplitResolver.resolve(
            null,
            List.of(),
            new BigDecimal("100.00"),
            ALL_ENABLED,
            true
        );

        assertThat(result.paid()).isFalse();
        assertThat(result.summaryMethod()).isNull();
        assertThat(result.payments()).isEmpty();
        assertThat(result.changeAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Pago simple con método habilitado genera 1 línea exacta y resumen igual al método")
    void resolvesSingleEnabledPaymentMethod() {
        PaymentSplitResolver.ResolvedPayment result = PaymentSplitResolver.resolve(
            "qr",
            List.of(),
            new BigDecimal("85.50"),
            ALL_ENABLED,
            false
        );

        assertThat(result.paid()).isTrue();
        assertThat(result.summaryMethod()).isEqualTo("QR");
        assertThat(result.payments()).hasSize(1);
        assertThat(result.payments().getFirst().paymentMethod()).isEqualTo("QR");
        assertThat(result.payments().getFirst().amount()).isEqualByComparingTo("85.50");
        assertThat(result.changeAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Pago simple con método deshabilitado en sucursal lanza BusinessRuleException")
    void rejectsSingleDisabledPaymentMethod() {
        assertThatThrownBy(() -> PaymentSplitResolver.resolve(
            "CARD",
            List.of(),
            new BigDecimal("50.00"),
            Set.of("CASH", "QR"),
            true
        )).isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("CARD");
    }

    @Test
    @DisplayName("Pago mixto válido (CASH + QR) genera resumen MIXED y consolida líneas duplicadas")
    void resolvesValidMixedPaymentAndConsolidatesDuplicates() {
        PaymentSplitResolver.ResolvedPayment result = PaymentSplitResolver.resolve(
            "MIXED",
            List.of(
                new CreateOrderPaymentRequest("CASH", new BigDecimal("20.00")),
                new CreateOrderPaymentRequest("QR", new BigDecimal("60.00")),
                new CreateOrderPaymentRequest("cash", new BigDecimal("20.00"))
            ),
            new BigDecimal("100.00"),
            ALL_ENABLED,
            true
        );

        assertThat(result.paid()).isTrue();
        assertThat(result.summaryMethod()).isEqualTo("MIXED");
        assertThat(result.payments()).hasSize(2);
        assertThat(result.payments().get(0).paymentMethod()).isEqualTo("CASH");
        assertThat(result.payments().get(0).amount()).isEqualByComparingTo("40.00");
        assertThat(result.payments().get(1).paymentMethod()).isEqualTo("QR");
        assertThat(result.payments().get(1).amount()).isEqualByComparingTo("60.00");
        assertThat(result.changeAmount()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("Pago mixto con vuelto sobre CASH registra montos netos aplicados y cambio")
    void resolvesMixedPaymentWithCashChange() {
        PaymentSplitResolver.ResolvedPayment result = PaymentSplitResolver.resolve(
            "MIXED",
            List.of(
                new CreateOrderPaymentRequest("QR", new BigDecimal("60.00")),
                new CreateOrderPaymentRequest("CASH", new BigDecimal("50.00"))
            ),
            new BigDecimal("100.00"),
            ALL_ENABLED,
            true
        );

        assertThat(result.paid()).isTrue();
        assertThat(result.summaryMethod()).isEqualTo("MIXED");
        assertThat(result.changeAmount()).isEqualByComparingTo("10.00");
        assertThat(result.payments()).hasSize(2);
        assertThat(result.payments().get(0).paymentMethod()).isEqualTo("QR");
        assertThat(result.payments().get(0).amount()).isEqualByComparingTo("60.00");
        assertThat(result.payments().get(1).paymentMethod()).isEqualTo("CASH");
        assertThat(result.payments().get(1).amount()).isEqualByComparingTo("40.00");
    }

    @Test
    @DisplayName("Pago mixto falla si pos.mixed_payment_enabled es false o si algún método no está habilitado")
    void rejectsMixedPaymentWhenDisabledOrContainsDisabledMethod() {
        List<CreateOrderPaymentRequest> split = List.of(
            new CreateOrderPaymentRequest("CASH", new BigDecimal("40.00")),
            new CreateOrderPaymentRequest("QR", new BigDecimal("60.00"))
        );

        assertThatThrownBy(() -> PaymentSplitResolver.resolve(
            "MIXED",
            split,
            new BigDecimal("100.00"),
            ALL_ENABLED,
            false
        )).isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("mixto");

        assertThatThrownBy(() -> PaymentSplitResolver.resolve(
            "MIXED",
            split,
            new BigDecimal("100.00"),
            Set.of("CASH", "CARD"),
            true
        )).isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("QR");
    }

    @Test
    @DisplayName("Pago mixto rechaza suma insuficiente o excedente sin efectivo suficiente para vuelto")
    void rejectsInsufficientOrNonCashOverpayment() {
        assertThatThrownBy(() -> PaymentSplitResolver.resolve(
            "MIXED",
            List.of(
                new CreateOrderPaymentRequest("CASH", new BigDecimal("30.00")),
                new CreateOrderPaymentRequest("QR", new BigDecimal("60.00"))
            ),
            new BigDecimal("100.00"),
            ALL_ENABLED,
            true
        )).isInstanceOf(ValidationException.class)
            .hasMessageContaining("insuficiente");

        assertThatThrownBy(() -> PaymentSplitResolver.resolve(
            "MIXED",
            List.of(
                new CreateOrderPaymentRequest("QR", new BigDecimal("60.00")),
                new CreateOrderPaymentRequest("CARD", new BigDecimal("50.00"))
            ),
            new BigDecimal("100.00"),
            ALL_ENABLED,
            true
        )).isInstanceOf(ValidationException.class);

        assertThatThrownBy(() -> PaymentSplitResolver.resolve(
            "MIXED",
            List.of(
                new CreateOrderPaymentRequest("QR", new BigDecimal("100.00")),
                new CreateOrderPaymentRequest("CASH", new BigDecimal("20.00"))
            ),
            new BigDecimal("100.00"),
            ALL_ENABLED,
            true
        )).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Si payments[] trae un solo método repetido se consolida como pago simple sin requerir flag mixto")
    void consolidatesSingleMethodArrayIntoSimplePayment() {
        PaymentSplitResolver.ResolvedPayment result = PaymentSplitResolver.resolve(
            null,
            List.of(
                new CreateOrderPaymentRequest("CASH", new BigDecimal("20.00")),
                new CreateOrderPaymentRequest("CASH", new BigDecimal("30.00"))
            ),
            new BigDecimal("50.00"),
            ALL_ENABLED,
            false
        );

        assertThat(result.summaryMethod()).isEqualTo("CASH");
        assertThat(result.payments()).hasSize(1);
        assertThat(result.payments().getFirst().amount()).isEqualByComparingTo("50.00");
    }
}

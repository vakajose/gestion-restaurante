package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.reporting.api.TcpPrintRequest;
import com.restaurant.app.modules.reporting.api.TcpPrintResultDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TcpPrinterClientServiceTest {

    private static final String SAMPLE_BASE64 = Base64.getEncoder()
        .encodeToString("\u001B@Ticket Prueba\n\u001DV\u0042\u0000".getBytes(StandardCharsets.US_ASCII));

    private TcpPrinterClientService createService(boolean tcpEnabled, InetAddress[] capturedAddr, int[] capturedPort) {
        ConfigurationPublicApi configApi = mock(ConfigurationPublicApi.class);
        when(configApi.getBoolean(
            org.mockito.ArgumentMatchers.eq(SystemParameter.REPORTING_TCP_PRINTING_ENABLED),
            org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.any()
        )).thenReturn(tcpEnabled);

        @SuppressWarnings("unchecked")
        ObjectProvider<ConfigurationPublicApi> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(configApi);

        return new TcpPrinterClientService(provider) {
            @Override
            void sendRawBytes(InetAddress address, int port, byte[] payload) {
                if (capturedAddr != null) {
                    capturedAddr[0] = address;
                }
                if (capturedPort != null) {
                    capturedPort[0] = port;
                }
            }
        };
    }

    @Test
    void shouldRejectWhenTcpPrintingParameterIsDisabled() {
        TcpPrinterClientService service = createService(false, null, null);
        TcpPrintRequest req = new TcpPrintRequest("192.168.1.50", 9100, SAMPLE_BASE64, UUID.randomUUID());

        assertThatThrownBy(() -> service.dispatch(UUID.randomUUID(), UUID.randomUUID(), req))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("reporting.tcp_printing_enabled");
    }

    @Test
    void shouldBlockCloudMetadataAndPublicIpsAntiSsrf() {
        TcpPrinterClientService service = createService(true, null, null);
        UUID tenantId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();

        // Cloud metadata SSRF target
        assertThatThrownBy(() -> service.dispatch(
            tenantId, branchId, new TcpPrintRequest("169.254.169.254", 9100, SAMPLE_BASE64, branchId)
        ))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("política de seguridad");

        // Public IP SSRF target
        assertThatThrownBy(() -> service.dispatch(
            tenantId, branchId, new TcpPrintRequest("8.8.8.8", 9100, SAMPLE_BASE64, branchId)
        ))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("política de seguridad");

        // Arbitrary non-printer port (SSH/HTTP)
        assertThatThrownBy(() -> service.dispatch(
            tenantId, branchId, new TcpPrintRequest("192.168.1.50", 22, SAMPLE_BASE64, branchId)
        ))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("Puerto");
    }

    @Test
    void shouldDispatchToPrivateLanPrinterAddressOnPort9100() {
        InetAddress[] capturedAddr = new InetAddress[1];
        int[] capturedPort = new int[1];
        TcpPrinterClientService service = createService(true, capturedAddr, capturedPort);

        TcpPrintResultDto res = service.dispatch(
            UUID.randomUUID(),
            UUID.randomUUID(),
            new TcpPrintRequest("192.168.1.50", 9100, SAMPLE_BASE64, null)
        );

        assertThat(res.dispatched()).isTrue();
        assertThat(res.host()).isEqualTo("192.168.1.50");
        assertThat(res.port()).isEqualTo(9100);
        assertThat(res.bytesSent()).isGreaterThan(5);
        assertThat(capturedAddr[0].getHostAddress()).isEqualTo("192.168.1.50");
        assertThat(capturedPort[0]).isEqualTo(9100);
    }
}

package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.configuration.api.ConfigurationPublicApi;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import com.restaurant.app.modules.reporting.api.TcpPrintRequest;
import com.restaurant.app.modules.reporting.api.TcpPrintResultDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.Base64;
import java.util.UUID;

/**
 * Cliente seguro para impresion termica directa RAW ESC/POS sobre LAN/TCP.
 * Protege estrictamente contra ataques SSRF (bloquea IPs publicas, metadatos cloud y puertos arbitrarios).
 */
@Service
class TcpPrinterClientService {

    private static final Logger log = LoggerFactory.getLogger(TcpPrinterClientService.class);
    private static final int DEFAULT_PORT = 9100;
    private static final int MIN_PRINTER_PORT = 9100;
    private static final int MAX_PRINTER_PORT = 9109;
    private static final int MAX_PAYLOAD_BYTES = 65536;
    private static final int SOCKET_TIMEOUT_MS = 3000;

    private final ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider;

    @Autowired
    TcpPrinterClientService(ObjectProvider<ConfigurationPublicApi> configurationPublicApiProvider) {
        this.configurationPublicApiProvider = configurationPublicApiProvider;
    }

    public TcpPrintResultDto dispatch(UUID tenantId, UUID branchId, TcpPrintRequest request) {
        if (request == null || request.host() == null || request.host().isBlank()) {
            throw new ValidationException("La dirección IP o host de la impresora es obligatoria.");
        }

        ConfigurationPublicApi configApi = configurationPublicApiProvider != null
            ? configurationPublicApiProvider.getIfAvailable()
            : null;
        boolean tcpEnabled = configApi != null && configApi.getBoolean(
            SystemParameter.REPORTING_TCP_PRINTING_ENABLED,
            branchId,
            tenantId
        );
        if (!tcpEnabled) {
            throw new BusinessRuleException(
                "La impresión TCP directa está deshabilitada. Habilita el parámetro 'reporting.tcp_printing_enabled' en Configuración."
            );
        }

        int port = request.port() != null ? request.port() : DEFAULT_PORT;
        if (port < MIN_PRINTER_PORT || port > MAX_PRINTER_PORT) {
            throw new ValidationException(
                "Puerto de impresora térmico inválido (" + port + "). Solo se permiten puertos RAW ESC/POS entre " +
                MIN_PRINTER_PORT + " y " + MAX_PRINTER_PORT + "."
            );
        }

        byte[] payload = decodeAndValidatePayload(request.payloadBase64());
        InetAddress targetAddress = resolveAndValidatePrivatePrinterAddress(request.host().trim());

        try {
            sendRawBytes(targetAddress, port, payload);
            log.info("Ticket ESC/POS enviado por TCP a {}:{} ({} bytes, tenant={})",
                targetAddress.getHostAddress(), port, payload.length, tenantId);
            return new TcpPrintResultDto(
                true,
                targetAddress.getHostAddress(),
                port,
                payload.length,
                "Impresión enviada correctamente a la impresora térmica de red."
            );
        } catch (IOException ex) {
            log.warn("Fallo de conexión con impresora térmica {}:{} -> {}",
                targetAddress.getHostAddress(), port, ex.getMessage());
            throw new BusinessRuleException(
                "No se pudo conectar con la impresora térmica en " + targetAddress.getHostAddress() + ":" + port +
                ". Verifica que esté encendida y en la misma red local."
            );
        }
    }

    InetAddress resolveAndValidatePrivatePrinterAddress(String rawHost) {
        if (rawHost.contains("://") || rawHost.contains("/") || rawHost.contains("@") || rawHost.contains(" ")) {
            throw new ValidationException("Formato de host de impresora inválido.");
        }

        InetAddress address;
        try {
            address = InetAddress.getByName(rawHost);
        } catch (UnknownHostException ex) {
            throw new ValidationException("No se pudo resolver el host de la impresora: " + rawHost);
        }

        if (address.isAnyLocalAddress()
            || address.isLinkLocalAddress()
            || address.isMulticastAddress()
            || (!address.isSiteLocalAddress() && !address.isLoopbackAddress())) {
            throw new ValidationException(
                "Dirección de impresora bloqueada por política de seguridad: solo se permiten IPs de red local privada (RFC1918) o localhost."
            );
        }

        return address;
    }

    byte[] decodeAndValidatePayload(String payloadBase64) {
        if (payloadBase64 == null || payloadBase64.isBlank()) {
            throw new ValidationException("El payload ESC/POS es obligatorio.");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(payloadBase64.trim());
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("El payload ESC/POS no tiene un formato Base64 válido.");
        }
        if (decoded.length == 0) {
            throw new ValidationException("El payload ESC/POS no puede estar vacío.");
        }
        if (decoded.length > MAX_PAYLOAD_BYTES) {
            throw new ValidationException("El payload ESC/POS excede el límite máximo permitido (64 KB).");
        }
        return decoded;
    }

    void sendRawBytes(InetAddress address, int port, byte[] payload) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, port), SOCKET_TIMEOUT_MS);
            socket.setSoTimeout(SOCKET_TIMEOUT_MS);
            OutputStream out = socket.getOutputStream();
            out.write(payload);
            out.flush();
        }
    }
}

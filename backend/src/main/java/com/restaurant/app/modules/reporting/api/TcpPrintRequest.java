package com.restaurant.app.modules.reporting.api;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record TcpPrintRequest(
    @NotBlank(message = "La dirección IP o host de la impresora es obligatoria")
    String host,
    Integer port,
    @NotBlank(message = "El payload ESC/POS en Base64 es obligatorio")
    String payloadBase64,
    UUID branchId
) {
}

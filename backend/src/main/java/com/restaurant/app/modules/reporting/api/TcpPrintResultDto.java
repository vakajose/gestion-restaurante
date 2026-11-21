package com.restaurant.app.modules.reporting.api;

public record TcpPrintResultDto(
    boolean dispatched,
    String host,
    int port,
    int bytesSent,
    String message
) {
}

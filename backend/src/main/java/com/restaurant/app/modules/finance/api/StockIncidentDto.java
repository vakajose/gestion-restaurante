package com.restaurant.app.modules.finance.api;

import java.time.Instant;
import java.util.UUID;

/** Venta del turno que no descontó inventario (ADR-0045 §4.3). */
public record StockIncidentDto(UUID orderId, String ticketNumber, String products, String status, Instant occurredAt) {}

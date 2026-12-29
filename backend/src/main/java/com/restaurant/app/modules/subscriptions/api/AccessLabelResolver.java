package com.restaurant.app.modules.subscriptions.api;

import java.util.Locale;

/**
 * Fuente única de verdad (SSOT) para las etiquetas humanas en español
 * de decisiones, motivos de denegación y tipos de credencial de control de acceso.
 */
public final class AccessLabelResolver {

    private AccessLabelResolver() {
    }

    public static String decisionLabel(AccessDecision decision) {
        if (decision == null) {
            return "Desconocido";
        }
        return switch (decision) {
            case GRANTED -> "Permitido";
            case GRANTED_GRACE -> "En gracia";
            case DENIED -> "Denegado";
            case OFFLINE_OPTIMISTIC -> "Contingencia Offline";
        };
    }

    public static String denialReasonLabel(String reasonCode) {
        if (reasonCode == null || reasonCode.isBlank()) {
            return null;
        }
        return switch (reasonCode.trim().toUpperCase(Locale.ROOT)) {
            case "CUSTOMER_NOT_FOUND" -> "Socio o credencial no encontrado";
            case "CUSTOMER_INACTIVE" -> "Socio inactivo";
            case "NO_SUBSCRIPTIONS" -> "Sin suscripción vigente";
            case "SUBSCRIPTION_FROZEN" -> "Suscripción congelada";
            case "SUBSCRIPTION_NOT_STARTED" -> "Membresía aún no inicia";
            case "WRONG_BRANCH" -> "Sucursal no habilitada en el plan";
            case "DAY_NOT_ALLOWED" -> "Día no habilitado en el plan";
            case "OUTSIDE_HOURS" -> "Fuera de horario del plan";
            case "DAILY_LIMIT_REACHED" -> "Límite diario alcanzado";
            case "NO_REMAINING_SESSIONS" -> "Sin sesiones disponibles";
            case "SUBSCRIPTION_EXPIRED" -> "Suscripción vencida";
            case "ANTIPASSBACK_ACTIVE" -> "Ingreso reciente (anti-rebote)";
            default -> "Sin acceso autorizado";
        };
    }

    public static String credentialTypeLabel(CheckInCredentialType type) {
        if (type == null) {
            return "Credencial";
        }
        return switch (type) {
            case CI -> "Carnet (CI)";
            case QR_CAMERA -> "QR";
            case MANUAL -> "Manual";
            case OFFLINE_SYNC -> "Offline";
        };
    }
}

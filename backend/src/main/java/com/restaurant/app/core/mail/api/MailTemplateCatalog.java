package com.restaurant.app.core.mail.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Catálogo cerrado SSOT de tipos de correo transaccional soportados,
 * variables permitidas, ejemplos de vista previa y plantillas por defecto.
 */
public final class MailTemplateCatalog {

    public static final String CODE_TEST_EMAIL = "TEST_EMAIL";
    public static final String CODE_AUTH_PASSWORD_RESET = "AUTH_PASSWORD_RESET";
    public static final String CODE_ONBOARDING_WELCOME = "ONBOARDING_WELCOME";

    public record VariableDefinition(
        String key,
        String label,
        String description,
        String sampleValue,
        boolean urlVariable
    ) {
    }

    public record CatalogEntry(
        String code,
        String defaultName,
        String defaultDescription,
        String defaultSubjectTemplate,
        String defaultHtmlBody,
        String defaultTextBody,
        boolean redactBodyInLog,
        List<VariableDefinition> variables
    ) {
        public CatalogEntry {
            variables = variables == null ? List.of() : List.copyOf(variables);
        }

        public Set<String> allowedVariableKeys() {
            return variables.stream().map(VariableDefinition::key).collect(Collectors.toUnmodifiableSet());
        }

        public Set<String> urlVariableKeys() {
            return variables.stream()
                .filter(VariableDefinition::urlVariable)
                .map(VariableDefinition::key)
                .collect(Collectors.toUnmodifiableSet());
        }

        public Map<String, String> sampleVariables() {
            Map<String, String> samples = new LinkedHashMap<>();
            for (VariableDefinition var : variables) {
                samples.put(var.key(), var.sampleValue());
            }
            return Map.copyOf(samples);
        }
    }

    private static final List<CatalogEntry> ENTRIES = List.of(
        new CatalogEntry(
            CODE_TEST_EMAIL,
            "Correo de Prueba de Plataforma",
            "Verifica la conectividad, autenticación y entregabilidad del proveedor de correo configurado.",
            "[{{brandName}}] Prueba de correo transaccional",
            "<h2 style=\"margin:0 0 12px;color:#0f172a;\">Conexión de correo verificada</h2>"
                + "<p style=\"margin:0 0 12px;color:#334155;\">Este es un envío de diagnóstico ejecutado desde el panel Backoffice de <strong>{{brandName}}</strong>.</p>"
                + "<p style=\"margin:0;color:#475569;\">Proveedor activo: <strong>{{provider}}</strong><br/>Fecha UTC: {{timestampUtc}}</p>",
            "Conexión de correo verificada en {{brandName}}. Proveedor: {{provider}}. Fecha UTC: {{timestampUtc}}.",
            false,
            List.of(
                new VariableDefinition("brandName", "Marca Plataforma", "Nombre comercial de plataforma configurado", "Tecton", false),
                new VariableDefinition("provider", "Proveedor Activo", "Estrategia de envío usada (SMTP o NOOP)", "SMTP", false),
                new VariableDefinition("timestampUtc", "Fecha UTC", "Marca temporal UTC del diagnóstico", "2026-12-22T01:30:00Z", false)
            )
        ),
        new CatalogEntry(
            CODE_AUTH_PASSWORD_RESET,
            "Recuperación de Contraseña",
            "Envía un enlace temporal de un solo uso para restablecer la contraseña del usuario en el ERP.",
            "Restablece tu contraseña en {{brandName}}",
            "<h2 style=\"margin:0 0 12px;color:#0f172a;\">Hola, {{userName}}</h2>"
                + "<p style=\"margin:0 0 12px;color:#334155;\">Recibimos una solicitud para restablecer la contraseña de tu cuenta{{#if tenantName}} en <strong>{{tenantName}}</strong>{{/if}}.</p>"
                + "<p style=\"margin:20px 0;\"><a href=\"{{resetUrl}}\" style=\"display:inline-block;padding:12px 20px;background:#2563eb;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;\">Restablecer contraseña</a></p>"
                + "<p style=\"margin:0 0 8px;color:#475569;font-size:13px;\">Este enlace expira en {{expiresMinutes}} minutos y solo puede usarse una vez.</p>"
                + "<p style=\"margin:0;color:#64748b;font-size:12px;\">Si no solicitaste este cambio, puedes ignorar este mensaje.</p>",
            "Hola {{userName}}. Solicitud de restablecimiento de contraseña{{#if tenantName}} en {{tenantName}}{{/if}}. Abre este enlace (expira en {{expiresMinutes}} min): {{resetUrl}}",
            true,
            List.of(
                new VariableDefinition("brandName", "Marca Plataforma", "Nombre comercial de plataforma", "Tecton", false),
                new VariableDefinition("userName", "Usuario / Nombre", "Nombre o usuario del destinatario", "Ana López", false),
                new VariableDefinition("tenantName", "Nombre Negocio", "Nombre del negocio al que pertenece", "Gimnasio Atlas", false),
                new VariableDefinition("resetUrl", "Enlace de Restablecimiento", "URL única temporal de recuperación", "https://app.tecton.work/auth/reset-password?token=demo-token", true),
                new VariableDefinition("expiresMinutes", "Minutos de Vigencia", "Tiempo de expiración del enlace", "30", false)
            )
        ),
        new CatalogEntry(
            CODE_ONBOARDING_WELCOME,
            "Bienvenida de Nuevo Negocio",
            "Confirma la creación exitosa de un negocio en el sistema y entrega su enlace directo de acceso.",
            "¡Bienvenido a {{brandName}}, {{tenantName}}!",
            "<h2 style=\"margin:0 0 12px;color:#0f172a;\">¡Tu espacio en {{brandName}} está listo!</h2>"
                + "<p style=\"margin:0 0 12px;color:#334155;\">Hola <strong>{{ownerName}}</strong>, el negocio <strong>{{tenantName}}</strong> ({{verticalLabel}}) fue creado correctamente.</p>"
                + "<p style=\"margin:20px 0;\"><a href=\"{{loginUrl}}\" style=\"display:inline-block;padding:12px 20px;background:#2563eb;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:600;\">Ingresar a mi negocio</a></p>"
                + "<p style=\"margin:0;color:#475569;font-size:13px;\">Guarda tu enlace directo: <a href=\"{{loginUrl}}\" style=\"color:#2563eb;\">{{loginUrl}}</a></p>",
            "Hola {{ownerName}}, tu negocio {{tenantName}} ({{verticalLabel}}) ya está activo en {{brandName}}. Ingresa en: {{loginUrl}}",
            false,
            List.of(
                new VariableDefinition("brandName", "Marca Plataforma", "Nombre comercial de plataforma", "Tecton", false),
                new VariableDefinition("ownerName", "Propietario", "Nombre completo del administrador inicial", "Carlos Méndez", false),
                new VariableDefinition("tenantName", "Nombre Negocio", "Nombre comercial del negocio registrado", "Bistró Central", false),
                new VariableDefinition("verticalLabel", "Rubro", "Vertical de negocio seleccionada", "Restaurante", false),
                new VariableDefinition("loginUrl", "Enlace Directo", "URL de acceso del negocio (/t/:slug)", "https://app.tecton.work/t/bistro-central", true)
            )
        )
    );

    private static final Map<String, CatalogEntry> BY_CODE = ENTRIES.stream()
        .collect(Collectors.toUnmodifiableMap(CatalogEntry::code, e -> e));

    private MailTemplateCatalog() {
    }

    public static List<CatalogEntry> allEntries() {
        return ENTRIES;
    }

    public static Optional<CatalogEntry> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_CODE.get(code.trim().toUpperCase()));
    }
}

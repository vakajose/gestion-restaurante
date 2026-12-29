package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Motor seguro de interpolación y envoltura HTML para plantillas de correo.
 * Soporta {@code {{var}}} y {@code {{#if var}}...{{/if}}} sin evaluación de expresiones (cero SSTI).
 */
@Component
class SafeMailTemplateRenderer {

    private static final Pattern IF_BLOCK_PATTERN =
        Pattern.compile("\\{\\{#if\\s+([a-zA-Z0-9_]+)\\s*}}([\\s\\S]*?)\\{\\{/if}}");
    private static final Pattern VAR_PATTERN =
        Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}");
    private static final Pattern HTML_TAG_PATTERN =
        Pattern.compile("<[^>]+>");

    record RenderedMail(
        String subject,
        String wrappedHtml,
        String textBody,
        List<String> unknownVariables
    ) {
    }

    RenderedMail render(
        MailTemplateCatalog.CatalogEntry catalogEntry,
        String subjectTemplate,
        String htmlBodyTemplate,
        String textBodyTemplate,
        Map<String, String> variables,
        String brandName
    ) {
        Set<String> allowedKeys = catalogEntry.allowedVariableKeys();
        Set<String> urlKeys = catalogEntry.urlVariableKeys();

        Set<String> unknown = new LinkedHashSet<>();
        collectUnknown(subjectTemplate, allowedKeys, unknown);
        collectUnknown(htmlBodyTemplate, allowedKeys, unknown);
        collectUnknown(textBodyTemplate, allowedKeys, unknown);

        String resolvedSubject = sanitizeHeaderLine(interpolate(subjectTemplate, variables, allowedKeys, urlKeys, false));
        String resolvedInnerHtml = interpolate(htmlBodyTemplate, variables, allowedKeys, urlKeys, true);
        String wrappedHtml = wrapInCorporateLayout(resolvedInnerHtml, brandName);

        String resolvedText;
        if (textBodyTemplate != null && !textBodyTemplate.isBlank()) {
            resolvedText = interpolate(textBodyTemplate, variables, allowedKeys, urlKeys, false);
        } else {
            resolvedText = stripHtmlToPlainText(resolvedInnerHtml);
        }

        return new RenderedMail(
            resolvedSubject,
            wrappedHtml,
            resolvedText,
            List.copyOf(unknown)
        );
    }

    List<String> findUnknownVariables(
        MailTemplateCatalog.CatalogEntry catalogEntry,
        String subjectTemplate,
        String htmlBodyTemplate,
        String textBodyTemplate
    ) {
        Set<String> allowedKeys = catalogEntry.allowedVariableKeys();
        Set<String> unknown = new LinkedHashSet<>();
        collectUnknown(subjectTemplate, allowedKeys, unknown);
        collectUnknown(htmlBodyTemplate, allowedKeys, unknown);
        collectUnknown(textBodyTemplate, allowedKeys, unknown);
        return List.copyOf(unknown);
    }

    private static void collectUnknown(String template, Set<String> allowed, Set<String> unknown) {
        if (template == null || template.isBlank()) {
            return;
        }
        Matcher ifMatcher = IF_BLOCK_PATTERN.matcher(template);
        while (ifMatcher.find()) {
            String key = ifMatcher.group(1);
            if (!allowed.contains(key)) {
                unknown.add(key);
            }
        }
        Matcher varMatcher = VAR_PATTERN.matcher(template);
        while (varMatcher.find()) {
            String key = varMatcher.group(1);
            if (!allowed.contains(key)) {
                unknown.add(key);
            }
        }
    }

    private static String interpolate(
        String template,
        Map<String, String> variables,
        Set<String> allowed,
        Set<String> urlKeys,
        boolean escapeHtml
    ) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        Map<String, String> safeVars = variables == null ? Map.of() : variables;

        // Primero resolver bloques condicionales {{#if var}}...{{/if}}
        String current = template;
        Matcher ifMatcher = IF_BLOCK_PATTERN.matcher(current);
        StringBuilder afterIf = new StringBuilder();
        while (ifMatcher.find()) {
            String key = ifMatcher.group(1);
            String inner = ifMatcher.group(2);
            String val = allowed.contains(key) ? safeVars.get(key) : null;
            String replacement = (val != null && !val.isBlank()) ? inner : "";
            ifMatcher.appendReplacement(afterIf, Matcher.quoteReplacement(replacement));
        }
        ifMatcher.appendTail(afterIf);
        current = afterIf.toString();

        // Luego interpolar variables {{var}}
        Matcher varMatcher = VAR_PATTERN.matcher(current);
        StringBuilder out = new StringBuilder();
        while (varMatcher.find()) {
            String key = varMatcher.group(1);
            String rawValue = allowed.contains(key) ? safeVars.getOrDefault(key, "") : "";
            if (rawValue == null) {
                rawValue = "";
            }
            if (urlKeys.contains(key) && !rawValue.isBlank()) {
                rawValue = sanitizeUrl(rawValue);
            }
            String replacement = escapeHtml ? escapeHtml(rawValue) : rawValue;
            varMatcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        varMatcher.appendTail(out);
        return out.toString();
    }

    static String sanitizeUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl.trim());
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if ("https".equals(scheme)) {
                return uri.toString();
            }
            if ("http".equals(scheme) && uri.getHost() != null) {
                String host = uri.getHost().toLowerCase(Locale.ROOT);
                if ("localhost".equals(host) || "127.0.0.1".equals(host) || host.endsWith(".localhost")) {
                    return uri.toString();
                }
            }
        } catch (IllegalArgumentException ignored) {
            // URL inválida
        }
        return "#";
    }

    static String escapeHtml(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String sanitizeHeaderLine(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\r", "").replace("\n", " ").trim();
    }

    private static String stripHtmlToPlainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        String withNewlines = html
            .replaceAll("(?i)<br\\s*/?>", "\n")
            .replaceAll("(?i)</(p|div|h1|h2|h3|h4|li|tr)>", "\n");
        String stripped = HTML_TAG_PATTERN.matcher(withNewlines).replaceAll("");
        return stripped
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replaceAll("[ \\t]+", " ")
            .replaceAll("\\n{3,}", "\n\n")
            .trim();
    }

    private static String wrapInCorporateLayout(String innerHtml, String brandName) {
        String safeBrand = escapeHtml((brandName == null || brandName.isBlank()) ? "Tecton" : brandName.trim());
        return """
            <!doctype html>
            <html lang="es">
            <head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"></head>
            <body style="margin:0;padding:24px;background-color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;">
              <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="max-width:600px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:12px;overflow:hidden;">
                <tr>
                  <td style="padding:20px 28px;background:#0f172a;color:#ffffff;font-size:18px;font-weight:700;letter-spacing:-0.01em;">
                    """ + safeBrand + """
                  </td>
                </tr>
                <tr>
                  <td style="padding:28px;font-size:15px;line-height:1.6;color:#1e293b;">
                    """ + innerHtml + """
                  </td>
                </tr>
                <tr>
                  <td style="padding:16px 28px;background:#f8fafc;border-top:1px solid #e2e8f0;font-size:12px;color:#64748b;">
                    Este es un correo transaccional automático de """ + safeBrand + """
                    . Por favor no respondas a esta dirección.
                  </td>
                </tr>
              </table>
            </body>
            </html>
            """;
    }
}

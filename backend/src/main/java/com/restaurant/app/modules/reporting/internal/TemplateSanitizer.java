package com.restaurant.app.modules.reporting.internal;

import java.util.regex.Pattern;

public final class TemplateSanitizer {

    private static final Pattern SCRIPT_TAG_PATTERN = Pattern.compile("<script[\\s\\S]*?>[\\s\\S]*?<\\/script>", Pattern.CASE_INSENSITIVE);
    private static final Pattern IFRAME_TAG_PATTERN = Pattern.compile("<iframe[\\s\\S]*?>[\\s\\S]*?<\\/iframe>", Pattern.CASE_INSENSITIVE);
    private static final Pattern OBJECT_TAG_PATTERN = Pattern.compile("<object[\\s\\S]*?>[\\s\\S]*?<\\/object>", Pattern.CASE_INSENSITIVE);
    private static final Pattern EMBED_TAG_PATTERN = Pattern.compile("<embed[\\s\\S]*?>([\\s\\S]*?<\\/embed>)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern APPLET_TAG_PATTERN = Pattern.compile("<applet[\\s\\S]*?>[\\s\\S]*?<\\/applet>", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_TAG_PATTERN = Pattern.compile("<meta[\\s\\S]*?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_TAG_PATTERN = Pattern.compile("<link[\\s\\S]*?>", Pattern.CASE_INSENSITIVE);

    // Event handlers like onclick="...", onerror=..., etc.
    private static final Pattern ON_EVENT_PATTERN = Pattern.compile("\\s*on[a-zA-Z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", Pattern.CASE_INSENSITIVE);

    // javascript: pseudo-protocol in attributes
    private static final Pattern JAVASCRIPT_URL_PATTERN = Pattern.compile("(href|src|action|data)\\s*=\\s*(\"|')?\\s*javascript:[^\"'\\s>]*(\"|')?", Pattern.CASE_INSENSITIVE);

    // Dangerous CSS properties / expressions
    private static final Pattern CSS_EXPRESSION_PATTERN = Pattern.compile("expression\\s*\\([^)]*\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_JAVASCRIPT_PATTERN = Pattern.compile("javascript\\s*:", Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_IMPORT_PATTERN = Pattern.compile("@import[^;]*;", Pattern.CASE_INSENSITIVE);
    private static final Pattern CSS_BEHAVIOR_PATTERN = Pattern.compile("behavior\\s*:[^;]*;", Pattern.CASE_INSENSITIVE);

    private TemplateSanitizer() {}

    public static String sanitizeHtml(String html) {
        if (html == null) {
            return "";
        }
        String clean = SCRIPT_TAG_PATTERN.matcher(html).replaceAll("");
        clean = IFRAME_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = OBJECT_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = EMBED_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = APPLET_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = META_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = LINK_TAG_PATTERN.matcher(clean).replaceAll("");
        clean = ON_EVENT_PATTERN.matcher(clean).replaceAll("");
        clean = JAVASCRIPT_URL_PATTERN.matcher(clean).replaceAll("");
        return clean.trim();
    }

    public static String sanitizeCss(String css) {
        if (css == null) {
            return "";
        }
        String clean = CSS_EXPRESSION_PATTERN.matcher(css).replaceAll("");
        clean = CSS_JAVASCRIPT_PATTERN.matcher(clean).replaceAll("");
        clean = CSS_IMPORT_PATTERN.matcher(clean).replaceAll("");
        clean = CSS_BEHAVIOR_PATTERN.matcher(clean).replaceAll("");
        return clean.trim();
    }
}

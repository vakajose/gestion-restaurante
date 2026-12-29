package com.restaurant.app.core.mail.internal;

import com.restaurant.app.core.mail.api.MailTemplateCatalog;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SafeMailTemplateRendererTest {

    private final SafeMailTemplateRenderer renderer = new SafeMailTemplateRenderer();

    @Test
    void rendersEscapedHtmlBlocksAndSanitizesUnsafeUrls() {
        MailTemplateCatalog.CatalogEntry entry = MailTemplateCatalog.findByCode(MailTemplateCatalog.CODE_AUTH_PASSWORD_RESET)
            .orElseThrow();

        SafeMailTemplateRenderer.RenderedMail rendered = renderer.render(
            entry,
            "Reset {{brandName}}\r\nInjected",
            "<p>Hola {{userName}}</p>{{#if tenantName}}<p>Tenant: {{tenantName}}</p>{{/if}}<a href=\"{{resetUrl}}\">Ir</a>",
            null,
            Map.of(
                "brandName", "Tecton",
                "userName", "<script>alert(1)</script>",
                "tenantName", "Gimnasio & Spa",
                "resetUrl", "javascript:alert(1)"
            ),
            "Tecton"
        );

        assertThat(rendered.subject()).isEqualTo("Reset Tecton Injected");
        assertThat(rendered.wrappedHtml()).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(rendered.wrappedHtml()).contains("Gimnasio &amp; Spa");
        assertThat(rendered.wrappedHtml()).contains("href=\"#\"");
        assertThat(rendered.wrappedHtml()).doesNotContain("javascript:alert");
        assertThat(rendered.textBody()).contains("Hola <script>alert(1)</script>");
    }

    @Test
    void detectsUnknownTemplateVariablesAndAllowsHttpsUrls() {
        MailTemplateCatalog.CatalogEntry entry = MailTemplateCatalog.findByCode(MailTemplateCatalog.CODE_ONBOARDING_WELCOME)
            .orElseThrow();

        SafeMailTemplateRenderer.RenderedMail rendered = renderer.render(
            entry,
            "Bienvenido {{tenantName}}",
            "<p>{{ownerName}} {{hackedVar}}</p><a href=\"{{loginUrl}}\">Entrar</a>",
            "Entrar: {{loginUrl}}",
            Map.of(
                "ownerName", "Carlos",
                "tenantName", "Tecton Demo",
                "loginUrl", "https://app.tecton.work/t/demo"
            ),
            "Tecton"
        );

        assertThat(rendered.unknownVariables()).containsExactly("hackedVar");
        assertThat(rendered.wrappedHtml()).contains("href=\"https://app.tecton.work/t/demo\"");
        assertThat(rendered.textBody()).isEqualTo("Entrar: https://app.tecton.work/t/demo");
    }
}

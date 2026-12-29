package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.EntityNotFoundException;
import com.restaurant.app.modules.reporting.api.CreateReportTemplateRequest;
import com.restaurant.app.modules.reporting.api.PaperFormat;
import com.restaurant.app.modules.reporting.api.ReportDocumentDefinitionDto;
import com.restaurant.app.modules.reporting.api.ReportTemplateDto;
import com.restaurant.app.modules.reporting.api.ReportingPublicApi;
import com.restaurant.app.modules.reporting.api.SetTemplateAssignmentRequest;
import com.restaurant.app.modules.reporting.api.StylePreset;
import com.restaurant.app.modules.reporting.api.UpdateReportTemplateRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReportingServiceTest {

    @Autowired
    private ReportingService reportingService;

    @Autowired
    private ReportingPublicApi reportingPublicApi;

    @Nested
    @DisplayName("TemplateSanitizer Anti-XSS Tests")
    class SanitizerTests {

        @Test
        @DisplayName("Debe eliminar etiquetas script, iframe y eventos javascript en HTML")
        void shouldSanitizeMaliciousHtml() {
            String maliciousHtml = """
                <div class="receipt">
                    <h1>Factura</h1>
                    <script>alert('pwned')</script>
                    <script src="http://evil.com/xss.js"></script>
                    <iframe src="javascript:alert(1)"></iframe>
                    <img src="x" onerror="alert(2)" />
                    <a href="javascript:void(0)" onclick="steal()">Click</a>
                    <object data="evil.swf"></object>
                    <embed src="evil.swf">
                    <p>Contenido legítimo</p>
                </div>
                """;

            String cleaned = TemplateSanitizer.sanitizeHtml(maliciousHtml);

            assertThat(cleaned).doesNotContain("<script");
            assertThat(cleaned).doesNotContain("</script>");
            assertThat(cleaned).doesNotContain("<iframe");
            assertThat(cleaned).doesNotContain("onerror=");
            assertThat(cleaned).doesNotContain("onclick=");
            assertThat(cleaned).doesNotContain("javascript:");
            assertThat(cleaned).doesNotContain("<object");
            assertThat(cleaned).doesNotContain("<embed");
            assertThat(cleaned).contains("Contenido legítimo");
        }

        @Test
        @DisplayName("Debe preservar placeholders Mustache/Handlebars y logos seguros mientras limpia XSS")
        void shouldPreserveMustachePlaceholdersAndSafeLogoMarkup() {
            String tplHtml = """
                <div class="receipt">
                  {{#if company.logoUrl}}<img src="{{company.logoUrl}}" alt="Logo" />{{/if}}
                  {{#each items}}<div>{{name}} - {{totalFormatted}}</div>{{/each}}
                  <script>evil()</script>
                </div>
                """;

            String cleaned = TemplateSanitizer.sanitizeHtml(tplHtml);

            assertThat(cleaned).contains("{{#if company.logoUrl}}");
            assertThat(cleaned).contains("src=\"{{company.logoUrl}}\"");
            assertThat(cleaned).contains("{{#each items}}");
            assertThat(cleaned).doesNotContain("<script");
        }

        @Test
        @DisplayName("Debe limpiar CSS con expresiones maliciosas o importaciones no autorizadas")
        void shouldSanitizeMaliciousCss() {
            String maliciousCss = """
                body {
                    color: red;
                    width: expression(alert('xss'));
                    background-image: url('javascript:alert(1)');
                    behavior: url(test.htc);
                }
                @import url('http://evil.com/hack.css');
                """;

            String cleaned = TemplateSanitizer.sanitizeCss(maliciousCss);

            assertThat(cleaned).doesNotContain("expression");
            assertThat(cleaned).doesNotContain("javascript:");
            assertThat(cleaned).doesNotContain("@import");
            assertThat(cleaned).doesNotContain("behavior:");
            assertThat(cleaned).contains("color: red;");
        }
    }

    @Nested
    @DisplayName("Hierarchical Resolution Tests")
    class HierarchicalResolutionTests {

        @Test
        @DisplayName("Debe resolver el preset del sistema si no existen asignaciones de sucursal ni de empresa")
        void shouldResolveSystemPresetWhenNoAssignments() {
            UUID tenantId = UUID.randomUUID();
            UUID branchId = UUID.randomUUID();

            ReportTemplateDto resolved = reportingPublicApi.resolveTemplate(
                tenantId,
                branchId,
                "POS",
                "SALES_RECEIPT"
            );

            assertThat(resolved).isNotNull();
            assertThat(resolved.isSystemPreset()).isTrue();
            assertThat(resolved.moduleCode()).isEqualTo("POS");
            assertThat(resolved.reportType()).isEqualTo("SALES_RECEIPT");
        }

        @Test
        @DisplayName("Debe resolver asignación de empresa si no hay asignación específica de sucursal")
        void shouldResolveCompanyAssignmentOverSystemPreset() {
            UUID tenantId = UUID.randomUUID();
            UUID branchId = UUID.randomUUID();

            // 1. Crear plantilla personalizada para el tenant
            CreateReportTemplateRequest createReq = new CreateReportTemplateRequest(
                "CUSTOM_COMPANY_RECEIPT",
                "Plantilla Corporativa General",
                "POS",
                "SALES_RECEIPT",
                PaperFormat.ROLL_80MM,
                StylePreset.DETAILED,
                "<div>Plantilla Corporativa {{ticketNumber}}</div>",
                "body { font-size: 12px; }"
            );
            ReportTemplateDto customTpl = reportingService.createTemplate(tenantId, createReq);

            // 2. Asignar a nivel empresa (branchId = null)
            reportingService.setAssignment(tenantId, new SetTemplateAssignmentRequest(
                null,
                "POS",
                "SALES_RECEIPT",
                customTpl.id()
            ));

            // 3. Resolver para la sucursal (que no tiene asignación propia)
            ReportTemplateDto resolved = reportingPublicApi.resolveTemplate(
                tenantId,
                branchId,
                "POS",
                "SALES_RECEIPT"
            );

            assertThat(resolved.id()).isEqualTo(customTpl.id());
            assertThat(resolved.code()).isEqualTo("CUSTOM_COMPANY_RECEIPT");
        }

        @Test
        @DisplayName("Debe resolver asignación de sucursal con máxima prioridad sobre empresa y presets")
        void shouldResolveBranchAssignmentWithHighestPriority() {
            UUID tenantId = UUID.randomUUID();
            UUID branchA = UUID.randomUUID();
            UUID branchB = UUID.randomUUID();

            // Plantilla de empresa
            ReportTemplateDto companyTpl = reportingService.createTemplate(tenantId, new CreateReportTemplateRequest(
                "COMPANY_TPL",
                "Plantilla Empresa",
                "POS",
                "SALES_RECEIPT",
                PaperFormat.ROLL_80MM,
                StylePreset.DETAILED,
                "<div>Empresa</div>",
                "body {}"
            ));
            reportingService.setAssignment(tenantId, new SetTemplateAssignmentRequest(
                null,
                "POS",
                "SALES_RECEIPT",
                companyTpl.id()
            ));

            // Plantilla específica de Sucursal A
            ReportTemplateDto branchTpl = reportingService.createTemplate(tenantId, new CreateReportTemplateRequest(
                "BRANCH_A_TPL",
                "Plantilla Sucursal A",
                "POS",
                "SALES_RECEIPT",
                PaperFormat.ROLL_58MM,
                StylePreset.MINIMALIST,
                "<div>Sucursal A</div>",
                "body {}"
            ));
            reportingService.setAssignment(tenantId, new SetTemplateAssignmentRequest(
                branchA,
                "POS",
                "SALES_RECEIPT",
                branchTpl.id()
            ));

            // Sucursal A recibe su plantilla específica
            ReportTemplateDto resolvedA = reportingPublicApi.resolveTemplate(
                tenantId,
                branchA,
                "POS",
                "SALES_RECEIPT"
            );
            assertThat(resolvedA.id()).isEqualTo(branchTpl.id());
            assertThat(resolvedA.paperFormat()).isEqualTo(PaperFormat.ROLL_58MM);

            // Sucursal B hereda la de la empresa
            ReportTemplateDto resolvedB = reportingPublicApi.resolveTemplate(
                tenantId,
                branchB,
                "POS",
                "SALES_RECEIPT"
            );
            assertThat(resolvedB.id()).isEqualTo(companyTpl.id());
        }

        @Test
        @DisplayName("Debe resolver presets productivos para FINANCE SHIFT_SUMMARY y REPORTS ANALYTICS_TABLE")
        void shouldResolveFinanceShiftSummaryAndAnalyticsTablePresets() {
            UUID tenantId = UUID.randomUUID();
            UUID branchId = UUID.randomUUID();

            ReportTemplateDto financeTpl = reportingPublicApi.resolveTemplate(tenantId, branchId, "FINANCE", "SHIFT_SUMMARY");
            assertThat(financeTpl.isSystemPreset()).isTrue();
            assertThat(financeTpl.moduleCode()).isEqualTo("FINANCE");
            assertThat(financeTpl.reportType()).isEqualTo("SHIFT_SUMMARY");

            ReportTemplateDto reportsTpl = reportingPublicApi.resolveTemplate(tenantId, branchId, "REPORTS", "ANALYTICS_TABLE");
            assertThat(reportsTpl.isSystemPreset()).isTrue();
            assertThat(reportsTpl.moduleCode()).isEqualTo("REPORTS");
            assertThat(reportsTpl.reportType()).isEqualTo("ANALYTICS_TABLE");
        }

        @Test
        @DisplayName("Debe exponer el catálogo tipado de documentos y persistir visualConfig en create/update")
        void shouldExposeDocumentCatalogAndPersistVisualConfig() {
            List<ReportDocumentDefinitionDto> catalog = reportingPublicApi.getDocumentCatalog();
            assertThat(catalog)
                .extracting(d -> d.moduleCode() + ":" + d.reportType())
                .contains("POS:SALES_RECEIPT", "FINANCE:SHIFT_SUMMARY", "REPORTS:ANALYTICS_TABLE");

            UUID tenantId = UUID.randomUUID();
            String visualJson = "{\"title\":\"RECIBO OFICIAL\",\"showNit\":true}";
            ReportTemplateDto created = reportingService.createTemplate(tenantId, new CreateReportTemplateRequest(
                "POS_VISUAL_CUSTOM",
                "Ticket Visual Personalizado",
                "POS",
                "SALES_RECEIPT",
                PaperFormat.ROLL_80MM,
                StylePreset.DETAILED,
                "<div>{{company.legalName}}</div>",
                "body {}",
                visualJson
            ));
            assertThat(created.visualConfig()).isEqualTo(visualJson);

            String updatedVisualJson = "{\"title\":\"COMPROBANTE\",\"showNit\":false}";
            ReportTemplateDto updated = reportingService.updateTemplate(tenantId, created.id(), new UpdateReportTemplateRequest(
                "Ticket Visual v2",
                PaperFormat.ROLL_80MM,
                StylePreset.DETAILED,
                "<div>{{company.legalName}} v2</div>",
                "body { color: #000; }",
                true,
                updatedVisualJson
            ));
            assertThat(updated.visualConfig()).isEqualTo(updatedVisualJson);
        }
    }

    @Nested
    @DisplayName("Multi-Tenant & Security Tests")
    class MultiTenantSecurityTests {

        @Test
        @DisplayName("Prohíbe modificar o eliminar un preset de sistema")
        void shouldForbidModifyingOrDeletingSystemPreset() {
            UUID tenantId = UUID.randomUUID();

            // Preset con ID determinista de V29
            UUID systemPresetId = UUID.fromString("a0000000-0000-0000-0000-000000000001");

            UpdateReportTemplateRequest updateReq = new UpdateReportTemplateRequest(
                "Nombre Modificado",
                PaperFormat.ROLL_80MM,
                StylePreset.MINIMALIST,
                "<div>Hack</div>",
                "body {}",
                true
            );

            assertThatThrownBy(() -> reportingService.updateTemplate(tenantId, systemPresetId, updateReq))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Los presets del sistema no pueden modificarse");

            assertThatThrownBy(() -> reportingService.deleteTemplate(tenantId, systemPresetId))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Los presets del sistema no pueden eliminarse");
        }

        @Test
        @DisplayName("Aislamiento multi-tenant: Tenant B no puede ver ni modificar plantillas de Tenant A")
        void shouldEnforceTenantIsolation() {
            UUID tenantA = UUID.randomUUID();
            UUID tenantB = UUID.randomUUID();

            ReportTemplateDto tplA = reportingService.createTemplate(tenantA, new CreateReportTemplateRequest(
                "TPL_TENANT_A",
                "Plantilla Privada A",
                "POS",
                "SALES_RECEIPT",
                PaperFormat.ROLL_80MM,
                StylePreset.MINIMALIST,
                "<div>Tenant A Secreto</div>",
                "body {}"
            ));

            // Tenant B no puede leer por ID
            assertThatThrownBy(() -> reportingService.getTemplateById(tenantB, tplA.id()))
                .isInstanceOf(EntityNotFoundException.class);

            // Tenant B no puede modificar
            UpdateReportTemplateRequest updateReq = new UpdateReportTemplateRequest(
                "Intento de Modificación",
                PaperFormat.ROLL_80MM,
                StylePreset.MINIMALIST,
                "<div>Hack</div>",
                "body {}",
                true
            );
            assertThatThrownBy(() -> reportingService.updateTemplate(tenantB, tplA.id(), updateReq))
                .isInstanceOf(EntityNotFoundException.class);

            // Tenant B no puede eliminar
            assertThatThrownBy(() -> reportingService.deleteTemplate(tenantB, tplA.id()))
                .isInstanceOf(EntityNotFoundException.class);

            // Listado de Tenant B sólo contiene los presets del sistema, no la plantilla de Tenant A
            List<ReportTemplateDto> templatesB = reportingService.getTemplates(tenantB, "POS", "SALES_RECEIPT");
            assertThat(templatesB).noneMatch(t -> t.id().equals(tplA.id()));
        }
    }
}

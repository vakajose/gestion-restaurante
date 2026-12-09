package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.modules.reporting.api.PaperFormat;
import com.restaurant.app.modules.reporting.api.StylePreset;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
@Profile({"dev", "test"})
@Order(50)
class ReportingDataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ReportingDataInitializer.class);

    private final ReportTemplateRepository templateRepository;
    private final EntityManager entityManager;

    ReportingDataInitializer(
        ReportTemplateRepository templateRepository,
        EntityManager entityManager
    ) {
        this.templateRepository = templateRepository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedSystemPresets();
    }

    private void seedSystemPresets() {
        // Preset 1: POS Receipt 80mm Minimal
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000001"),
            "POS_RECEIPT_80MM_MINIMAL",
            "Ticket POS 80mm Compacto (Ahorrador)",
            "POS",
            "SALES_RECEIPT",
            PaperFormat.ROLL_80MM,
            StylePreset.MINIMALIST,
            "<div class=\"receipt\"><div class=\"center bold brand-name\">{{brandName}}</div><div class=\"center branch-name\">{{branchName}}</div><div class=\"divider\"></div><div class=\"meta-row\"><span>Ticket:</span> <span class=\"bold\">#{{ticketNumber}}</span></div><div class=\"meta-row\"><span>Fecha:</span> <span>{{issuedAt}}</span></div><div class=\"meta-row\"><span>Cliente:</span> <span>{{customerName}}</span></div><div class=\"divider\"></div><table class=\"items-table\"><thead><tr><th align=\"left\">Cant Item</th><th align=\"right\">Total</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class=\"divider\"></div><table class=\"totals-table\">{{discountsRows}}<tr><td class=\"bold\">TOTAL:</td><td class=\"right bold\">Bs. {{total}}</td></tr><tr><td>Pago:</td><td class=\"right\">{{paymentMethod}}</td></tr></table><div class=\"divider\"></div><div class=\"center footer-msg\">¡Gracias por su compra!</div></div>",
            "@page { size: 80mm auto; margin: 2mm; } body { font-family: 'Courier New', Courier, monospace; font-size: 11px; line-height: 1.2; margin: 0; padding: 2mm; width: 76mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 14px; margin-bottom: 2px; } .branch-name { font-size: 11px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: 11px; } .footer-msg { margin-top: 5px; font-size: 11px; }"
        );

        // Preset 2: POS Receipt 58mm Minimal
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000002"),
            "POS_RECEIPT_58MM_MINIMAL",
            "Ticket POS 58mm Ultra Compacto",
            "POS",
            "SALES_RECEIPT",
            PaperFormat.ROLL_58MM,
            StylePreset.MINIMALIST,
            "<div class=\"receipt\"><div class=\"center bold brand-name\">{{brandName}}</div><div class=\"center branch-name\">{{branchName}}</div><div class=\"divider\"></div><div class=\"meta-row\"><span>Tck:</span> <span class=\"bold\">#{{ticketNumber}}</span></div><div class=\"meta-row\"><span>Fec:</span> <span>{{issuedAt}}</span></div><div class=\"meta-row\"><span>Cli:</span> <span>{{customerName}}</span></div><div class=\"divider\"></div><table class=\"items-table\"><thead><tr><th align=\"left\">Item</th><th align=\"right\">Tot</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class=\"divider\"></div><table class=\"totals-table\">{{discountsRows}}<tr><td class=\"bold\">TOTAL:</td><td class=\"right bold\">Bs. {{total}}</td></tr><tr><td>Pago:</td><td class=\"right\">{{paymentMethod}}</td></tr></table><div class=\"divider\"></div><div class=\"center footer-msg\">¡Gracias!</div></div>",
            "@page { size: 58mm auto; margin: 1.5mm; } body { font-family: 'Courier New', Courier, monospace; font-size: 10px; line-height: 1.15; margin: 0; padding: 1.5mm; width: 55mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 12px; margin-bottom: 2px; } .branch-name { font-size: 10px; } .divider { border-top: 1px dashed #000; margin: 3px 0; } .meta-row { display: flex; justify-content: space-between; } table { width: 100%; border-collapse: collapse; } td, th { padding: 1.5px 0; font-size: 10px; } .footer-msg { margin-top: 4px; font-size: 10px; }"
        );

        // Preset 3: POS Receipt 80mm Detailed
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000003"),
            "POS_RECEIPT_80MM_DETAILED",
            "Ticket POS 80mm Detallado (Completo)",
            "POS",
            "SALES_RECEIPT",
            PaperFormat.ROLL_80MM,
            StylePreset.DETAILED,
            "<div class=\"receipt\"><div class=\"center bold brand-name\">{{brandName}}</div><div class=\"center company-name\">{{companyName}}</div><div class=\"center branch-name\">{{branchName}}</div><div class=\"divider\"></div><div class=\"meta-row\"><span>Ticket:</span> <span class=\"bold\">#{{ticketNumber}}</span></div><div class=\"meta-row\"><span>Fecha:</span> <span>{{issuedAt}}</span></div><div class=\"meta-row\"><span>Cajero:</span> <span>{{cashierName}}</span></div><div class=\"meta-row\"><span>Modalidad:</span> <span>{{modalityLabel}}</span></div><div class=\"meta-row\"><span>Cliente:</span> <span>{{customerName}}</span></div><div class=\"divider\"></div><table class=\"items-table\"><thead><tr><th align=\"left\">Cant Item</th><th align=\"right\">P.U.</th><th align=\"right\">Total</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class=\"divider\"></div><table class=\"totals-table\"><tr><td>Subtotal:</td><td class=\"right\">Bs. {{subtotal}}</td></tr>{{discountsRows}}<tr><td class=\"bold total-title\">TOTAL:</td><td class=\"right bold total-amount\">Bs. {{total}}</td></tr><tr><td>Método de Pago:</td><td class=\"right\">{{paymentMethod}}</td></tr></table>{{notes}}<div class=\"divider\"></div><div class=\"center footer-msg\">¡Muchas gracias por su preferencia!</div></div>",
            "@page { size: 80mm auto; margin: 2mm; } body { font-family: 'Courier New', Courier, monospace; font-size: 11px; line-height: 1.25; margin: 0; padding: 2mm; width: 76mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 14px; margin-bottom: 2px; } .company-name { font-size: 10px; color: #444; } .branch-name { font-size: 11px; margin-bottom: 3px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; margin-bottom: 1px; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: 11px; } .total-title { font-size: 13px; } .total-amount { font-size: 13px; } .notes-container { font-style: italic; font-size: 10px; margin-top: 4px; padding: 3px 4px; background: #f4f4f4; border-radius: 2px; } .footer-msg { margin-top: 6px; font-size: 11px; }"
        );

        // Preset 4: POS Receipt Letter
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000004"),
            "POS_RECEIPT_LETTER",
            "Nota de Venta Carta Corporativa",
            "POS",
            "SALES_RECEIPT",
            PaperFormat.LETTER,
            StylePreset.DETAILED,
            "<div class=\"formal-receipt\"><div class=\"header\"><div><div class=\"brand-title\">{{company.legalName}}</div><div class=\"company-sub\">{{branch.name}}</div></div><div class=\"header-right\"><div class=\"doc-title\">NOTA DE VENTA</div><div><strong>Nº:</strong> #{{ticketNumber}}</div><div><strong>Emisión:</strong> {{issuedAt}}</div></div></div><table class=\"data-table\"><thead><tr><th align=\"left\">Detalle / Producto</th><th align=\"center\">Cantidad</th><th align=\"right\">P. Unitario</th><th align=\"right\">Importe</th></tr></thead><tbody>{{#each items}}<tr><td>{{name}}</td><td align=\"center\">{{quantity}}</td><td align=\"right\">{{currency}} {{unitPriceFormatted}}</td><td align=\"right\">{{currency}} {{totalFormatted}}</td></tr>{{/each}}</tbody></table><div class=\"totals-box\"><div class=\"totals-row total-final\"><span>TOTAL A PAGAR:</span><span>{{currency}} {{totalFormatted}}</span></div></div><div class=\"footer\">{{footerMessage}}</div></div>",
            "@page { size: letter; margin: 12mm; } body { font-family: sans-serif; font-size: 12px; color: #0f172a; background: #fff; }"
        );

        // Preset 5: Finance Shift Summary 80mm
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000005"),
            "FINANCE_SHIFT_80MM",
            "Resumen Térmico de Cierre de Caja 80mm",
            "FINANCE",
            "SHIFT_SUMMARY",
            PaperFormat.ROLL_80MM,
            StylePreset.DETAILED,
            "<div class=\"receipt\"><div class=\"center bold\">{{company.legalName}}</div><div class=\"center\">{{branch.name}}</div><div class=\"center bold\">{{docTitle}}</div><div>Turno: #{{shiftCode}}</div><div>Cajero: {{cashierName}}</div><div>Esperado: {{currency}} {{expectedCashFormatted}}</div></div>",
            "@page { size: 80mm auto; margin: 2mm; } body { font-family: monospace; font-size: 11px; width: 76mm; color: #000; background: #fff; }"
        );

        // Preset 6: Finance Shift Summary Letter
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000006"),
            "FINANCE_SHIFT_LETTER",
            "Acta Formal de Arqueo y Cierre de Turno (Carta)",
            "FINANCE",
            "SHIFT_SUMMARY",
            PaperFormat.LETTER,
            StylePreset.DETAILED,
            "<div class=\"shift-report\"><h2>{{company.legalName}} - {{docTitle}}</h2><p>Turno #{{shiftCode}} | Cajero: {{cashierName}}</p><p>Efectivo esperado: {{currency}} {{expectedCashFormatted}}</p></div>",
            "@page { size: letter; margin: 14mm; } body { font-family: sans-serif; font-size: 12px; color: #0f172a; background: #fff; }"
        );

        // Preset 7: Reports Analytics Table Letter
        seedPreset(
            UUID.fromString("a0000000-0000-0000-0000-000000000007"),
            "REPORTS_ANALYTICS_LETTER",
            "Reporte Ejecutivo Corporativo (Carta)",
            "REPORTS",
            "ANALYTICS_TABLE",
            PaperFormat.LETTER,
            StylePreset.DETAILED,
            "<div class=\"analytics-report\"><h2>{{company.legalName}} - {{reportTitle}}</h2><p>{{reportSubtitle}}</p><table><thead><tr>{{#each columns}}<th>{{this}}</th>{{/each}}</tr></thead><tbody>{{#each rows}}<tr>{{#each this}}<td>{{this}}</td>{{/each}}</tr>{{/each}}</tbody></table></div>",
            "@page { size: letter; margin: 12mm; } body { font-family: sans-serif; font-size: 11px; color: #0f172a; background: #fff; }"
        );
    }

    private void seedPreset(
        UUID id,
        String code,
        String name,
        String moduleCode,
        String reportType,
        PaperFormat paperFormat,
        StylePreset stylePreset,
        String htmlTemplate,
        String cssStyles
    ) {
        Number count = (Number) entityManager.createNativeQuery(
            "SELECT COUNT(*) FROM report_templates WHERE id = :id"
        ).setParameter("id", id).getSingleResult();

        if (count.longValue() > 0) {
            return;
        }

        entityManager.createNativeQuery("""
            INSERT INTO report_templates (
                id, tenant_id, code, name, module_code, report_type,
                paper_format, style_preset, html_template, css_styles,
                is_system_preset, is_active, created_at, updated_at, version
            ) VALUES (
                :id, NULL, :code, :name, :moduleCode, :reportType,
                :paperFormat, :stylePreset, :htmlTemplate, :cssStyles,
                TRUE, TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
            )
        """)
        .setParameter("id", id)
        .setParameter("code", code)
        .setParameter("name", name)
        .setParameter("moduleCode", moduleCode)
        .setParameter("reportType", reportType)
        .setParameter("paperFormat", paperFormat.name())
        .setParameter("stylePreset", stylePreset.name())
        .setParameter("htmlTemplate", htmlTemplate)
        .setParameter("cssStyles", cssStyles)
        .executeUpdate();

        log.info("Reporting system preset seeded: {} ({})", code, id);
    }
}

-- ============================================================================
-- V29__reporting_templates_and_assignments.sql
-- Motor Agnóstico de Reportería e Impresión Dinámica HTML/CSS (PB-075, PB-080)
-- Requerimientos: TASK-716 y TASK-717
-- ============================================================================

-- 1. Tabla de plantillas de reportes (Globales de sistema y personalizadas por tenant)
CREATE TABLE IF NOT EXISTS report_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID REFERENCES tenants(id) ON DELETE CASCADE,
    code VARCHAR(60) NOT NULL,
    name VARCHAR(120) NOT NULL,
    module_code VARCHAR(30) NOT NULL,
    report_type VARCHAR(50) NOT NULL,
    paper_format VARCHAR(20) NOT NULL CHECK (paper_format IN ('ROLL_58MM', 'ROLL_80MM', 'LETTER')),
    style_preset VARCHAR(20) NOT NULL CHECK (style_preset IN ('MINIMALIST', 'DETAILED')),
    html_template TEXT NOT NULL,
    css_styles TEXT NOT NULL,
    is_system_preset BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_report_template_code UNIQUE NULLS NOT DISTINCT (tenant_id, code)
);

-- 2. Tabla de asignaciones por defecto de plantillas a nivel empresa o sucursal
CREATE TABLE IF NOT EXISTS report_template_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    module_code VARCHAR(30) NOT NULL,
    report_type VARCHAR(50) NOT NULL,
    template_id UUID NOT NULL REFERENCES report_templates(id) ON DELETE CASCADE,
    is_default BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_report_template_assignment UNIQUE NULLS NOT DISTINCT (tenant_id, branch_id, module_code, report_type)
);

-- 3. Índices de optimización de búsqueda jerárquica
CREATE INDEX IF NOT EXISTS idx_report_templates_lookup 
    ON report_templates(tenant_id, module_code, report_type, is_active);

CREATE INDEX IF NOT EXISTS idx_report_assignments_lookup 
    ON report_template_assignments(tenant_id, branch_id, module_code, report_type);

-- 4. Presets iniciales del sistema (idempotentes, con UUID determinista y tenant_id = NULL)
INSERT INTO report_templates (
    id,
    tenant_id,
    code,
    name,
    module_code,
    report_type,
    paper_format,
    style_preset,
    html_template,
    css_styles,
    is_system_preset,
    is_active,
    created_at,
    updated_at,
    version
) VALUES
-- Preset 1: POS Receipt 80mm Minimal
(
    'a0000000-0000-0000-0000-000000000001',
    NULL,
    'POS_RECEIPT_80MM_MINIMAL',
    'Ticket POS 80mm Compacto (Ahorrador)',
    'POS',
    'SALES_RECEIPT',
    'ROLL_80MM',
    'MINIMALIST',
    '<div class="receipt"><div class="center bold brand-name">{{brandName}}</div><div class="center branch-name">{{branchName}}</div><div class="divider"></div><div class="meta-row"><span>Ticket:</span> <span class="bold">#{{ticketNumber}}</span></div><div class="meta-row"><span>Fecha:</span> <span>{{issuedAt}}</span></div><div class="meta-row"><span>Cliente:</span> <span>{{customerName}}</span></div><div class="divider"></div><table class="items-table"><thead><tr><th align="left">Cant Item</th><th align="right">Total</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class="divider"></div><table class="totals-table">{{discountsRows}}<tr><td class="bold">TOTAL:</td><td class="right bold">Bs. {{total}}</td></tr><tr><td>Pago:</td><td class="right">{{paymentMethod}}</td></tr></table><div class="divider"></div><div class="center footer-msg">¡Gracias por su compra!</div></div>',
    '@page { size: 80mm auto; margin: 2mm; } body { font-family: ''Courier New'', Courier, monospace; font-size: 11px; line-height: 1.2; margin: 0; padding: 2mm; width: 76mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 14px; margin-bottom: 2px; } .branch-name { font-size: 11px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: 11px; } .footer-msg { margin-top: 5px; font-size: 11px; }',
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
-- Preset 2: POS Receipt 58mm Minimal
(
    'a0000000-0000-0000-0000-000000000002',
    NULL,
    'POS_RECEIPT_58MM_MINIMAL',
    'Ticket POS 58mm Ultra Compacto',
    'POS',
    'SALES_RECEIPT',
    'ROLL_58MM',
    'MINIMALIST',
    '<div class="receipt"><div class="center bold brand-name">{{brandName}}</div><div class="center branch-name">{{branchName}}</div><div class="divider"></div><div class="meta-row"><span>Tck:</span> <span class="bold">#{{ticketNumber}}</span></div><div class="meta-row"><span>Fec:</span> <span>{{issuedAt}}</span></div><div class="meta-row"><span>Cli:</span> <span>{{customerName}}</span></div><div class="divider"></div><table class="items-table"><thead><tr><th align="left">Item</th><th align="right">Tot</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class="divider"></div><table class="totals-table">{{discountsRows}}<tr><td class="bold">TOTAL:</td><td class="right bold">Bs. {{total}}</td></tr><tr><td>Pago:</td><td class="right">{{paymentMethod}}</td></tr></table><div class="divider"></div><div class="center footer-msg">¡Gracias!</div></div>',
    '@page { size: 58mm auto; margin: 1.5mm; } body { font-family: ''Courier New'', Courier, monospace; font-size: 10px; line-height: 1.15; margin: 0; padding: 1.5mm; width: 55mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 12px; margin-bottom: 2px; } .branch-name { font-size: 10px; } .divider { border-top: 1px dashed #000; margin: 3px 0; } .meta-row { display: flex; justify-content: space-between; } table { width: 100%; border-collapse: collapse; } td, th { padding: 1.5px 0; font-size: 10px; } .footer-msg { margin-top: 4px; font-size: 10px; }',
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
-- Preset 3: POS Receipt 80mm Detailed
(
    'a0000000-0000-0000-0000-000000000003',
    NULL,
    'POS_RECEIPT_80MM_DETAILED',
    'Ticket POS 80mm Detallado (Completo)',
    'POS',
    'SALES_RECEIPT',
    'ROLL_80MM',
    'DETAILED',
    '<div class="receipt"><div class="center bold brand-name">{{brandName}}</div><div class="center company-name">{{companyName}}</div><div class="center branch-name">{{branchName}}</div><div class="divider"></div><div class="meta-row"><span>Ticket:</span> <span class="bold">#{{ticketNumber}}</span></div><div class="meta-row"><span>Fecha:</span> <span>{{issuedAt}}</span></div><div class="meta-row"><span>Cajero:</span> <span>{{cashierName}}</span></div><div class="meta-row"><span>Modalidad:</span> <span>{{modalityLabel}}</span></div><div class="meta-row"><span>Cliente:</span> <span>{{customerName}}</span></div><div class="divider"></div><table class="items-table"><thead><tr><th align="left">Cant Item</th><th align="right">P.U.</th><th align="right">Total</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class="divider"></div><table class="totals-table"><tr><td>Subtotal:</td><td class="right">Bs. {{subtotal}}</td></tr>{{discountsRows}}<tr><td class="bold total-title">TOTAL:</td><td class="right bold total-amount">Bs. {{total}}</td></tr><tr><td>Método de Pago:</td><td class="right">{{paymentMethod}}</td></tr></table>{{notes}}<div class="divider"></div><div class="center footer-msg">¡Muchas gracias por su preferencia!</div></div>',
    '@page { size: 80mm auto; margin: 2mm; } body { font-family: ''Courier New'', Courier, monospace; font-size: 11px; line-height: 1.25; margin: 0; padding: 2mm; width: 76mm; color: #000; background: #fff; } .center { text-align: center; } .right { text-align: right; } .bold { font-weight: bold; } .brand-name { font-size: 14px; margin-bottom: 2px; } .company-name { font-size: 10px; color: #444; } .branch-name { font-size: 11px; margin-bottom: 3px; } .divider { border-top: 1px dashed #000; margin: 4px 0; } .meta-row { display: flex; justify-content: space-between; margin-bottom: 1px; } table { width: 100%; border-collapse: collapse; } td, th { padding: 2px 0; font-size: 11px; } .total-title { font-size: 13px; } .total-amount { font-size: 13px; } .notes-container { font-style: italic; font-size: 10px; margin-top: 4px; padding: 3px 4px; background: #f4f4f4; border-radius: 2px; } .footer-msg { margin-top: 6px; font-size: 11px; }',
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
),
-- Preset 4: POS Receipt Letter
(
    'a0000000-0000-0000-0000-000000000004',
    NULL,
    'POS_RECEIPT_LETTER',
    'Nota de Venta Tamaño Carta',
    'POS',
    'SALES_RECEIPT',
    'LETTER',
    'DETAILED',
    '<div class="formal-receipt"><div class="header"><div><div class="brand-title">{{brandName}}</div><div class="company-sub">{{companyName}}</div><div><strong>Sucursal:</strong> {{branchName}}</div></div><div class="header-right"><div class="doc-title">NOTA DE VENTA</div><div><strong>Nº:</strong> #{{ticketNumber}}</div><div><strong>Emisión:</strong> {{issuedAt}}</div></div></div><div class="meta-grid"><div><strong>Cliente:</strong> {{customerName}}</div><div><strong>Modalidad:</strong> {{modalityLabel}}</div><div><strong>Atendido por:</strong> {{cashierName}}</div><div><strong>Forma de Pago:</strong> {{paymentMethod}}</div></div><table class="data-table"><thead><tr><th align="left">Detalle / Producto</th><th align="center" style="width: 80px;">Cantidad</th><th align="right" style="width: 100px;">P. Unitario</th><th align="right" style="width: 110px;">Importe</th></tr></thead><tbody>{{itemsRows}}</tbody></table><div class="totals-box"><div class="totals-row"><span>Subtotal:</span><span>Bs. {{subtotal}}</span></div>{{discountsRows}}<div class="totals-row total-final"><span>TOTAL A PAGAR:</span><span>Bs. {{total}}</span></div></div>{{notes}}<div class="footer">Documento emitido para control y constancia interna de venta. ¡Gracias por preferirnos!</div></div>',
    '@page { size: letter; margin: 12mm; } body { font-family: -apple-system, BlinkMacSystemFont, ''Segoe UI'', Roboto, Helvetica, Arial, sans-serif; font-size: 12px; line-height: 1.4; margin: 0; padding: 12mm; color: #222; background: #fff; } .header { display: flex; justify-content: space-between; align-items: flex-start; border-bottom: 2px solid #2563eb; padding-bottom: 12px; margin-bottom: 16px; } .brand-title { font-size: 20px; font-weight: bold; color: #1e3a8a; } .company-sub { font-size: 12px; color: #475569; margin-bottom: 4px; } .header-right { text-align: right; } .doc-title { font-size: 16px; font-weight: bold; color: #374151; margin-bottom: 4px; } .meta-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 16px; font-size: 12px; background: #f8fafc; padding: 10px; border-radius: 6px; border: 1px solid #e2e8f0; } table.data-table { width: 100%; border-collapse: collapse; margin-top: 12px; margin-bottom: 16px; } table.data-table th { background-color: #f1f5f9; border: 1px solid #cbd5e1; padding: 8px; font-size: 11px; text-transform: uppercase; font-weight: 600; } table.data-table td { border: 1px solid #cbd5e1; padding: 8px; font-size: 12px; } .totals-box { width: 45%; margin-left: auto; border: 1px solid #cbd5e1; border-radius: 4px; padding: 10px; background-color: #f8fafc; } .totals-row { display: flex; justify-content: space-between; padding: 3px 0; font-size: 12px; } .total-final { font-size: 14px; font-weight: bold; border-top: 2px solid #cbd5e1; margin-top: 6px; padding-top: 6px; color: #0f172a; } .notes-container { margin-top: 16px; padding: 10px; background: #f8fafc; border-left: 4px solid #2563eb; font-size: 11px; border-radius: 0 4px 4px 0; } .footer { margin-top: 30px; text-align: center; font-size: 11px; color: #64748b; border-top: 1px solid #e2e8f0; padding-top: 10px; }',
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    0
)
ON CONFLICT (id) DO NOTHING;

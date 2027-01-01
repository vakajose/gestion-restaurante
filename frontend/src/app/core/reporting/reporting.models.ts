export type PaperFormat = 'ROLL_58MM' | 'ROLL_80MM' | 'LETTER';
export type StylePreset = 'MINIMALIST' | 'DETAILED';

export interface ReportVariableDefinition {
  key: string;
  label: string;
  group: string;
  sampleValue: string;
}

export interface ReportDocumentDefinition {
  moduleCode: string;
  moduleName: string;
  reportType: string;
  reportTypeName: string;
  description: string;
  usedIn: string;
  supportedFormats: PaperFormat[];
  variables: ReportVariableDefinition[];
}

export const DEFAULT_REPORT_DOCUMENT_CATALOG: ReportDocumentDefinition[] = [
  {
    moduleCode: 'POS',
    moduleName: 'Punto de Venta (POS)',
    reportType: 'SALES_RECEIPT',
    reportTypeName: 'Comprobante / Nota de Venta',
    description: 'Ticket térmico o nota formal emitida al confirmar una venta en POS, Control de Caja y Supervisión de Ventas.',
    usedIn: 'POS · Control de Caja · Supervisión de Ventas',
    supportedFormats: ['ROLL_58MM', 'ROLL_80MM', 'LETTER'],
    variables: [
      { key: 'company.legalName', label: 'Razón Social / Marca', group: 'Empresa', sampleValue: 'Mi Empresa S.R.L.' },
      { key: 'company.nit', label: 'NIT / RUC', group: 'Empresa', sampleValue: '1020304050' },
      { key: 'company.logoUrl', label: 'URL del Logo', group: 'Empresa', sampleValue: '' },
      { key: 'branch.name', label: 'Sucursal', group: 'Sucursal', sampleValue: 'Sucursal Central' },
      { key: 'branch.address', label: 'Dirección de Sucursal', group: 'Sucursal', sampleValue: 'Av. Principal #420' },
      { key: 'branch.phone', label: 'Teléfono de Sucursal', group: 'Sucursal', sampleValue: '+591 4 4251020' },
      { key: 'currency', label: 'Moneda', group: 'Sucursal', sampleValue: 'Bs.' },
      { key: 'docTitle', label: 'Título Documento', group: 'Documento', sampleValue: 'COMPROBANTE DE VENTA' },
      { key: 'ticketNumber', label: 'Ticket #', group: 'Documento', sampleValue: 'T-00142' },
      { key: 'issuedAt', label: 'Fecha y Hora', group: 'Documento', sampleValue: '09/12/2026 15:40' },
      { key: 'cashierName', label: 'Cajero', group: 'Documento', sampleValue: 'María Mendoza' },
      { key: 'modalityLabel', label: 'Modalidad', group: 'Documento', sampleValue: 'En Mostrador' },
      { key: 'customerName', label: 'Cliente', group: 'Documento', sampleValue: 'Carlos Mendoza' },
      { key: 'customerDocument', label: 'CI/NIT Cliente', group: 'Documento', sampleValue: '7845120' },
      { key: 'isReprint', label: '¿Es Reimpresión?', group: 'Documento', sampleValue: 'false' },
      { key: 'receiptPrintCount', label: 'Nro. Impresiones', group: 'Documento', sampleValue: '1' },
      { key: 'subtotalFormatted', label: 'Subtotal', group: 'Totales', sampleValue: '124.00' },
      { key: 'totalFormatted', label: 'Total Final', group: 'Totales', sampleValue: '114.00' },
      { key: 'paymentMethod', label: 'Método de Pago', group: 'Pagos', sampleValue: 'EFECTIVO' },
      { key: 'amountTenderedFormatted', label: 'Recibido', group: 'Pagos', sampleValue: '120.00' },
      { key: 'changeAmountFormatted', label: 'Vuelto', group: 'Pagos', sampleValue: '6.00' },
      { key: 'notesText', label: 'Nota / Observación de Venta', group: 'Pie', sampleValue: 'Sin observaciones' },
      { key: 'footerMessage', label: 'Mensaje al Pie', group: 'Pie', sampleValue: '¡Gracias por su preferencia!' },
    ],
  },
  {
    moduleCode: 'FINANCE',
    moduleName: 'Caja y Finanzas',
    reportType: 'SHIFT_SUMMARY',
    reportTypeName: 'Resumen / Acta de Cierre de Turno',
    description: 'Arqueo de efectivo y desglose real por método de pago en Control de Caja y Auditoría de Turnos.',
    usedIn: 'Control de Caja · Auditoría de Turnos',
    supportedFormats: ['ROLL_80MM', 'LETTER'],
    variables: [
      { key: 'company.legalName', label: 'Razón Social / Marca', group: 'Empresa', sampleValue: 'Mi Empresa S.R.L.' },
      { key: 'company.nit', label: 'NIT / RUC', group: 'Empresa', sampleValue: '1020304050' },
      { key: 'branch.name', label: 'Sucursal', group: 'Sucursal', sampleValue: 'Sucursal Central' },
      { key: 'currency', label: 'Moneda', group: 'Sucursal', sampleValue: 'Bs.' },
      { key: 'docTitle', label: 'Título del Acta', group: 'Documento', sampleValue: 'ACTA DE ARQUEO Y CIERRE DE TURNO' },
      { key: 'shiftCode', label: 'Código Turno', group: 'Documento', sampleValue: 'SH-100' },
      { key: 'statusLabel', label: 'Estado Turno', group: 'Documento', sampleValue: 'CERRADO' },
      { key: 'cashierName', label: 'Cajero', group: 'Documento', sampleValue: 'Carlos Pérez' },
      { key: 'openedAt', label: 'Apertura', group: 'Documento', sampleValue: '09/12/2026 08:00' },
      { key: 'closedAt', label: 'Cierre', group: 'Documento', sampleValue: '09/12/2026 16:00' },
      { key: 'totalSalesFormatted', label: 'Total Vendido', group: 'Totales', sampleValue: '1850.00' },
      { key: 'initialCashFormatted', label: 'Fondo Inicial', group: 'Totales', sampleValue: '200.00' },
      { key: 'totalCashSalesFormatted', label: 'Ventas Efectivo', group: 'Totales', sampleValue: '950.00' },
      { key: 'totalCashExpensesFormatted', label: 'Gastos Efectivo', group: 'Totales', sampleValue: '50.00' },
      { key: 'expectedCashFormatted', label: 'Efectivo Esperado', group: 'Totales', sampleValue: '1100.00' },
      { key: 'actualCashFormatted', label: 'Efectivo Contado', group: 'Totales', sampleValue: '1100.00' },
      { key: 'differenceFormatted', label: 'Diferencia', group: 'Totales', sampleValue: '0.00' },
      { key: 'closingNotes', label: 'Observaciones', group: 'Pie', sampleValue: 'Sin novedades' },
      { key: 'footerMessage', label: 'Mensaje al Pie', group: 'Pie', sampleValue: 'Comprobante interno de control financiero.' },
    ],
  },
  {
    moduleCode: 'REPORTS',
    moduleName: 'Centro de Reportería',
    reportType: 'ANALYTICS_TABLE',
    reportTypeName: 'Reporte Ejecutivo de Consulta',
    description: 'Impresión formal desde /reports con branding corporativo, KPIs y tabla dinámica de datos.',
    usedIn: 'Centro de Reportería Interactiva (/reports)',
    supportedFormats: ['LETTER'],
    variables: [
      { key: 'company.legalName', label: 'Razón Social / Marca', group: 'Empresa', sampleValue: 'Mi Empresa S.R.L.' },
      { key: 'company.nit', label: 'NIT / RUC', group: 'Empresa', sampleValue: '1020304050' },
      { key: 'branch.name', label: 'Sucursal', group: 'Sucursal', sampleValue: 'Sucursal Central' },
      { key: 'reportTitle', label: 'Título Reporte', group: 'Documento', sampleValue: 'Reporte de Accesos' },
      { key: 'reportSubtitle', label: 'Periodo / Filtro', group: 'Documento', sampleValue: '01/12/2026 - 09/12/2026' },
      { key: 'generatedAt', label: 'Generado', group: 'Documento', sampleValue: '09/12/2026 15:45' },
      { key: 'footerMessage', label: 'Mensaje al Pie', group: 'Pie', sampleValue: 'Reporte emitido desde el Centro de Reportería.' },
    ],
  },
];

export interface ReportTemplate {
  id: string;
  tenantId?: string | null;
  code: string;
  name: string;
  moduleCode: string;
  reportType: string;
  paperFormat: PaperFormat;
  stylePreset: StylePreset;
  htmlTemplate: string;
  cssStyles: string;
  visualConfig?: string | null;
  isSystemPreset: boolean;
  isActive: boolean;
  createdAt?: string;
  updatedAt?: string;
  version?: number;
}

export interface CreateReportTemplateRequest {
  code: string;
  name: string;
  moduleCode: string;
  reportType: string;
  paperFormat: PaperFormat;
  stylePreset: StylePreset;
  htmlTemplate: string;
  cssStyles: string;
  visualConfig?: string | null;
}

export interface UpdateReportTemplateRequest {
  name: string;
  paperFormat: PaperFormat;
  stylePreset: StylePreset;
  htmlTemplate: string;
  cssStyles: string;
  isActive?: boolean;
  visualConfig?: string | null;
}

export interface ReportTemplateAssignment {
  id: string;
  tenantId: string;
  branchId?: string | null;
  moduleCode: string;
  reportType: string;
  templateId: string;
  templateCode: string;
  templateName: string;
  paperFormat: PaperFormat;
  isDefault: boolean;
  updatedAt?: string;
}

export interface SetTemplateAssignmentRequest {
  branchId?: string | null;
  moduleCode: string;
  reportType: string;
  templateId: string;
}

export interface PrintCompanyMeta {
  legalName: string;
  nit?: string | null;
  logoUrl?: string | null;
}

export interface PrintBranchMeta {
  name: string;
  address?: string | null;
  phone?: string | null;
  currency?: string | null;
}

export interface ReceiptItemPrintData {
  name: string;
  quantity: number;
  unitPrice?: number;
  total: number;
  notes?: string;
}

export interface ReceiptDiscountPrintData {
  label: string;
  amount: number;
}

export interface ReceiptPaymentLineData {
  method: string;
  label: string;
  amount: number;
  amountFormatted?: string;
}

export interface SalesReceiptPrintData {
  brandName?: string;
  companyName?: string;
  branchName?: string;
  company?: PrintCompanyMeta;
  branch?: PrintBranchMeta;
  currency?: string;
  docTitle?: string;
  footerMessage?: string;
  ticketNumber: string | number;
  issuedAt?: string;
  cashierName?: string;
  modalityLabel?: string;
  customerName?: string;
  customerDocument?: string;
  items: ReceiptItemPrintData[];
  subtotal?: number;
  discounts?: ReceiptDiscountPrintData[];
  total: number;
  paymentMethod: string;
  payments?: ReceiptPaymentLineData[];
  amountTendered?: number;
  changeAmount?: number;
  receiptPrintCount?: number;
  isReprint?: boolean;
  notes?: string;
}

export interface ShiftSummaryPrintData {
  company: PrintCompanyMeta;
  branch: PrintBranchMeta;
  currency: string;
  docTitle?: string;
  footerMessage?: string;
  shiftCode: string;
  statusLabel: string;
  cashierName: string;
  openedAt: string;
  closedAt: string;
  salesByMethod: { label: string; amountFormatted: string }[];
  totalSalesFormatted: string;
  initialCashFormatted: string;
  totalCashSalesFormatted: string;
  totalCashExpensesFormatted: string;
  totalCashRefundsFormatted: string;
  expectedCashFormatted: string;
  actualCashFormatted?: string;
  differenceFormatted?: string;
  closingNotes?: string;
}

export interface AnalyticsTablePrintData {
  company: PrintCompanyMeta;
  branch: PrintBranchMeta;
  currency?: string;
  reportTitle: string;
  reportSubtitle: string;
  generatedAt: string;
  footerMessage?: string;
  kpis?: { label: string; value: string }[];
  columns: string[];
  rows: string[][];
}

const PAPER_FORMAT_SHORT_LABELS: Record<PaperFormat, string> = {
  ROLL_58MM: '58mm',
  ROLL_80MM: '80mm',
  LETTER: 'Carta',
};

const STYLE_PRESET_SHORT_LABELS: Record<StylePreset, string> = {
  MINIMALIST: 'Comp.',
  DETAILED: 'Det.',
};

export function formatPaperFormatShortLabel(format: PaperFormat): string {
  return PAPER_FORMAT_SHORT_LABELS[format];
}

/**
 * Formatea la etiqueta compacta de una plantilla para selectores estrechos (p. ej. modal POS):
 * muestra solo mm/Carta si es única y añade estilo corto o índice solo cuando hay colisión.
 */
export function formatCompactReceiptTemplateLabel(
  template: ReportTemplate,
  allTemplates: readonly ReportTemplate[]
): string {
  const baseLabel = formatPaperFormatShortLabel(template.paperFormat);
  const sameFormat = allTemplates.filter((item) => item.paperFormat === template.paperFormat);
  if (sameFormat.length <= 1) {
    return baseLabel;
  }

  const sameFormatAndStyle = sameFormat.filter(
    (item) => item.stylePreset === template.stylePreset
  );
  const styleLabel = `${baseLabel} ${STYLE_PRESET_SHORT_LABELS[template.stylePreset]}`;
  if (sameFormatAndStyle.length <= 1) {
    return styleLabel;
  }

  const index = sameFormatAndStyle.findIndex((item) => item.id === template.id);
  return index >= 0 ? `${styleLabel} #${index + 1}` : styleLabel;
}

export type PaperFormat = 'ROLL_58MM' | 'ROLL_80MM' | 'LETTER';
export type StylePreset = 'MINIMALIST' | 'DETAILED';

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
}

export interface UpdateReportTemplateRequest {
  name: string;
  paperFormat: PaperFormat;
  stylePreset: StylePreset;
  htmlTemplate: string;
  cssStyles: string;
  isActive?: boolean;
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

export interface SalesReceiptPrintData {
  brandName?: string;
  companyName?: string;
  branchName?: string;
  ticketNumber: string | number;
  issuedAt?: string;
  cashierName?: string;
  modalityLabel?: string;
  customerName?: string;
  items: ReceiptItemPrintData[];
  subtotal?: number;
  discounts?: ReceiptDiscountPrintData[];
  total: number;
  paymentMethod: string;
  notes?: string;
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

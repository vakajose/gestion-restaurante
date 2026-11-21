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

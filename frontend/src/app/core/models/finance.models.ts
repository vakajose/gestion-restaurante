import { CounterStateDto } from './counter.models';
import { cancellationReasonLabel } from './pos.models';
import { BranchServiceSessionDto } from './catalog.models';

export type ShiftStatus = 'OPEN' | 'CLOSING' | 'IN_REVIEW' | 'RETURNED' | 'CONSOLIDATED';
export type SharingMode = 'SHARED' | 'INDIVIDUAL';

const SHIFT_STATUS_LABELS: Record<ShiftStatus, string> = {
  OPEN: 'Abierto',
  CLOSING: 'En cierre',
  IN_REVIEW: 'En revisión',
  RETURNED: 'Devuelto',
  CONSOLIDATED: 'Consolidado',
};

export function formatShiftStatusLabel(status: ShiftStatus): string {
  return SHIFT_STATUS_LABELS[status] ?? status;
}
export type ExpenseType = 'DAILY_OPERATIONAL' | 'MONTHLY_FIXED_PRORATED';
export type ApprovalStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';

export function formatExpenseTypeLabel(expenseType: ExpenseType | string | null | undefined): string {
  switch (expenseType) {
    case 'DAILY_OPERATIONAL':
      return 'Operativo Diario';
    case 'MONTHLY_FIXED_PRORATED':
      return 'Fijo Mensual Prorrateado';
    default:
      return expenseType || 'Otro Gasto';
  }
}

export interface CashShiftDto {
  id: string;
  tenantId: string;
  branchId: string;
  openedBy: string;
  openedByName?: string;
  closedBy?: string;
  closedByName?: string;
  consolidatedBy?: string;
  consolidatedByName?: string;
  openedAt: string;
  closedAt?: string;
  consolidatedAt?: string;
  consolidationNotes?: string;
  initialCash: number;
  totalCashSales: number;
  totalCardSales: number;
  totalOtherSales: number;
  totalCashExpenses: number;
  totalCashRefunds?: number;
  expectedCash?: number;
  actualCash?: number;
  difference?: number;
  status: ShiftStatus;
  sharingMode?: SharingMode;
  cashierNotes?: string;
  returnReason?: string;
  salesByPaymentMethod?: Record<string, number>;
  /** Nulo cuando el turno no cuadra mostrador. */
  counter?: CounterStateDto | null;
}

export interface OpenShiftRequest {
  branchId: string;
  initialCash: number;
  menuTemplateId?: string | null;
  customQuotas?: Record<string, number> | null;
  /** Mostrador propio; sin él, el servidor usa el último o el primero libre. */
  counterId?: string | null;
}

/** Mostradores entre los que se elige al abrir un turno propio. */
export interface ShiftCounterOptions {
  selectable: boolean;
  suggestedId: string | null;
  counters: { id: string; name: string; busy: boolean; busyBy: string | null }[];
}

export interface OpenShiftChoice {
  initialCash: number;
  counterId: string | null;
}

/** Avance del conteo de caja; el importe puede faltar todavía. */
export interface ShiftCountDraft {
  actualCash: number | null;
  notes: string;
  counterNotes?: string;
}

export interface CloseShiftRequest {
  actualCash: number;
  notes?: string;
  counterNotes?: string;
}

export interface ExpenseDto {
  id: string;
  tenantId: string;
  branchId: string;
  cashShiftId?: string;
  expenseType: ExpenseType;
  description: string;
  amount: number;
  paidFromCashDrawer: boolean;
  approvalStatus: ApprovalStatus;
  approvedBy?: string;
  approvedByName?: string;
  evidenceUrl?: string;
  approvalNotes?: string;
  expenseDate: string; // ISO date 'YYYY-MM-DD' per ADR-0006
  createdBy: string;
  createdByName?: string;
  createdAt: string;
}

export interface CreateExpenseRequest {
  branchId: string;
  cashShiftId?: string;
  expenseType: ExpenseType;
  description: string;
  amount: number;
  paidFromCashDrawer: boolean;
  evidenceUrl?: string;
  expenseDate?: string;
  /** Si viaja, el supervisor autoriza el gasto en el mismo registro. */
  supervisorPin?: string;
}

export interface ExpenseApprovalRequest {
  status: 'APPROVED' | 'REJECTED';
  approvalNotes?: string;
}

export type AuthorizationRequestType = 'EXPENSE' | 'ORDER_CANCELLATION' | 'SUBSCRIPTION_UNPAID' | 'WAREHOUSE_EXTRACTION';
export function formatAuthorizationTypeLabel(type: AuthorizationRequestType | string): string {
  switch (type) {
    case 'ORDER_CANCELLATION':
      return 'Anulación de venta';
    case 'EXPENSE':
      return 'Gasto de caja';
    case 'SUBSCRIPTION_UNPAID':
      return 'Suscripción sin Cobro';
    case 'WAREHOUSE_EXTRACTION':
      return 'Extracción de almacén';
    default:
      return 'Otra solicitud';
  }
}

export type AuthorizationStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type AuthorizationChannel = 'IN_SITU_PIN' | 'REMOTE_SESSION';

export interface ShiftAuthorizationDto {
  id: string;
  tenantId: string;
  branchId: string;
  cashShiftId?: string;
  requestType: AuthorizationRequestType;
  referenceId?: string;
  requestedBy: string;
  requestedByName?: string;
  amount?: number;
  status: AuthorizationStatus;
  justification?: string;
  decidedBy?: string;
  decidedByName?: string;
  decisionNotes?: string;
  decisionChannel?: AuthorizationChannel;
  createdAt: string;
  decidedAt?: string;
  payload?: Record<string, unknown> | null;
  refundSource?: string | null;
}

/** Número de la venta si la solicitud es una anulación que se devuelve en digital. */
/** Pendientes que se pueden autorizar juntas: una devolución digital exige elegir de dónde sale el dinero. */
export function batchApproval(authorizations: ShiftAuthorizationDto[]): {
  approvable: ShiftAuthorizationDto[];
  excluded: number;
} {
  const pending = authorizations.filter((a) => a.status === 'PENDING');
  const approvable = pending.filter((a) => digitalRefundTicket(a) === null);
  return { approvable, excluded: pending.length - approvable.length };
}

export function digitalRefundTicket(authorization: ShiftAuthorizationDto): string | null {
  const payload = authorization.requestType === 'ORDER_CANCELLATION' ? authorization.payload : null;
  return payload?.['refundMethod'] === 'DIGITAL' ? String(payload['ticketNumber'] ?? '') : null;
}

export interface ShiftRefundDto {
  id: string;
  orderId: string;
  ticketNumber: string;
  amount: number;
  method: 'CASH' | 'DIGITAL';
  source: 'DRAWER' | 'BUSINESS_ACCOUNT' | 'EXTERNAL' | 'NOT_RECORDED';
  reason?: string;
  fromEarlierShift: boolean;
  requestedByName?: string;
  authorizedByName?: string;
  createdAt: string;
}

export const REFUND_SOURCE_LABELS: Record<ShiftRefundDto['source'], string> = {
  DRAWER: 'Caja de este turno',
  BUSINESS_ACCOUNT: 'Caja digital de este turno',
  EXTERNAL: 'La asume el administrador',
  NOT_RECORDED: 'Sin registro',
};

export function refundCsvRow(refund: ShiftRefundDto): (string | number)[] {
  return [
    'DEVOLUCIÓN',
    refund.ticketNumber,
    refund.createdAt,
    cancellationReasonLabel(refund.reason),
    REFUND_SOURCE_LABELS[refund.source],
    refund.amount,
    refund.method === 'CASH' ? 'Efectivo' : 'Digital',
  ];
}

export interface CreateShiftAuthorizationRequest {
  branchId: string;
  cashShiftId?: string;
  requestType: AuthorizationRequestType;
  referenceId?: string;
  amount?: number;
  justification?: string;
  payload?: Record<string, unknown>;
}

export interface ValidatePinRequest {
  branchId?: string;
  pin: string;
}

export interface ValidatePinResponse {
  valid: boolean;
  supervisorId?: string;
  supervisorName?: string;
}

export interface DecideAuthorizationRequest {
  notes?: string;
  refundSource?: string;
}

export interface OrderPaymentSummaryDto {
  paymentMethod: string;
  amount: number;
}

export interface OrderAuditSummaryDto {
  id: string;
  ticketNumber: string;
  createdAt: string;
  customerName?: string;
  paymentMethod: string;
  totalAmount: number;
  orderStatus: string;
  orderType: string;
  cancellationReason?: string;
  payments?: OrderPaymentSummaryDto[];
  receiptPrintCount?: number;
  lastPrintedAt?: string | null;
}

export interface ShiftAuditDetailDto {
  shift: CashShiftDto;
  cashSales: number;
  cardSales: number;
  qrSales: number;
  transferSales: number;
  orders: OrderAuditSummaryDto[];
  expenses: ExpenseDto[];
  refunds: ShiftRefundDto[];
  history: ShiftEventDto[];
  stockIncidents?: StockIncidentDto[];
}

/** Venta del turno que no descontó inventario. */
export interface StockIncidentDto {
  orderId: string;
  ticketNumber: string;
  products: string | null;
  status: 'RETRYING' | 'NEEDS_ATTENTION';
  occurredAt: string;
}

export type ShiftEventType =
  | 'OPENED'
  | 'CLOSING_STARTED'
  | 'CLOSING_CANCELLED'
  | 'COUNT_CONFIRMED'
  | 'RETURNED'
  | 'CONSOLIDATED'
  | 'REOPENED'
  | 'LATE_SALE';

const SHIFT_EVENT_LABELS: Record<ShiftEventType, string> = {
  OPENED: 'Turno abierto',
  CLOSING_STARTED: 'Cierre iniciado',
  CLOSING_CANCELLED: 'Cierre cancelado',
  COUNT_CONFIRMED: 'Conteo confirmado',
  RETURNED: 'Devuelto al cajero',
  CONSOLIDATED: 'Turno consolidado',
  REOPENED: 'Turno reabierto',
  LATE_SALE: 'Venta recibida después del cierre',
};

export function formatShiftEventLabel(type: ShiftEventType): string {
  return SHIFT_EVENT_LABELS[type] ?? type;
}

export interface ShiftEventDto {
  type: ShiftEventType;
  actorName?: string;
  reason?: string;
  occurredAt: string;
}

export interface ServiceSessionOverviewDto {
  session: BranchServiceSessionDto;
  /** Quién abrió la jornada. */
  configuredByName?: string | null;
  shifts: CashShiftDto[];
  openShiftsCount: number;
  closedShiftsCount: number;
  totalInitialCash: number;
  totalCashSales: number;
  totalCardSales: number;
  totalOtherSales: number;
  totalCashExpenses: number;
  totalCashRefunds: number;
  totalExpectedCash: number;
  totalActualCash: number;
  totalDifference: number;
  salesByPaymentMethod?: Record<string, number>;
}

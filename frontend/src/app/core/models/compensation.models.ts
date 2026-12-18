import { DisciplineMode, ShiftCoverageStatus } from './scheduling.models';

export type CompensationMode =
  | 'MANUAL_ONLY'
  | 'FIXED_PERIOD'
  | 'HOURLY'
  | 'FIXED_PER_SHIFT'
  | 'PER_ATTENDEE';

export type CompensationPeriodUnit = 'DAILY' | 'WEEKLY' | 'BIWEEKLY' | 'MONTHLY';

export type SettlementStatus = 'DRAFT' | 'APPROVED' | 'PAID' | 'VOIDED';

export type SettlementItemType =
  | 'SHIFT_EVALUATION'
  | 'FIXED_PERIOD'
  | 'MANUAL_ADJUSTMENT'
  | 'LEGACY_COMMISSION';

export interface StaffCompensationPolicyDto {
  id: string;
  tenantId: string;
  branchId?: string | null;
  staffMemberId: string;
  staffMemberName: string;
  disciplineId?: string | null;
  disciplineName?: string | null;
  compensationMode: CompensationMode;
  compensationModeLabel: string;
  periodUnit?: CompensationPeriodUnit | null;
  periodUnitLabel?: string | null;
  rateAmount: number;
  effectiveFrom: string;
  active: boolean;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface UpsertCompensationPolicyRequest {
  branchId?: string | null;
  staffMemberId: string;
  disciplineId?: string | null;
  compensationMode: CompensationMode;
  periodUnit?: CompensationPeriodUnit | null;
  rateAmount: number;
  effectiveFrom?: string | null;
  notes?: string | null;
}

export interface ShiftEvaluationLineDto {
  shiftKey: string;
  branchId: string;
  shiftDate: string;
  startTime: string;
  endTime: string;
  timeRangeLabel: string;
  disciplineId: string;
  disciplineName: string;
  disciplineMode: DisciplineMode;
  defaultOpenDiscipline: boolean;
  staffMemberId: string;
  staffMemberName: string;
  coverageStatus: ShiftCoverageStatus;
  coverageStatusLabel: string;
  hoursWorked: number;
  validAttendances: number;
  uniqueCustomers: number;
  rawCheckIns: number;
  overlapWarning: boolean;
  overlapNote?: string | null;
  suggestedAmount: number;
}

export interface StaffEvaluationSnapshotDto {
  branchId?: string | null;
  staffMemberId: string;
  staffMemberName: string;
  fromDate: string;
  toDate: string;
  dedupWindowMinutes: number;
  attendanceEnforcementMode: string;
  attendanceEnforcementLabel: string;
  shiftsCoveredCount: number;
  hoursWorked: number;
  validAttendancesCount: number;
  uniqueCustomersCount: number;
  rawCheckInsCount: number;
  hadOverlaps: boolean;
  appliedMode: CompensationMode;
  appliedModeLabel: string;
  suggestedAmount: number;
  lines: ShiftEvaluationLineDto[];
}

export interface StaffSettlementItemDto {
  id: string;
  settlementBatchId: string;
  itemType: SettlementItemType;
  itemTypeLabel: string;
  shiftDate?: string | null;
  disciplineName?: string | null;
  timeRangeLabel?: string | null;
  hoursWorked: number;
  validAttendances: number;
  uniqueCustomers: number;
  overlapWarning: boolean;
  suggestedAmount: number;
  finalAmount: number;
  notes?: string | null;
  createdAt?: string;
}

export interface StaffSettlementBatchDto {
  id: string;
  tenantId: string;
  branchId: string;
  branchName?: string | null;
  staffMemberId: string;
  staffMemberName: string;
  periodFrom: string;
  periodTo: string;
  shiftsCoveredCount: number;
  hoursWorked: number;
  validAttendancesCount: number;
  uniqueCustomersCount: number;
  hadOverlaps: boolean;
  dedupWindowMinutes: number;
  calculatedAmount: number;
  manualAdjustment: number;
  finalAmount: number;
  status: SettlementStatus;
  statusLabel: string;
  approvedAt?: string | null;
  approvedBy?: string | null;
  paidAt?: string | null;
  paidBy?: string | null;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
  items: StaffSettlementItemDto[];
}

export interface CreateSettlementBatchRequest {
  branchId: string;
  staffMemberId: string;
  periodFrom: string;
  periodTo: string;
  disciplineId?: string | null;
  manualAdjustment?: number | null;
  notes?: string | null;
}

export interface UpdateSettlementDraftRequest {
  manualAdjustment?: number | null;
  notes?: string | null;
}

export const COMPENSATION_MODE_OPTIONS: { value: CompensationMode; label: string }[] = [
  { value: 'MANUAL_ONLY', label: 'Solo evidencia (decisión manual)' },
  { value: 'FIXED_PERIOD', label: 'Fijo por período' },
  { value: 'HOURLY', label: 'Por hora trabajada' },
  { value: 'FIXED_PER_SHIFT', label: 'Fijo por turno / clase' },
  { value: 'PER_ATTENDEE', label: 'Por asistente válido' },
];

export const COMPENSATION_PERIOD_OPTIONS: { value: CompensationPeriodUnit; label: string }[] = [
  { value: 'DAILY', label: 'Diario' },
  { value: 'WEEKLY', label: 'Semanal' },
  { value: 'BIWEEKLY', label: 'Quincenal' },
  { value: 'MONTHLY', label: 'Mensual' },
];

export const SETTLEMENT_STATUS_OPTIONS: { value: SettlementStatus; label: string }[] = [
  { value: 'DRAFT', label: 'Borrador' },
  { value: 'APPROVED', label: 'Aprobado' },
  { value: 'PAID', label: 'Pagado' },
  { value: 'VOIDED', label: 'Anulado' },
];

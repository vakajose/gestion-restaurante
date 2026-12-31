import { DisciplineMode, ShiftCoverageStatus } from './scheduling.models';

export type CompensationMode =
  | 'MANUAL_ONLY'
  | 'FIXED_PERIOD'
  | 'HOURLY'
  | 'FIXED_PER_SHIFT'
  | 'PER_ATTENDEE'
  | 'SUBSCRIPTION_SESSION_SHARE';

export type SessionValuationBasis = 'EFFECTIVE_ATTENDANCES' | 'ASSIGNED_CAPACITY';

export type CompensationPeriodUnit = 'DAILY' | 'WEEKLY' | 'BIWEEKLY' | 'MONTHLY';

export type SettlementStatus = 'DRAFT' | 'APPROVED' | 'PAID' | 'VOIDED';

export type SettlementItemType =
  | 'SHIFT_EVALUATION'
  | 'FIXED_PERIOD'
  | 'MANUAL_ADJUSTMENT'
  | 'MANUAL_BONUS'
  | 'MANUAL_DEDUCTION'
  | 'LEGACY_COMMISSION';

export type MultiAccessCapMode = 'DAILY_BUDGET_SPLIT' | 'UNCAPPED';

export const MULTI_ACCESS_CAP_OPTIONS: { value: MultiAccessCapMode; label: string }[] = [
  { value: 'DAILY_BUDGET_SPLIT', label: 'Repartir cuota diaria entre ingresos del mismo día' },
  { value: 'UNCAPPED', label: 'Sin tope diario (tarifa completa por ingreso)' },
];

export interface CompensationPolicyConfigDto {
  sessionValuationBasis?: SessionValuationBasis | null;
  workingDaysDivisor?: number | null;
  multiAccessCapMode?: MultiAccessCapMode | null;
}

export interface CompensationPolicyDto {
  id: string;
  tenantId: string;
  branchId?: string | null;
  name: string;
  compensationMode: CompensationMode;
  compensationModeLabel: string;
  periodUnit?: CompensationPeriodUnit | null;
  periodUnitLabel?: string | null;
  rateAmount: number;
  config?: CompensationPolicyConfigDto | null;
  active: boolean;
  activeAssignmentsCount: number;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateCompensationPolicyRequest {
  branchId?: string | null;
  name: string;
  compensationMode: CompensationMode;
  periodUnit?: CompensationPeriodUnit | null;
  rateAmount: number;
  config?: CompensationPolicyConfigDto | null;
  notes?: string | null;
}

export type UpdateCompensationPolicyRequest = CreateCompensationPolicyRequest;

export interface StaffPolicyAssignmentDto {
  id: string;
  tenantId: string;
  branchId?: string | null;
  staffMemberId: string;
  staffMemberName: string;
  disciplineId?: string | null;
  disciplineName: string;
  policyId: string;
  policyName: string;
  compensationMode: CompensationMode;
  compensationModeLabel: string;
  periodUnit?: CompensationPeriodUnit | null;
  periodUnitLabel?: string | null;
  rateAmount: number;
  config?: CompensationPolicyConfigDto | null;
  effectiveFrom: string;
  effectiveUntil?: string | null;
  current: boolean;
  notes?: string | null;
  createdAt?: string;
}

export interface AssignStaffPolicyRequest {
  branchId?: string | null;
  staffMemberId: string;
  disciplineId?: string | null;
  policyId: string;
  effectiveFrom?: string | null;
  notes?: string | null;
}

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

export interface PlanSessionBreakdownDto {
  planId?: string | null;
  planName: string;
  planModeLabel: string;
  validAttendances: number;
  uniqueCustomers: number;
  courtesy: boolean;
  catalogFallbackUsed: boolean;
  sessionReferenceValueMin: number;
  sessionReferenceValueMax: number;
  totalSessionValue: number;
  percentageApplied: number;
  calculatedCompensation: number;
}

export interface ShiftPlanBreakdownDto {
  shiftKey: string;
  shiftDate: string;
  timeRangeLabel: string;
  disciplineId?: string | null;
  disciplineName: string;
  policyName: string;
  appliedMode: CompensationMode;
  appliedModeLabel: string;
  validAttendances: number;
  uniqueCustomers: number;
  totalSessionValue: number;
  calculatedCompensation: number;
  overlapWarning: boolean;
  byPlan: PlanSessionBreakdownDto[];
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
  appliedPolicyId?: string | null;
  appliedPolicyName?: string | null;
  appliedPolicyConfig?: CompensationPolicyConfigDto | null;
  appliedRateAmount?: number | null;
  appliedPeriodUnit?: CompensationPeriodUnit | null;
  activeAssignments?: StaffPolicyAssignmentDto[];
  suggestedNextFromDate?: string | null;
  hasOverlappingSettlement?: boolean;
  overlappingSettlementWarning?: string | null;
  totalSessionValue?: number;
  planBreakdown?: PlanSessionBreakdownDto[];
  shiftPlanBreakdown?: ShiftPlanBreakdownDto[];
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
  policyId?: string | null;
  policyName?: string | null;
  appliedMode?: CompensationMode | null;
  appliedModeLabel?: string | null;
  policyConfigSnapshot?: CompensationPolicyConfigDto | null;
  totalSessionValue?: number;
  planBreakdown?: PlanSessionBreakdownDto[];
  shiftPlanBreakdown?: ShiftPlanBreakdownDto[];
}

export interface SettlementManualLineRequest {
  itemType: 'MANUAL_BONUS' | 'MANUAL_DEDUCTION';
  concept: string;
  amount: number;
}

export interface CreateSettlementBatchRequest {
  branchId: string;
  staffMemberId: string;
  periodFrom: string;
  periodTo: string;
  disciplineId?: string | null;
  manualAdjustment?: number | null;
  notes?: string | null;
  markAsPaid?: boolean | null;
  manualLines?: SettlementManualLineRequest[];
}

export interface UpdateSettlementDraftRequest {
  manualAdjustment?: number | null;
  notes?: string | null;
  manualLines?: SettlementManualLineRequest[];
}

export const COMPENSATION_MODE_OPTIONS: { value: CompensationMode; label: string; description: string }[] = [
  {
    value: 'SUBSCRIPTION_SESSION_SHARE',
    label: 'Participación sobre valor de sesión',
    description: 'Calcula el valor referencial de cada sesión según la suscripción del socio y aplica el % del colaborador.',
  },
  {
    value: 'PER_ATTENDEE',
    label: 'Por asistente válido (tarifa fija)',
    description: 'Multiplica un monto fijo en Bs. por cada asistencia válida deduplicada dentro del turno.',
  },
  {
    value: 'HOURLY',
    label: 'Por hora trabajada',
    description: 'Multiplica las horas efectivamente cubiertas en el calendario por la tarifa por hora.',
  },
  {
    value: 'FIXED_PER_SHIFT',
    label: 'Fijo por turno / clase',
    description: 'Asigna una tarifa plana en Bs. por cada turno o clase cubierta sin depender del aforo.',
  },
  {
    value: 'FIXED_PERIOD',
    label: 'Fijo por período',
    description: 'Monto acordado fijo (Diario, Semanal, Quincenal o Mensual) independiente de asistencias.',
  },
  {
    value: 'MANUAL_ONLY',
    label: 'Solo evidencia (decisión manual)',
    description: 'Entrega el respaldo de turnos, horas y asistencias para decidir manualmente el monto final.',
  },
];

export const SESSION_VALUATION_BASIS_OPTIONS: {
  value: SessionValuationBasis;
  label: string;
  description: string;
}[] = [
  {
    value: 'EFFECTIVE_ATTENDANCES',
    label: 'Entre asistencias válidas efectivas (prorrateado)',
    description:
      'En planes por duración, prorratea el costo del plan según los días que caen en el período y lo divide solo entre las asistencias reales del socio.',
  },
  {
    value: 'ASSIGNED_CAPACITY',
    label: 'Entre días o sesiones asignados al plan',
    description:
      'Divide el costo del plan entre la cantidad total de días calendario del plan (o un divisor opcional de días hábiles) para un valor de sesión constante.',
  },
];

export const COMPENSATION_PERIOD_OPTIONS: { value: CompensationPeriodUnit; label: string }[] = [
  { value: 'DAILY', label: 'Diario' },
  { value: 'WEEKLY', label: 'Semanal' },
  { value: 'BIWEEKLY', label: 'Quincenal' },
  { value: 'MONTHLY', label: 'Mensual' },
];

export const SETTLEMENT_STATUS_OPTIONS: { value: SettlementStatus; label: string }[] = [
  { value: 'DRAFT', label: 'Borrador' },
  { value: 'APPROVED', label: 'Pendiente de pago' },
  { value: 'PAID', label: 'Pagado' },
  { value: 'VOIDED', label: 'Anulado' },
];

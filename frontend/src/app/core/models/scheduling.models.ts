export type DisciplineMode = 'DIRECTED_CLASS' | 'OPEN_AREA';
export type SchedulingStatus = 'ACTIVE' | 'INACTIVE';
export type ShiftCoverageStatus = 'SCHEDULED' | 'COVERED' | 'SUBSTITUTED' | 'ABSENT' | 'CANCELLED';

/** Recurso compartido por dos turnos con horarios cruzados. */
export type ShiftOverlapReason = 'COACH_CONFLICT' | 'SPACE_CONFLICT';

export interface DisciplineDto {
  id: string;
  tenantId: string;
  branchId?: string | null;
  branchName?: string | null;
  name: string;
  code?: string | null;
  colorHex: string;
  icon: string;
  disciplineMode: DisciplineMode;
  disciplineModeLabel: string;
  isDefaultOpen: boolean;
  status: SchedulingStatus;
  statusLabel: string;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateDisciplineRequest {
  branchId?: string | null;
  name: string;
  code?: string | null;
  colorHex?: string | null;
  icon?: string | null;
  disciplineMode: DisciplineMode;
  isDefaultOpen: boolean;
  notes?: string | null;
}

export type UpdateDisciplineRequest = CreateDisciplineRequest;

export interface ScheduleSpaceDto {
  id: string;
  tenantId: string;
  branchId: string;
  branchName?: string | null;
  name: string;
  capacity?: number | null;
  status: SchedulingStatus;
  statusLabel: string;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateScheduleSpaceRequest {
  branchId: string;
  name: string;
  capacity?: number | null;
  notes?: string | null;
}

export interface UpdateScheduleSpaceRequest {
  name: string;
  capacity?: number | null;
  notes?: string | null;
}

export interface ShiftTemplateDto {
  id: string;
  tenantId: string;
  branchId: string;
  branchName?: string | null;
  disciplineId: string;
  disciplineName: string;
  disciplineColor: string;
  disciplineMode?: DisciplineMode | null;
  isDefaultOpen: boolean;
  spaceId?: string | null;
  spaceName?: string | null;
  defaultStaffId?: string | null;
  defaultStaffName?: string | null;
  title?: string | null;
  daysOfWeekMask: number;
  dayLabels: string[];
  startTime: string;
  endTime: string;
  effectiveFrom: string;
  effectiveUntil?: string | null;
  active: boolean;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateShiftTemplateRequest {
  branchId: string;
  disciplineId: string;
  spaceId?: string | null;
  defaultStaffId?: string | null;
  title?: string | null;
  daysOfWeekMask: number;
  startTime: string;
  endTime: string;
  effectiveFrom: string;
  effectiveUntil?: string | null;
  notes?: string | null;
}

export interface UpdateShiftTemplateRequest {
  disciplineId: string;
  spaceId?: string | null;
  defaultStaffId?: string | null;
  title?: string | null;
  daysOfWeekMask: number;
  startTime: string;
  endTime: string;
  effectiveFrom: string;
  effectiveUntil?: string | null;
  notes?: string | null;
}

export interface CalendarShiftDto {
  shiftKey: string;
  templateId?: string | null;
  occurrenceId?: string | null;
  branchId: string;
  title: string;
  shiftDate: string;
  startTime: string;
  endTime: string;
  disciplineId: string;
  disciplineName: string;
  disciplineColor: string;
  disciplineMode: DisciplineMode;
  isDefaultOpen: boolean;
  spaceId?: string | null;
  spaceName?: string | null;
  assignedStaffId?: string | null;
  assignedStaffName?: string | null;
  originalStaffId?: string | null;
  originalStaffName?: string | null;
  coverageStatus: ShiftCoverageStatus;
  coverageStatusLabel: string;
  hasOverlap: boolean;
  overlappingCount: number;
  overlapReasons: ShiftOverlapReason[];
  adHoc: boolean;
  notes?: string | null;
}

export interface UpsertShiftOccurrenceRequest {
  branchId?: string | null;
  templateId?: string | null;
  shiftDate: string;
  startTime?: string | null;
  endTime?: string | null;
  disciplineId?: string | null;
  spaceId?: string | null;
  assignedStaffId?: string | null;
  coverageStatus: ShiftCoverageStatus;
  notes?: string | null;
}

export const DISCIPLINE_MODE_OPTIONS: { value: DisciplineMode; label: string }[] = [
  { value: 'DIRECTED_CLASS', label: 'Clase dirigida' },
  { value: 'OPEN_AREA', label: 'Área abierta' },
];

export const COVERAGE_STATUS_OPTIONS: { value: ShiftCoverageStatus; label: string }[] = [
  { value: 'SCHEDULED', label: 'Programado' },
  { value: 'COVERED', label: 'Cubierto' },
  { value: 'SUBSTITUTED', label: 'Suplencia' },
  { value: 'ABSENT', label: 'Ausencia' },
  { value: 'CANCELLED', label: 'Cancelado' },
];

export const WEEKDAY_BITS: { bit: number; shortLabel: string; fullLabel: string }[] = [
  { bit: 1, shortLabel: 'Lun', fullLabel: 'Lunes' },
  { bit: 2, shortLabel: 'Mar', fullLabel: 'Martes' },
  { bit: 4, shortLabel: 'Mié', fullLabel: 'Miércoles' },
  { bit: 8, shortLabel: 'Jue', fullLabel: 'Jueves' },
  { bit: 16, shortLabel: 'Vie', fullLabel: 'Viernes' },
  { bit: 32, shortLabel: 'Sáb', fullLabel: 'Sábado' },
  { bit: 64, shortLabel: 'Dom', fullLabel: 'Domingo' },
];

const OVERLAP_REASON_LABELS: Record<ShiftOverlapReason, string> = {
  COACH_CONFLICT: 'colaborador',
  SPACE_CONFLICT: 'salón',
};

/** Lo que el turno comparte con otro del mismo horario: "colaborador", "salón" o ambos. */
export function overlapReasonLabel(shift: Pick<CalendarShiftDto, 'overlapReasons'>): string {
  return shift.overlapReasons.map((reason) => OVERLAP_REASON_LABELS[reason]).join(' y ');
}

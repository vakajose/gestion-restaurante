export type AttributionStep = 'OPERATOR_OVERRIDE' | 'PREFERRED_SCHEDULE_MATCH' | 'PRIORITY_CASCADE';
export type OrderingMode = 'PLAN_PRIORITY_FIRST' | 'CHRONOLOGICAL_ORDER';
export type AttributionSource = 'AUTO_SINGLE_PLAN' | 'OPERATOR_OVERRIDE' | 'PREFERRED_SCHEDULE' | 'PRIORITY_CASCADE';
export type DisciplineScheduleMode = 'OPEN' | 'REFERENTIAL';

export interface AttributionRule {
  chain: AttributionStep[];
  ordering: OrderingMode;
  preMinutes: number;
  /** Vacío: se acepta durante toda la clase. */
  postMinutes: number | null;
  allowCashier: boolean;
}

export interface PlanDiscipline {
  disciplineId: string;
  spaceId?: string | null;
  scheduleMode: DisciplineScheduleMode;
  dailyLimit?: number | null;
  revenueWeightPct: number;
}

export interface ContractSchedule {
  disciplineId: string;
  shiftTemplateId?: string | null;
  from?: string | null;
  to?: string | null;
  daysOfWeek: string[];
  spaceId?: string | null;
}

export interface VisitReview {
  attendanceId: string;
  checkedInAt: string;
  customerId?: string | null;
  source: AttributionSource | null;
  disciplineIds: string[];
  options: { disciplineId: string; name: string }[];
  notes?: string | null;
  adjustable: boolean;
  /** Cae en un período ya pagado: se puede ver pero no cambiar. */
  paid: boolean;
}

export const ATTRIBUTION_STEP_LABELS: Record<AttributionStep, string> = {
  OPERATOR_OVERRIDE: 'Asignación manual del operador',
  PREFERRED_SCHEDULE_MATCH: 'Horario habitual del contrato',
  PRIORITY_CASCADE: 'Prioridad automática de disciplinas',
};

export const ATTRIBUTION_SOURCE_DETAIL: Record<AttributionSource, string> = {
  AUTO_SINGLE_PLAN: 'Automático (plan de una disciplina)',
  OPERATOR_OVERRIDE: 'Ajustado por operador',
  PREFERRED_SCHEDULE: 'Asignado automáticamente: coincide con su horario habitual',
  PRIORITY_CASCADE: 'Asignado automáticamente: prioridad de disciplinas',
};

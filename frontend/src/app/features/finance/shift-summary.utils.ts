import { CashShiftDto } from '../../core/models/finance.models';

/** Todo lo vendido en el turno, por cualquier medio. */
export function shiftSales(shift: CashShiftDto): number {
  return (shift.totalCashSales || 0) + (shift.totalCardSales || 0) + (shift.totalOtherSales || 0);
}

/** En revisión y sin diferencia: se puede consolidar sin nota. */
export function isBalancedInReview(shift: CashShiftDto): boolean {
  return shift.status === 'IN_REVIEW' && shift.difference === 0;
}

/** Turnos que impiden cerrar la jornada (especificación §3.9). */
export function isUnfinished(shift: CashShiftDto): boolean {
  return shift.status === 'OPEN' || shift.status === 'CLOSING' || shift.status === 'RETURNED';
}

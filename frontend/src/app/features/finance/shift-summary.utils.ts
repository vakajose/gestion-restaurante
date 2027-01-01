import { CashShiftDto } from '../../core/models/finance.models';

/** Todo lo vendido en el turno, por cualquier medio. */
export function shiftSales(shift: CashShiftDto): number {
  return (shift.totalCashSales || 0) + (shift.totalCardSales || 0) + (shift.totalOtherSales || 0);
}

/** El mostrador contado no coincide en algún producto. */
export function counterDiffers(shift: CashShiftDto): boolean {
  return (shift.counter?.productsWithDifference ?? 0) > 0;
}

export function counterSummary(shift: CashShiftDto): string {
  const products = shift.counter?.productsWithDifference;
  if (products === null || products === undefined) return shift.counter ? 'Sin contar' : '—';
  return products === 0 ? 'Cuadrado' : `${products} producto(s) con diferencia`;
}

/** En revisión y sin diferencia en caja ni mostrador: se puede consolidar sin nota. */
export function isBalancedInReview(shift: CashShiftDto): boolean {
  return shift.status === 'IN_REVIEW' && shift.difference === 0 && !counterDiffers(shift);
}

/** Turnos que impiden cerrar la jornada (especificación §3.9). */
export function isUnfinished(shift: CashShiftDto): boolean {
  return shift.status === 'OPEN' || shift.status === 'CLOSING' || shift.status === 'RETURNED';
}

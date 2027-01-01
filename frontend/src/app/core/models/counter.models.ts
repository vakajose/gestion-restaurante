export type CounterStatus = 'PENDING' | 'CONFIRMED' | 'RETURNED';

/** Cuadre de mostrador tal como viaja con el turno. */
export interface CounterStateDto {
  status: CounterStatus;
  verified: boolean;
  productsWithDifference?: number | null;
  cashierNotes?: string | null;
  returnReason?: string | null;
}

/** Lo que el conteo ciego no deja ver llega vacío. */
export interface CounterCountLineDto {
  itemId: string;
  code: string;
  name: string;
  unit: string;
  openingQuantity: number | null;
  openingDifference: number | null;
  countedQuantity: number | null;
  zeroReason: string | null;
  expectedQuantity: number | null;
  difference: number | null;
}

export interface CounterCountDto {
  shiftId: string;
  counterName: string;
  shiftStatus: string;
  verifiedAt: string | null;
  lines: CounterCountLineDto[];
}

/** Un producto mientras se anota. */
export interface CounterEntry {
  itemId: string;
  code: string;
  name: string;
  unit: string;
  quantity: number | null;
  zeroReason: string;
}

export interface CounterEntryRequest {
  itemId: string;
  quantity: number | null;
  zeroReason?: string;
}

export function toCounterEntries(count: CounterCountDto, quantity: (line: CounterCountLineDto) => number | null): CounterEntry[] {
  return count.lines.map((line) => ({
    itemId: line.itemId,
    code: line.code,
    name: line.name,
    unit: line.unit,
    quantity: quantity(line),
    zeroReason: line.zeroReason ?? '',
  }));
}

export function toCounterRequest(entries: CounterEntry[]): CounterEntryRequest[] {
  return entries.map((entry) => ({
    itemId: entry.itemId,
    quantity: entry.quantity,
    zeroReason: entry.quantity === 0 ? entry.zeroReason.trim() || undefined : undefined,
  }));
}

/** Anotado y, si es cero, con su motivo. */
export function isCounted(entry: CounterEntry): boolean {
  return typeof entry.quantity === 'number' && entry.quantity >= 0 && (entry.quantity !== 0 || entry.zeroReason.trim().length > 0);
}

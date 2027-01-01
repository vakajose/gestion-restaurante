export type InitialStockMode = 'LAST_CLOSE' | 'REPLENISH' | 'ALL_STOCK';

export interface ReplenishmentLineDto {
  itemId: string;
  code: string;
  name: string;
  unit: string;
  onCounter: number;
  /** Completar hasta. */
  target: number;
  available: number;
  toMove: number;
  insufficient: boolean;
}

export interface ReplenishmentCounterDto {
  counterId: string;
  name: string;
  lines: ReplenishmentLineDto[];
}

export interface ReplenishmentPreviewDto {
  mode: InitialStockMode;
  summaryThreshold: number;
  counters: ReplenishmentCounterDto[];
}

export interface ReplenishmentRunDto {
  status: 'PENDING' | 'DONE' | 'SKIPPED';
  decidedByName?: string | null;
  decidedAt?: string | null;
  products: number;
  units: number;
}

export interface ReplenishmentConfigLineDto {
  itemId: string;
  code: string;
  name: string;
  unit: string;
  target: number | null;
  onCounter: number;
  inStorage: number;
}

export interface ReplenishmentConfigDto {
  saved: boolean;
  lines: ReplenishmentConfigLineDto[];
}

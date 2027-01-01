export type WarehouseType = 'COUNTER' | 'STORAGE';

export interface WarehouseDto {
  id: string;
  branchId: string;
  name: string;
  type: WarehouseType;
  /** Las ventas descuentan de este lugar. */
  defaultSalesPoint: boolean;
  active: boolean;
}

export interface StoredLotDto {
  lotCode: string;
  expirationDate?: string | null;
  quantity: number;
}

export interface StoredProductDto {
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  quantity: number;
  lots: StoredLotDto[];
}

export interface StockTransferRequest {
  clientTransferId: string;
  sourceWarehouseId: string;
  destinationWarehouseId: string;
  lines: { inventoryItemId: string; quantity: number }[];
  notes?: string;
}

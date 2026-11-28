export interface StockBalanceDto {
  id?: string;
  ingredientId: string;
  ingredientName: string;
  unitOfMeasure: string;
  currentQuantity: number;
  averageUnitCost: number;
  totalValue: number;
  minStockAlert: number;
  isLowStock: boolean;
  lastUpdated: string;
}

export interface KardexMovementDto {
  id: string;
  ingredientId?: string | null;
  inventoryItemId?: string | null;
  ingredientName: string;
  unitOfMeasure: string;
  movementType:
    | 'SALE_OUT'
    | 'SALE_CONSUMPTION'
    | 'PURCHASE_IN'
    | 'WASTE_ADJUSTMENT'
    | 'TRANSFER_IN'
    | 'TRANSFER_OUT'
    | 'INITIAL_INVENTORY'
    | 'INITIAL_STOCK'
    | 'PHYSICAL_COUNT_ADJUSTMENT'
    | 'CANCELLATION_REVERSAL';
  quantity: number;
  unitCost: number;
  totalCost: number;
  balanceQuantity: number;
  referenceId?: string;
  movementDate: string;
  createdBy?: string;
}

export interface StockAdjustmentRequest {
  ingredientId: string;
  newQuantity: number;
  unitCost?: number;
  reason?: string;
}

export interface InitialStockRequest {
  ingredientId: string;
  quantity: number;
  unitCost: number;
}

export type InventoryItemType = 'RAW' | 'PRE_ELABORATED' | 'FINISHED_GOOD';
export type CatalogTargetMode = 'INVENTORY_ONLY' | 'DIRECT_SELLABLE' | 'RAW_MATERIAL';

export interface InventoryItemDto {
  id: string;
  tenantId?: string;
  branchId?: string | null;
  code: string;
  name: string;
  unit: string;
  itemType: InventoryItemType;
  baseUnitCost: number;
  currentStock: number;
  minStock: number;
  isActive: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export type InventoryItem = InventoryItemDto;

export interface CreateInventoryItemRequest {
  branchId?: string | null;
  code?: string | null;
  name: string;
  unit: string;
  itemType?: InventoryItemType;
  baseUnitCost?: number | null;
  currentStock?: number | null;
  minStock?: number | null;
  isActive?: boolean;
  catalogTarget?: CatalogTargetMode;
  catalogCategoryId?: string | null;
  catalogSalePrice?: number | null;
}

export interface UpdateInventoryItemRequest {
  branchId?: string | null;
  code?: string | null;
  name: string;
  unit: string;
  itemType?: InventoryItemType;
  baseUnitCost?: number | null;
  currentStock?: number | null;
  minStock?: number | null;
  isActive?: boolean;
  catalogTarget?: CatalogTargetMode;
  catalogCategoryId?: string | null;
  catalogSalePrice?: number | null;
}

export type BatchLoadDocumentType = 'INVOICE' | 'RECEIPT' | 'INTERNAL_ENTRY' | string;

export interface InventoryBatchLoadItemDto {
  id: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  quantity: number;
  totalCost: number;
  unitCost: number;
  kardexMovementId?: string | null;
}

export interface InventoryBatchLoadDto {
  id: string;
  tenantId?: string;
  branchId: string;
  documentType: BatchLoadDocumentType;
  documentNumber?: string | null;
  supplierName?: string | null;
  notes?: string | null;
  totalAmount: number;
  itemCount: number;
  loadedBy?: string | null;
  createdAt: string;
  items: InventoryBatchLoadItemDto[];
}

export type InventoryBatchLoad = InventoryBatchLoadDto;

export interface BatchLoadItemRequest {
  inventoryItemId?: string | null;
  itemCode?: string | null;
  quantity: number;
  totalCost?: number | null;
  unitCost?: number | null;
  catalogTarget?: CatalogTargetMode;
  catalogCategoryId?: string | null;
  catalogSalePrice?: number | null;
}

export interface CreateInventoryBatchLoadRequest {
  branchId?: string | null;
  documentType: BatchLoadDocumentType;
  documentNumber?: string | null;
  supplierName?: string | null;
  notes?: string | null;
  items: BatchLoadItemRequest[];
}

export interface InventoryPageResponse<T> {
  content: T[];
  totalElements?: number;
  totalPages?: number;
  number?: number;
  size?: number;
  page?: {
    totalElements: number;
    totalPages: number;
    number: number;
    size: number;
  };
}

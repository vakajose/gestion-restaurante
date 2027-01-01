export type InventoryItemType = 'RAW' | 'PRE_ELABORATED' | 'FINISHED_GOOD';
export type InventoryItemNature =
  | 'MERCHANDISE'
  | 'RAW_MATERIAL'
  | 'PACKAGING'
  | 'OPERATIONAL_SUPPLY';
export type RotationPolicy = 'NONE' | 'FEFO' | 'FIFO';
export type InventoryLotStatus = 'ACTIVE' | 'EXHAUSTED' | 'EXPIRED' | 'BLOCKED' | string;
export type InventoryCountStatus = 'DRAFT' | 'APPLIED' | 'CANCELLED';
export type MovementReason =
  | 'OPERATIONAL_CONSUMPTION'
  | 'EXPIRED_WRITE_OFF'
  | 'WASTE_DAMAGE'
  | 'INTERNAL_CAPITALIZATION'
  | 'FOUND_SURPLUS'
  | 'SUPPLIER_BONUS';
export type CatalogTargetMode = 'INVENTORY_ONLY' | 'DIRECT_SELLABLE';
export type BatchLoadDocumentType = 'INVOICE' | 'RECEIPT' | 'INTERNAL' | 'INTERNAL_ENTRY' | string;

export interface InventoryCategoryDto {
  id: string;
  tenantId?: string;
  parentId?: string | null;
  code: string;
  name: string;
  materializedPath: string;
  depth: number;
  sortOrder: number;
  defaultItemNature?: InventoryItemNature | null;
  defaultTrackLots?: boolean | null;
  defaultTrackExpiration?: boolean | null;
  defaultExpiryAlertDays?: number | null;
  skuPrefix?: string | null;
  accountAssetCode?: string | null;
  accountCogsCode?: string | null;
  accountExpenseCode?: string | null;
  isActive: boolean;
  effectiveItemNature?: InventoryItemNature | null;
  effectiveTrackLots: boolean;
  effectiveTrackExpiration: boolean;
  effectiveExpiryAlertDays: number;
  effectiveSkuPrefix?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateInventoryCategoryRequest {
  parentId?: string | null;
  code: string;
  name: string;
  sortOrder?: number | null;
  defaultItemNature?: InventoryItemNature | null;
  defaultTrackLots?: boolean | null;
  defaultTrackExpiration?: boolean | null;
  defaultExpiryAlertDays?: number | null;
  skuPrefix?: string | null;
  accountAssetCode?: string | null;
  accountCogsCode?: string | null;
  accountExpenseCode?: string | null;
  isActive?: boolean | null;
}

export interface UpdateInventoryCategoryRequest {
  parentId?: string | null;
  code?: string | null;
  name: string;
  sortOrder?: number | null;
  defaultItemNature?: InventoryItemNature | null;
  defaultTrackLots?: boolean | null;
  defaultTrackExpiration?: boolean | null;
  defaultExpiryAlertDays?: number | null;
  skuPrefix?: string | null;
  accountAssetCode?: string | null;
  accountCogsCode?: string | null;
  accountExpenseCode?: string | null;
  isActive?: boolean | null;
}

export interface StockBalanceDto {
  id?: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  categoryId?: string | null;
  categoryName?: string | null;
  itemNature?: InventoryItemNature | null;
  currentQuantity: number;
  averageUnitCost: number;
  totalValue: number;
  minStock: number;
  isLowStock: boolean;
  availableNonExpiredQuantity?: number;
  expiredQuantity?: number;
  expiringSoonQuantity?: number;
  activeLotsCount?: number;
  lastUpdated: string;
}

export interface KardexMovementDto {
  id: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  movementType: string;
  movementReason?: string | null;
  quantity: number;
  unitCost: number;
  totalCost: number;
  balanceQuantity: number;
  lotId?: string | null;
  lotCode?: string | null;
  notes?: string | null;
  referenceId?: string | null;
  movementDate: string;
  warehouseName?: string | null;
  createdBy?: string | null;
}

export interface StockAdjustmentRequest {
  inventoryItemId: string;
  newQuantity: number;
  unitCost?: number;
  reason?: string;
}

export interface InitialStockRequest {
  inventoryItemId: string;
  quantity: number;
  unitCost: number;
  lotCode?: string | null;
  expirationDate?: string | null;
}

export interface StockAdjustmentTypedRequest {
  branchId?: string | null;
  inventoryItemId: string;
  reason: MovementReason;
  quantity: number;
  lotId?: string | null;
  lotCode?: string | null;
  expirationDate?: string | null;
  unitCost?: number | null;
  notes?: string | null;
}

export interface StockAdjustmentResponseDto {
  branchId: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  reason: MovementReason;
  movementType: string;
  quantityAdjusted: number;
  newBranchStock: number;
  averageUnitCost: number;
  kardexMovementIds: string[];
  affectedLotIds: string[];
  warnings: string[];
}

export interface InventoryItemDto {
  id: string;
  tenantId?: string;
  branchId?: string | null;
  categoryId?: string | null;
  categoryName?: string | null;
  code: string;
  barcode?: string | null;
  name: string;
  unit: string;
  itemType: InventoryItemType;
  itemNature?: InventoryItemNature;
  trackLots?: boolean;
  trackExpiration?: boolean;
  rotationPolicy?: RotationPolicy;
  expiryAlertDays?: number | null;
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
  categoryId?: string | null;
  code?: string | null;
  barcode?: string | null;
  name: string;
  unit: string;
  itemType?: InventoryItemType;
  itemNature?: InventoryItemNature;
  trackLots?: boolean;
  trackExpiration?: boolean;
  rotationPolicy?: RotationPolicy;
  expiryAlertDays?: number | null;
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
  categoryId?: string | null;
  code?: string | null;
  barcode?: string | null;
  name: string;
  unit: string;
  itemType?: InventoryItemType;
  itemNature?: InventoryItemNature;
  trackLots?: boolean;
  trackExpiration?: boolean;
  rotationPolicy?: RotationPolicy;
  expiryAlertDays?: number | null;
  baseUnitCost?: number | null;
  minStock?: number | null;
  isActive?: boolean;
}

export interface InventoryItemPackagingDto {
  id: string;
  tenantId?: string;
  inventoryItemId: string;
  name: string;
  factorToBase: number;
  barcode?: string | null;
  isDefaultPurchase: boolean;
  isActive: boolean;
  createdAt?: string;
  updatedAt?: string;
}

export interface SaveInventoryPackagingRequest {
  name: string;
  factorToBase: number;
  barcode?: string | null;
  isDefaultPurchase?: boolean;
  isActive?: boolean;
}

export interface InventoryLotDto {
  id: string;
  tenantId?: string;
  branchId: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  lotCode: string;
  receivedDate: string;
  expirationDate?: string | null;
  daysToExpiration?: number | null;
  expirySemaphore: 'EXPIRED' | 'WARNING' | 'OK' | 'NO_EXPIRY' | string;
  unitCost: number;
  initialQuantity: number;
  currentQuantity: number;
  status: InventoryLotStatus;
  batchLoadId?: string | null;
  createdAt?: string;
}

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
  packagingId?: string | null;
  lotCode?: string | null;
  expirationDate?: string | null;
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

export interface BulkOnboardingRowRequest {
  rowNumber: number;
  code?: string | null;
  barcode?: string | null;
  name: string;
  categoryCode?: string | null;
  itemNature?: string | null;
  unit: string;
  trackLots?: boolean | null;
  trackExpiration?: boolean | null;
  expiryAlertDays?: number | null;
  minStock?: number | null;
  initialStock?: number | null;
  unitCost?: number | null;
  lotCode?: string | null;
  expirationDate?: string | null;
  packagingName?: string | null;
  packagingFactor?: number | null;
  packagingBarcode?: string | null;
  publishToCatalog?: boolean | null;
  catalogCategory?: string | null;
  catalogSalePrice?: number | null;
}

export interface BulkOnboardingRowValidationDto {
  rowNumber: number;
  code?: string | null;
  name?: string | null;
  valid: boolean;
  resolvedCategoryId?: string | null;
  resolvedItemNature?: InventoryItemNature | null;
  errors: string[];
  warnings: string[];
}

export interface BulkOnboardingValidateResponse {
  totalRows: number;
  validRows: number;
  invalidRows: number;
  canCommit: boolean;
  rows: BulkOnboardingRowValidationDto[];
}

export interface BulkOnboardingCommitRequest {
  clientBatchId: string;
  branchId?: string | null;
  rows: BulkOnboardingRowRequest[];
}

export interface BulkOnboardingCommitResponse {
  clientBatchId: string;
  alreadyProcessed: boolean;
  createdItemsCount: number;
  createdPackagingsCount: number;
  stockInitializedCount: number;
  batchLoadId?: string | null;
  createdItemIds: string[];
}

export interface CountPreviewLineRequest {
  inventoryItemId: string;
  lotId?: string | null;
  countedQuantity: number;
  notes?: string | null;
}

export interface CountPreviewRequest {
  branchId?: string | null;
  categoryId?: string | null;
  notes?: string | null;
  lines: CountPreviewLineRequest[];
}

export interface CountApplyRequest {
  sessionId?: string | null;
  branchId?: string | null;
  categoryId?: string | null;
  notes?: string | null;
  lines: CountPreviewLineRequest[];
}

export interface InventoryCountLineDto {
  id?: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  unit: string;
  lotId?: string | null;
  lotCode?: string | null;
  systemQuantity: number;
  countedQuantity: number;
  varianceQuantity: number;
  unitCostSnapshot: number;
  varianceValue: number;
  kardexMovementId?: string | null;
  notes?: string | null;
}

export interface InventoryCountSessionDto {
  id: string;
  tenantId?: string;
  branchId: string;
  sessionCode: string;
  categoryId?: string | null;
  categoryName?: string | null;
  status: InventoryCountStatus;
  notes?: string | null;
  totalItemsCounted: number;
  totalVarianceValue: number;
  createdBy?: string | null;
  appliedBy?: string | null;
  createdAt: string;
  appliedAt?: string | null;
  lines: InventoryCountLineDto[];
}

export interface InventoryLotReportRowDto {
  lotId: string;
  branchId: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  categoryName?: string | null;
  itemNature?: InventoryItemNature | null;
  unit: string;
  lotCode: string;
  receivedDate: string;
  expirationDate?: string | null;
  daysToExpiration?: number | null;
  expirySemaphore: 'EXPIRED' | 'WARNING' | 'OK' | 'NO_EXPIRY' | string;
  currentQuantity: number;
  lotUnitCost: number;
  wacUnitCost: number;
  lotTotalValue: number;
  wacTotalValue: number;
  status: InventoryLotStatus;
}

export interface InventoryLotReportDto {
  branchId?: string | null;
  totalActiveLots: number;
  expiredLotsCount: number;
  expiredValue: number;
  expiringSoonCount: number;
  expiringSoonValue: number;
  totalLotValuation: number;
  totalWacValuation: number;
  lots: InventoryLotReportRowDto[];
}

export interface InventoryMovementReportRowDto {
  movementId: string;
  branchId: string;
  inventoryItemId: string;
  itemCode: string;
  itemName: string;
  categoryName?: string | null;
  itemNature?: InventoryItemNature | null;
  unit: string;
  lotId?: string | null;
  lotCode?: string | null;
  movementType: string;
  movementReason?: string | null;
  quantity: number;
  unitCost: number;
  totalCost: number;
  balanceQuantity: number;
  referenceId?: string | null;
  notes?: string | null;
  movementDate: string;
  createdBy?: string | null;
}

export interface InventoryMovementReportDto {
  branchId?: string | null;
  fromInclusive: string;
  toExclusive: string;
  purchasesTotalValue: number;
  posSalesTotalValue: number;
  operationalConsumptionTotalValue: number;
  wasteAndExpiredTotalValue: number;
  countAdjustmentNetValue: number;
  otherTotalValue: number;
  movements: InventoryMovementReportRowDto[];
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

export const INVENTORY_NATURE_OPTIONS: { value: InventoryItemNature; label: string; shortLabel: string }[] = [
  { value: 'MERCHANDISE', label: 'Mercadería / Producto Terminado', shortLabel: 'Mercadería' },
  { value: 'RAW_MATERIAL', label: 'Insumo / Materia Prima', shortLabel: 'Insumos' },
  { value: 'PACKAGING', label: 'Empaque / Descartable', shortLabel: 'Empaques' },
  { value: 'OPERATIONAL_SUPPLY', label: 'Suministro Operativo', shortLabel: 'Suministros' },
];

export function getInventoryNatureLabel(nature?: InventoryItemNature | null): string {
  switch (nature) {
    case 'MERCHANDISE':
      return 'Mercadería';
    case 'RAW_MATERIAL':
      return 'Insumo';
    case 'PACKAGING':
      return 'Empaque';
    case 'OPERATIONAL_SUPPLY':
      return 'Suministro Op.';
    default:
      return 'General';
  }
}

export const MOVEMENT_REASON_OPTIONS: {
  value: MovementReason;
  direction: 'OUT' | 'IN';
  label: string;
  description: string;
}[] = [
  {
    value: 'OPERATIONAL_CONSUMPTION',
    direction: 'OUT',
    label: 'Consumo Operativo Interno',
    description: 'Magnesio, carbón, limpieza, papelería o uso de sala.',
  },
  {
    value: 'EXPIRED_WRITE_OFF',
    direction: 'OUT',
    label: 'Baja por Vencimiento',
    description: 'Descarga exclusiva de lotes caducados bloqueados.',
  },
  {
    value: 'WASTE_DAMAGE',
    direction: 'OUT',
    label: 'Merma, Rotura o Daño',
    description: 'Envase roto, derrame o pérdida física.',
  },
  {
    value: 'INTERNAL_CAPITALIZATION',
    direction: 'OUT',
    label: 'Uso Interno / Activo Fijo',
    description: 'Retiro de mercadería para equipamiento propio.',
  },
  {
    value: 'FOUND_SURPLUS',
    direction: 'IN',
    label: 'Alta por Sobrante',
    description: 'Unidades encontradas en almacén fuera de conteo masivo.',
  },
  {
    value: 'SUPPLIER_BONUS',
    direction: 'IN',
    label: 'Bonificación / Muestra Gratis',
    description: 'Unidades sin costo entregadas por proveedor (costo 0).',
  },
];

export type PendingDeductionStatus = 'RETRYING' | 'NEEDS_ATTENTION' | 'COVERED_BY_COUNT';

/** Venta que no descontó stock. `countedAt` solo existe si la cubrió un conteo posterior. */
export interface PendingDeductionDto {
  ticketNumber: string;
  soldAt: string;
  products: string;
  status: PendingDeductionStatus;
  countedAt: string | null;
}

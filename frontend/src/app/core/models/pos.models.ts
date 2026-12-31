import { ModifierGroupDto } from './catalog.models';

export type PaymentMethod = 'CASH' | 'CARD' | 'QR' | 'TRANSFER';

export interface OrderPaymentDto {
  paymentMethod: PaymentMethod;
  amount: number;
}

export type OrderType = 'DINE_IN' | 'TAKEOUT' | 'DELIVERY' | 'SCHEDULED_PICKUP';

export type OrderModeVisibility = 'ALWAYS' | 'PHYSICAL_ITEMS_ONLY' | 'HIDDEN';

export type CancellationReason =
  | 'CUSTOMER_RETRACTED'
  | 'TYPING_ERROR'
  | 'KITCHEN_ISSUE'
  | 'QUALITY_COMPLAINT'
  | 'DUPLICATE_ORDER';

export type RefundMethod = 'CASH' | 'DIGITAL';

/** De dónde sale una devolución digital; lo elige quien autoriza. */
export type DigitalRefundSource = 'BUSINESS_ACCOUNT' | 'EXTERNAL';

export const CANCELLATION_REASON_LABELS: Record<CancellationReason, string> = {
  CUSTOMER_RETRACTED: 'Desistimiento del cliente',
  TYPING_ERROR: 'Error de digitación',
  KITCHEN_ISSUE: 'Falla de preparación o sin stock',
  QUALITY_COMPLAINT: 'Reclamo de calidad',
  DUPLICATE_ORDER: 'Venta duplicada',
};

export function cancellationReasonLabel(reason?: string | null): string {
  return CANCELLATION_REASON_LABELS[reason as CancellationReason] ?? 'Anulación de venta';
}

export type CancellationPolicyType = 'KITCHEN_PREP_CHECK' | 'RESTOCK_OR_DAMAGE' | 'NO_PHYSICAL_IMPACT';
export type CancellationStockDispositionType = 'WASTE' | 'RESTOCK' | 'NONE';

export interface CancelOrderRequest {
  cancellationReason: CancellationReason | string;
  cancellationNotes?: string;
  refundMethod: RefundMethod | string;
  refundSource?: DigitalRefundSource;
  wasPrepared: boolean;
  supervisorPin?: string;
  authorizationRequestId?: string;
  cancellationPolicy?: CancellationPolicyType;
  stockDisposition?: CancellationStockDispositionType;
}

export type SyncStatus = 'PENDING' | 'SYNCED' | 'FAILED';

export interface SelectedModifierRequest {
  modifierId: string;
  modifierName: string;
  name?: string;
  additionalPrice: number;
  unitPrice?: number;
  inventoryItemId?: string | null;
  quantityConsumed?: number;
}

export interface OrderItemSelectionRequest {
  slotLabel: string;
  selectedDishId: string;
  selectedDishName?: string;
  quantity: number;
  priceAdjustment?: number;
}

export interface OrderItemSelectionDto {
  id?: string;
  slotLabel: string;
  selectedDishId: string;
  selectedDishName: string;
  quantity: number;
  priceAdjustment?: number;
}

export interface LocalOrderItem {
  dishId: string | null;
  dishName?: string;
  quantity: number;
  unitPrice: number;
  subtotal?: number;
  notes?: string;
  comboId?: string | null;
  dailyMenuId?: string | null;
  componentDishIds?: string[];
  selections?: OrderItemSelectionRequest[];
  discountAmount?: number;
  selectedModifiers?: SelectedModifierRequest[];
  modifiers?: SelectedModifierRequest[];
}

export interface CreateOrderItemRequest {
  dishId: string | null;
  quantity: number;
  unitPrice: number;
  notes?: string;
  comboId?: string | null;
  dailyMenuId?: string | null;
  componentDishIds?: string[];
  selections?: OrderItemSelectionRequest[];
  discountAmount?: number;
  selectedModifiers?: SelectedModifierRequest[];
  originalUnitPrice?: number;
  discountType?: string;
  discountValue?: number;
  priceOverridden?: boolean;
  appliedRuleId?: string | null;
}

export interface CreateOrderRequest {
  clientTransactionId?: string;
  branchId: string;
  cashShiftId?: string | null;
  paymentMethod: PaymentMethod | string;
  payments?: OrderPaymentDto[];
  notes?: string;
  items: CreateOrderItemRequest[];
  appliedPromotionId?: string | null;
  orderType?: OrderType;
  customerName?: string;
  customerPhone?: string;
  deliveryAddress?: string;
  deliveryFee?: number;
  deliveryNotes?: string;
  cancellationReason?: string;
  cancellationNotes?: string;
  cancelledAt?: string;
  cancelledBy?: string;
  cancellationAuthorizedBy?: string;
  refundMethod?: string;
  wastePolicyApplied?: string;
  subtotalBeforeDiscounts?: number;
  itemDiscountsTotal?: number;
  orderDiscountType?: string;
  orderDiscountValue?: number;
  orderDiscountAmount?: number;
  appliedRuleIds?: string;
  priceOverridden?: boolean;
  priceOverrideBy?: string;
  customerId?: string | null;
}

export interface OrderItemDto {
  id?: string;
  dishId?: string | null;
  dishName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
  notes?: string;
  discountAmount?: number;
  comboId?: string | null;
  dailyMenuId?: string | null;
  modifiers?: SelectedModifierRequest[];
  selections?: OrderItemSelectionDto[];
  originalUnitPrice?: number;
  discountType?: string;
  discountValue?: number;
  priceOverridden?: boolean;
  appliedRuleId?: string | null;
}

export interface OrderDto {
  id: string;
  tenantId?: string;
  branchId: string;
  cashShiftId?: string | null;
  cashierId?: string | null;
  cashierName?: string;
  ticketNumber: string;
  orderStatus: string;
  paymentMethod: PaymentMethod | 'MIXED' | string;
  payments?: OrderPaymentDto[];
  totalAmount: number;
  clientTransactionId?: string;
  notes?: string;
  createdAt: string;
  closedAt?: string;
  items: OrderItemDto[];
  orderType?: OrderType;
  customerName?: string;
  customerPhone?: string;
  deliveryAddress?: string;
  deliveryFee?: number;
  deliveryNotes?: string;
  cancellationReason?: string;
  cancellationNotes?: string;
  cancelledAt?: string;
  cancelledBy?: string;
  cancellationAuthorizedBy?: string;
  refundMethod?: string;
  wastePolicyApplied?: string;
  subtotalBeforeDiscounts?: number;
  itemDiscountsTotal?: number;
  orderDiscountType?: string;
  orderDiscountValue?: number;
  orderDiscountAmount?: number;
  appliedRuleIds?: string;
  priceOverrideBy?: string;
  priceOverridden?: boolean;
  customerId?: string | null;
  receiptPrintCount?: number;
  lastPrintedAt?: string | null;
  amountTendered?: number;
  changeAmount?: number;
}

export interface SyncOrdersRequest {
  orders: CreateOrderRequest[];
}

export interface SyncOrdersResponse {
  syncedOrders: OrderDto[];
  totalReceived: number;
  totalProcessed: number;
}

export interface CartItem {
  dishId: string;
  code: string;
  name: string;
  unitPrice: number;
  quantity: number;
  subtotal: number;
  notes?: string;
  comboId?: string | null;
  dailyMenuId?: string | null;
  componentDishIds?: string[];
  selections?: OrderItemSelectionRequest[];
  isCombo?: boolean;
  discountAmount?: number;
  selectedModifiers?: SelectedModifierRequest[];
  originalUnitPrice?: number;
  discountType?: 'NONE' | 'FIXED' | 'PERCENTAGE';
  discountValue?: number;
  priceOverridden?: boolean;
  appliedRuleId?: string | null;
  baseWarehouseCost?: number | null;
  itemType?: 'PHYSICAL_PRODUCT' | 'SERVICE';
}

export interface PendingOrderEntity {
  localId?: number;
  clientTransactionId: string;
  tenantId?: string;
  branchId?: string;
  syncStatus: SyncStatus;
  createdAt: string;
  orderData: CreateOrderRequest;
  ticketNumber?: string;
  totalAmount?: number;
  errorMessage?: string;
}

export interface CachedCategory {
  id: string;
  name: string;
  icon?: string | null;
  sortOrder: number;
}

export interface CachedProduct {
  id: string;
  categoryId: string;
  code: string;
  name: string;
  description?: string | null;
  salePrice: number;
  isAvailable: boolean;
  categoryName?: string;
  modifierGroups?: ModifierGroupDto[];
  quota?: number | null;
  isSoldOut?: boolean;
  isUnlimited?: boolean;
  allowIndividualSale?: boolean;
  courseType?: string | null;
  imageUrl?: string | null;
  itemType?: 'PHYSICAL_PRODUCT' | 'SERVICE';
  sortOrder?: number;
}

export interface ActiveShiftEntity {
  id: string;
  branchId: string;
  openedAt: string;
  status: 'OPEN' | 'CLOSING' | 'IN_REVIEW' | 'RETURNED' | 'CONSOLIDATED';
  openedBy?: string;
}

export interface PromotionDto {
  id: string;
  tenantId?: string;
  name: string;
  description?: string | null;
  discountType: 'PERCENTAGE' | 'FIXED_AMOUNT';
  discountValue: number;
  scope: 'GLOBAL' | 'CATEGORY' | 'DISH';
  targetCategoryId?: string | null;
  targetDishId?: string | null;
  applicationMode: 'AUTOMATIC' | 'MANUAL';
  daysOfWeek?: string | null;
  startTime?: string | null;
  endTime?: string | null;
  startDate?: string | null;
  endDate?: string | null;
  minOrderAmount?: number;
  isActive: boolean;
  branchIds?: string[];
}

export interface CreatePromotionRequest {
  name: string;
  description?: string;
  discountType: 'PERCENTAGE' | 'FIXED_AMOUNT';
  discountValue: number;
  scope?: 'GLOBAL' | 'CATEGORY' | 'DISH';
  targetCategoryId?: string | null;
  targetDishId?: string | null;
  applicationMode?: 'AUTOMATIC' | 'MANUAL';
  daysOfWeek?: string;
  startTime?: string;
  endTime?: string;
  startDate?: string;
  endDate?: string;
  minOrderAmount?: number;
  branchIds?: string[];
}

export type PricingRuleType = 'PRODUCT_COMBINATION' | 'QUANTITY_THRESHOLD' | 'ORDER_SUBTOTAL_THRESHOLD';
export type PricingRuleDiscountType = 'FIXED' | 'PERCENTAGE' | 'SPECIAL_PRICE';
export type PricingRuleTargetScope = 'ORDER' | 'MATCHED_ITEMS';

export interface PricingRuleConditions {
  productIds?: string[];
  categoryIds?: string[];
  minQuantity?: number;
  minSubtotal?: number;
}

export interface PricingRuleDto {
  id: string;
  tenantId?: string;
  branchId?: string | null;
  name: string;
  description?: string | null;
  ruleType: PricingRuleType | string;
  conditionsJson: string;
  startDate?: string | null;
  endDate?: string | null;
  startTime?: string | null;
  endTime?: string | null;
  discountType: PricingRuleDiscountType | string;
  discountValue: number;
  targetScope: PricingRuleTargetScope | string;
  autoApply: boolean;
  isActive: boolean;
  createdAt?: string;
  version?: number;
}

export interface CreatePricingRuleRequest {
  branchId?: string | null;
  name: string;
  description?: string | null;
  ruleType: string;
  conditionsJson: string;
  startDate?: string | null;
  endDate?: string | null;
  startTime?: string | null;
  endTime?: string | null;
  discountType: string;
  discountValue: number;
  targetScope?: string;
  autoApply?: boolean;
  isActive?: boolean;
}

export interface UpdatePricingRuleRequest {
  branchId?: string | null;
  name: string;
  description?: string | null;
  ruleType: string;
  conditionsJson: string;
  startDate?: string | null;
  endDate?: string | null;
  startTime?: string | null;
  endTime?: string | null;
  discountType: string;
  discountValue: number;
  targetScope?: string;
  autoApply?: boolean;
  isActive?: boolean;
}

export interface ApplicableRuleDto {
  ruleId: string;
  ruleName: string;
  ruleType: string;
  targetScope: string;
  autoApply: boolean;
  discountType: string;
  discountValue: number;
  calculatedDiscountAmount: number;
  message: string;
  matchedDishIds: string[];
}

export interface PricingEvaluationResultDto {
  applicableRules: ApplicableRuleDto[];
  totalSuggestedDiscount: number;
}

export interface EvaluatePricingRequest {
  branchId?: string;
  items: {
    dishId?: string;
    categoryId?: string;
    quantity: number;
    unitPrice: number;
    subtotal: number;
  }[];
  subtotal?: number;
}

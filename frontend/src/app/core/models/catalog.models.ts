export type UnitOfMeasure = 'KG' | 'GRAM' | 'LITER' | 'ML' | 'UNIT';

export type CatalogItemType = 'PHYSICAL_PRODUCT' | 'SERVICE';

export interface CategoryDto {
  id: string;
  tenantId?: string;
  name: string;
  icon?: string | null;
  sortOrder: number;
  codePrefix?: string;
  isActive?: boolean;
  createdAt?: string;
}

export interface CreateCategoryRequest {
  name: string;
  icon?: string | null;
  sortOrder?: number;
  codePrefix?: string;
}

export interface NextDishCodeResponse {
  nextCode: string;
  prefix: string;
  suggestedSequence: number;
}

export interface IngredientDto {
  id: string;
  tenantId?: string;
  name: string;
  unitOfMeasure: UnitOfMeasure | string;
  minStockAlert: number;
  inventoryItemId?: string | null;
  linkedToInventory?: boolean;
  createdAt?: string;
  inventoryCode?: string | null;
  currentStock?: number | null;
  inventoryMinStock?: number | null;
  baseUnitCost?: number | null;
  lowStock?: boolean | null;
  isActive?: boolean;
}

export interface CreateIngredientRequest {
  name: string;
  unitOfMeasure: UnitOfMeasure | string;
  minStockAlert: number;
  syncToInventory?: boolean | null;
  inventoryCode?: string | null;
}

export interface LinkIngredientInventoryRequest {
  inventoryCode?: string | null;
}

export interface DishDto {
  id: string;
  tenantId?: string;
  branchId?: string | null;
  clonedFromId?: string | null;
  categoryId: string;
  categoryName?: string;
  code: string;
  name: string;
  description?: string | null;
  salePrice: number;
  isActive: boolean;
  createdAt?: string;
  version?: number;
  inventoryStrategy?: InventoryStrategy | string;
  allowNegativeStockOverride?: boolean | null;
  imageUrl?: string | null;
  itemType?: CatalogItemType;
  syncToInventory?: boolean;
  inventoryUnit?: string;
  initialStock?: number;
  minStock?: number;
  baseUnitCost?: number;
  sortOrder?: number;
}

export interface CreateDishRequest {
  categoryId: string;
  branchId?: string | null;
  code: string;
  name: string;
  description?: string | null;
  salePrice: number;
  isActive?: boolean;
  recipeItems?: DishRecipeItemRequest[];
  inventoryStrategy?: InventoryStrategy | string;
  allowNegativeStockOverride?: boolean | null;
  imageUrl?: string | null;
  itemType?: CatalogItemType;
  syncToInventory?: boolean;
  inventoryUnit?: string;
  initialStock?: number;
  minStock?: number;
  baseUnitCost?: number;
  sortOrder?: number;
}

export interface DishPriceDto {
  dishId: string;
  code: string;
  name: string;
  description?: string | null;
  categoryId: string;
  categoryName?: string;
  basePrice: number;
  effectivePrice: number;
  hasOverride: boolean;
  isAvailable: boolean;
  isActive?: boolean;
  modifierGroups?: ModifierGroupDto[];
  inventoryStrategy?: InventoryStrategy | string;
  allowNegativeStockOverride?: boolean | null;
  imageUrl?: string | null;
  branchId?: string | null;
  itemType?: CatalogItemType;
  sortOrder?: number;
}

export interface ModifierDto {
  id: string;
  groupId?: string;
  name: string;
  additionalPrice: number;
  ingredientId?: string | null;
  quantityConsumed?: number;
  sortOrder: number;
}

export interface ModifierGroupDto {
  id: string;
  name: string;
  minSelectable: number;
  maxSelectable: number;
  isRequired: boolean;
  isActive?: boolean;
  modifiers: ModifierDto[];
}

export interface CreateModifierRequest {
  name: string;
  additionalPrice: number;
  ingredientId?: string | null;
  quantityConsumed?: number;
  sortOrder?: number;
  inventoryItemId?: string | null;
}

export interface CreateModifierGroupRequest {
  name: string;
  minSelectable?: number;
  maxSelectable?: number;
  isRequired?: boolean;
  modifiers?: CreateModifierRequest[];
}

export interface RecipeIngredientDto {
  ingredientId: string;
  ingredientName: string;
  unitOfMeasure: UnitOfMeasure | string;
  quantity: number;
}

export interface DishRecipeDto {
  dishId: string;
  dishName: string;
  items: RecipeIngredientDto[];
}

export interface DishRecipeItemRequest {
  ingredientId: string;
  quantity: number;
}

export interface BranchOverrideRequest {
  branchId: string;
  isAvailable?: boolean;
  priceOverride?: number | null;
}

export interface CloneDishRequest {
  targetBranchId?: string | null;
  newCode: string;
  newName: string;
  newSalePrice?: number | null;
  customRecipe?: DishRecipeItemRequest[];
}

export interface ComboItemOptionDto {
  id?: string;
  dishId: string;
  dishName: string;
  priceAdjustment: number;
  isDefault: boolean;
}

export type ComboSelectionSource = 'FIXED' | 'SPECIFIC_OPTIONS' | 'CATEGORY' | 'MENU_COURSE';

export interface ComboItemDto {
  id?: string;
  name: string;
  selectionMode: 'FIXED' | 'CHOICE' | string;
  selectionSource?: ComboSelectionSource | string;
  courseType?: CourseType | null;
  categoryId?: string | null;
  categoryName?: string | null;
  minSelections?: number;
  maxSelections?: number;
  isRequired: boolean;
  defaultDishId?: string | null;
  defaultDishName?: string | null;
  quantity: number;
  sortOrder: number;
  options: ComboItemOptionDto[];
}

export interface ComboDto {
  id: string;
  tenantId?: string;
  branchId?: string | null;
  categoryId: string;
  code: string;
  name: string;
  description?: string | null;
  basePrice: number;
  isActive: boolean;
  items: ComboItemDto[];
  modifierGroups?: ModifierGroupDto[];
  sortOrder?: number;
}

export interface CreateComboItemOptionRequest {
  dishId: string;
  priceAdjustment?: number;
  isDefault?: boolean;
}

export interface CreateComboItemRequest {
  name: string;
  selectionMode?: 'FIXED' | 'CHOICE' | string;
  selectionSource?: ComboSelectionSource | string;
  courseType?: CourseType | null;
  categoryId?: string | null;
  minSelections?: number;
  maxSelections?: number;
  isRequired?: boolean;
  defaultDishId?: string | null;
  quantity: number;
  sortOrder?: number;
  options?: CreateComboItemOptionRequest[];
}

export interface CreateComboRequest {
  branchId?: string | null;
  categoryId: string;
  code: string;
  name: string;
  description?: string | null;
  basePrice: number;
  items?: CreateComboItemRequest[];
  modifierGroupIds?: string[];
  sortOrder?: number;
}

export type CourseType = 'STARTER' | 'MAIN' | 'DESSERT' | 'BEVERAGE' | 'GENERAL';
export type PriceMode = 'INDIVIDUAL_ITEMS' | 'FIXED_PACKAGE';
export type InventoryStrategy = 'RECIPE_BOM_STRICT' | 'DISH_AS_INVENTORY_UNIT' | 'COMMERCIAL_NO_INVENTORY';
export type ServiceSessionMenuMode = 'FULL_CATALOG' | 'DAILY_MENU';
export type SalesListSelectionMode = 'INCLUDE' | 'EXCLUDE';
export type SalesListRuleType = 'CATEGORY' | 'ITEM_TYPE';

export interface SalesListRuleDto {
  ruleType: SalesListRuleType;
  targetValue: string;
}

export interface DailyMenuItemDto {
  id: string;
  dishId: string;
  dishName: string;
  dishCode: string;
  courseType?: CourseType | null;
  suggestedQuota: number;
  overridePrice?: number | null;
  isMandatoryInPackage?: boolean;
  sortOrder: number;
  allowIndividualSale: boolean;
  isUnlimited: boolean;
}

export interface DailyMenuDto {
  id: string;
  tenantId?: string;
  branchId?: string | null;
  name: string;
  description?: string | null;
  dayOfWeek?: string | null;
  priceMode: PriceMode;
  packagePrice?: number | null;
  isActive: boolean;
  isTemplate: boolean;
  isFullCatalog?: boolean;
  defaultDayOfWeek?: string | null;
  defaultDaysOfWeek?: string[];
  isDefaultForToday?: boolean;
  createdAt?: string;
  updatedAt?: string;
  version?: number;
  items: DailyMenuItemDto[];
  comboIds?: string[];
  selectionMode?: SalesListSelectionMode;
  rules?: SalesListRuleDto[];
  resolvedItemCount?: number;
}

export interface CreateDailyMenuItemRequest {
  dishId: string;
  courseType?: CourseType | null;
  suggestedQuota: number;
  overridePrice?: number | null;
  isMandatoryInPackage?: boolean;
  sortOrder?: number;
  allowIndividualSale?: boolean;
  isUnlimited?: boolean;
}

export interface CreateDailyMenuRequest {
  branchId?: string | null;
  name: string;
  description?: string | null;
  dayOfWeek?: string | null;
  defaultDayOfWeek?: string | null;
  defaultDaysOfWeek?: string[];
  replaceDefaultDayConflicts?: boolean;
  priceMode: PriceMode;
  packagePrice?: number | null;
  isTemplate?: boolean;
  items: CreateDailyMenuItemRequest[];
  comboIds?: string[];
  selectionMode?: SalesListSelectionMode;
  rules?: SalesListRuleDto[];
}

export interface SuggestedMenuResponse {
  branchId: string;
  branchTimezone: string;
  serviceDate: string;
  dayOfWeek: string;
  suggestedMenu: DailyMenuDto | null;
  fallbackFullCatalogMenu: DailyMenuDto;
  hasDefaultForToday: boolean;
}

export interface CloneDailyMenuRequest {
  targetBranchId?: string | null;
  newName?: string | null;
}

export interface ShiftMenuItemDto {
  id: string;
  shiftMenuAssignmentId?: string;
  dishId: string;
  dishName: string;
  dishCode: string;
  courseType?: CourseType | null;
  initialQuota: number;
  currentQuota: number;
  soldCount: number;
  effectivePrice: number;
  isSoldOut: boolean;
  version: number;
  allowIndividualSale: boolean;
  isUnlimited: boolean;
}

export interface ShiftMenuDto {
  id: string;
  tenantId?: string;
  branchId?: string;
  cashShiftId?: string | null;
  menuId?: string | null;
  menuName: string;
  assignedBy?: string;
  assignedAt?: string;
  items: ShiftMenuItemDto[];
  serviceSessionId?: string | null;
  combos?: ComboDto[];
}

export interface BranchServiceSessionDto {
  id: string;
  tenantId: string;
  branchId: string;
  serviceDate: string;
  menuMode: ServiceSessionMenuMode | string;
  dailyMenuId?: string | null;
  dailyMenuName?: string | null;
  menuIds?: string[];
  menuNames?: string[];
  status: 'CONFIGURED' | 'ACTIVE' | 'CLOSED' | string;
  configuredBy?: string | null;
  notes?: string | null;
  createdAt: string;
  activatedAt?: string | null;
  closedAt?: string | null;
  shiftMenu?: ShiftMenuDto | null;
}

export interface ConfigureServiceSessionRequest {
  branchId: string;
  menuMode: ServiceSessionMenuMode | string;
  dailyMenuId?: string | null;
  menuIds?: string[] | null;
  customQuotas?: Record<string, number> | null;
  unlimitedDishIds?: string[] | null;
  notes?: string | null;
}

export interface AdjustQuotaRequest {
  quantityDelta: number;
  reason: string;
}

export interface InstantiateShiftMenuRequest {
  menuTemplateId: string;
  branchId?: string | null;
  customQuotas?: Record<string, number> | null;
}

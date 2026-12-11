export type LifecycleAction = 'DISABLE' | 'DELETE';

export type LifecycleEntityType =
  | 'DISH'
  | 'COMBO'
  | 'CATEGORY'
  | 'INGREDIENT'
  | 'MODIFIER_GROUP'
  | 'DAILY_MENU'
  | 'INVENTORY_ITEM';

export type LifecycleDependencySeverity = 'STRICT' | 'COMPATIBLE';

export type LifecycleResolutionStrategy =
  | 'PAUSE_STRICT_DEPENDENTS'
  | 'PAUSE_ALL_DEPENDENTS'
  | 'DETACH_AND_CONTINUE'
  | 'REASSIGN_TO'
  | 'KEEP_DEPENDENTS';

export interface LifecycleBlockerDto {
  code: string;
  message: string;
}

export interface LifecycleDependencyDto {
  entityType: LifecycleEntityType;
  entityId: string;
  entityName: string;
  severity: LifecycleDependencySeverity;
  reason: string;
  suggestedResolution?: LifecycleResolutionStrategy | null;
}

export interface LifecycleResolutionOptionDto {
  strategy: LifecycleResolutionStrategy;
  label: string;
  description: string;
  requiresTargetSelection: boolean;
  targetEntityType?: LifecycleEntityType | null;
}

export interface LifecycleImpactDto {
  entityType: LifecycleEntityType;
  entityId: string;
  entityName: string;
  action: LifecycleAction;
  canProceed: boolean;
  blockers: LifecycleBlockerDto[];
  strictDependents: LifecycleDependencyDto[];
  compatibleDependents: LifecycleDependencyDto[];
  warnings: string[];
  availableResolutions: LifecycleResolutionOptionDto[];
  hasLinkedInventory: boolean;
  linkedInventoryName?: string | null;
}

export interface LifecycleExecutionRequest {
  resolution?: LifecycleResolutionStrategy | null;
  targetCategoryId?: string | null;
  targetIngredientId?: string | null;
  applyToLinkedInventory?: boolean | null;
}

export interface LifecycleStatusUpdateRequest {
  isActive: boolean;
  execution?: LifecycleExecutionRequest | null;
}

export interface ArchivedEntityDto {
  entityType: LifecycleEntityType;
  id: string;
  code: string;
  name: string;
  categoryName?: string | null;
  deletedAt: string;
  deletedBy?: string | null;
}

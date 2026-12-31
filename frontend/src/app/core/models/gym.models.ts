export type CustomerDocumentType = 'CI' | 'NIT' | 'PASSPORT' | 'OTHER';

export type CustomerStatus = 'ACTIVE' | 'INACTIVE';

export interface CustomerFitnessProfileDto {
  emergencyContactName?: string | null;
  emergencyContactPhone?: string | null;
  medicalNotes?: string | null;
  medicalClearanceUntil?: string | null;
  updatedAt?: string | null;
}

export interface CustomerDto {
  id: string;
  tenantId: string;
  homeBranchId?: string | null;
  documentType: CustomerDocumentType;
  documentNumber?: string | null;
  fullName: string;
  phone?: string | null;
  email?: string | null;
  address?: string | null;
  birthDate?: string | null;
  photoUrl?: string | null;
  notes?: string | null;
  status: CustomerStatus;
  fitnessProfile?: CustomerFitnessProfileDto | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CustomerDirectoryItemDto {
  id: string;
  homeBranchId?: string | null;
  documentType: CustomerDocumentType;
  documentNumber?: string | null;
  fullName: string;
  phone?: string | null;
  photoUrl?: string | null;
  status: CustomerStatus;
}

export interface CreateCustomerRequest {
  homeBranchId?: string | null;
  documentType?: CustomerDocumentType | null;
  documentNumber?: string | null;
  fullName: string;
  phone?: string | null;
  email?: string | null;
  address?: string | null;
  birthDate?: string | null;
  notes?: string | null;
  fitnessProfile?: CustomerFitnessProfileDto | null;
}

export type UpdateCustomerRequest = CreateCustomerRequest;

export interface CustomerPageResponse {
  content: CustomerDto[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export type PlanMode = 'DURATION' | 'SESSION_PACK';
export type BranchScope = 'SINGLE_BRANCH' | 'SELECTED_BRANCHES' | 'ALL_BRANCHES';
export type TriggerSource = 'CATALOG_ITEM' | 'CUSTOMER_ONBOARDING';
export type CatalogItemKind = 'DISH' | 'COMBO';
export type SubscriptionStatus = 'SCHEDULED' | 'ACTIVE' | 'FROZEN' | 'EXPIRED' | 'CANCELLED';
export type AccessCredentialType = 'QR_DIGITAL' | 'RFID_CARD' | 'BIOMETRIC_HASH';
export type CheckInCredentialType = 'CI' | 'QR_CAMERA' | 'MANUAL' | 'OFFLINE_SYNC';
export type AccessDecision = 'GRANTED' | 'GRANTED_GRACE' | 'DENIED' | 'OFFLINE_OPTIMISTIC';

export interface PlanTriggerDto {
  id?: string;
  planId?: string;
  triggerSource: TriggerSource;
  catalogItemId?: string | null;
  catalogItemKind?: CatalogItemKind | null;
  quantityMultiplier: number;
  isActive: boolean;
  createdAt?: string;
}

export interface SubscriptionPlanDto {
  id: string;
  tenantId: string;
  name: string;
  description?: string | null;
  planMode: PlanMode;
  durationDays?: number | null;
  totalSessions?: number | null;
  branchScope: BranchScope;
  defaultBranchId?: string | null;
  allowedBranchIds: string[];
  allowedDaysMask?: string | null;
  allowedTimeFrom?: string | null;
  allowedTimeTo?: string | null;
  maxCheckinsPerDay?: number | null;
  allowFreeze: boolean;
  maxFreezeDays: number;
  selectionPriority: number;
  isActive: boolean;
  triggers: PlanTriggerDto[];
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateSubscriptionPlanRequest {
  name: string;
  description?: string | null;
  planMode: PlanMode;
  durationDays?: number | null;
  totalSessions?: number | null;
  branchScope?: BranchScope | null;
  defaultBranchId?: string | null;
  allowedBranchIds?: string[];
  allowedDaysMask?: string | null;
  allowedTimeFrom?: string | null;
  allowedTimeTo?: string | null;
  maxCheckinsPerDay?: number | null;
  allowFreeze?: boolean | null;
  maxFreezeDays?: number | null;
  selectionPriority?: number | null;
}

export type UpdateSubscriptionPlanRequest = CreateSubscriptionPlanRequest;

export interface ReplacePlanTriggersRequest {
  triggers: {
    triggerSource: TriggerSource;
    catalogItemId?: string | null;
    catalogItemKind?: CatalogItemKind | null;
    quantityMultiplier?: number | null;
    isActive?: boolean | null;
  }[];
}

export interface SubscriptionFreezeDto {
  id: string;
  subscriptionId: string;
  freezeStartDate: string;
  freezeEndDate: string;
  daysExtended: number;
  reason?: string | null;
  createdBy?: string | null;
  createdAt?: string;
}

export interface CustomerSubscriptionDto {
  id: string;
  tenantId: string;
  branchId: string;
  customerId: string;
  customerName?: string | null;
  customerDocumentNumber?: string | null;
  planId: string;
  planName?: string | null;
  planMode: PlanMode;
  sourceOrderId?: string | null;
  sourceOrderItemId?: string | null;
  status: SubscriptionStatus;
  startDate: string;
  endDate: string;
  initialSessions?: number | null;
  remainingSessions?: number | null;
  usedCount: number;
  daysRemaining: number;
  expiringSoon: boolean;
  cancelledReason?: string | null;
  cancelledBy?: string | null;
  cancelledAt?: string | null;
  freezes: SubscriptionFreezeDto[];
  createdAt?: string;
  updatedAt?: string;
}

export interface SubscriptionSummaryKpisDto {
  activeCount: number;
  scheduledCount: number;
  frozenCount: number;
  expiringSoonCount: number;
  expiredCount: number;
}

export interface CreateManualSubscriptionRequest {
  customerId: string;
  planId: string;
  branchId?: string | null;
  startDate?: string | null;
  authorizationRequestId?: string | null;
  supervisorPin?: string | null;
}

export interface FreezeSubscriptionRequest {
  freezeStartDate: string;
  freezeEndDate: string;
  reason?: string | null;
}

export interface AccessCredentialDto {
  id: string;
  customerId: string;
  credentialType: AccessCredentialType;
  credentialValue: string;
  label?: string | null;
  isActive: boolean;
  issuedAt?: string;
  revokedAt?: string | null;
}

export interface CheckInRequest {
  branchId?: string | null;
  credentialType: CheckInCredentialType;
  credentialValue: string;
  clientEventId?: string | null;
}

export interface ActivePlanExpiryDto {
  subscriptionId: string;
  planName: string;
  endDate: string; // YYYY-MM-DD (ADR-0006)
  daysRemaining: number;
  remainingSessions?: number | null;
  expired: boolean;
}

export interface CheckInResultDto {
  logId?: string | null;
  decision: AccessDecision;
  decisionLabel?: string;
  denialReason?: string | null;
  denialReasonLabel?: string | null;
  message: string;
  customerId?: string | null;
  customerName?: string | null;
  customerPhotoUrl?: string | null;
  subscriptionId?: string | null;
  planName?: string | null;
  daysRemaining: number;
  remainingSessions?: number | null;
  expiringSoon: boolean;
  checkedInAt: string;
  activePlans?: ActivePlanExpiryDto[];
}

export interface AttendanceLogDto {
  id: string;
  tenantId: string;
  branchId: string;
  customerId?: string | null;
  customerName?: string | null;
  customerPhotoUrl?: string | null;
  subscriptionId?: string | null;
  planName?: string | null;
  credentialType: CheckInCredentialType;
  credentialTypeLabel?: string;
  credentialValueMasked?: string | null;
  decision: AccessDecision;
  decisionLabel?: string;
  denialReason?: string | null;
  denialReasonLabel?: string | null;
  clientEventId?: string | null;
  checkedInAt: string;
  registeredBy?: string | null;
}

export interface AttendanceLogPageResponse {
  content: AttendanceLogDto[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

export interface AccessCheckInRecordedEvent {
  logId?: string | null;
  tenantId: string;
  branchId: string;
  customerId?: string | null;
  customerName?: string | null;
  customerPhotoUrl?: string | null;
  credentialType: CheckInCredentialType;
  credentialTypeLabel?: string;
  decision: AccessDecision;
  decisionLabel?: string;
  denialReason?: string | null;
  denialReasonLabel?: string | null;
  planName?: string | null;
  daysRemaining: number;
  remainingSessions?: number | null;
  checkedInAt: string;
}

export interface OfflineCheckInBatchRequest {
  events: {
    clientEventId: string;
    branchId?: string | null;
    customerId?: string | null;
    credentialType: CheckInCredentialType;
    credentialValue?: string | null;
    checkedInAt: string;
  }[];
}

export interface OfflineCheckInSyncResultDto {
  totalReceived: number;
  totalProcessed: number;
  syncedResults: CheckInResultDto[];
}

export interface CachedCustomerEntity extends CustomerDirectoryItemDto {
  tenantId: string;
  cachedAt?: string;
}

export interface PendingAttendanceEntity {
  localId?: number;
  clientEventId: string;
  tenantId: string;
  branchId: string;
  customerId?: string | null;
  credentialType: CheckInCredentialType;
  credentialValue: string;
  checkedInAt: string;
  syncStatus: 'PENDING' | 'SYNCED' | 'FAILED';
  syncedDecision?: AccessDecision | null;
  lastError?: string | null;
}

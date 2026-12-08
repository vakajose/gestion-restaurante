export type CoachScheduleMode = 'FIXED_SCHEDULE' | 'PER_SESSION' | 'MIXED';
export type CommissionType = 'PERCENTAGE' | 'FIXED_PER_SESSION' | 'NONE';
export type CoachStatus = 'ACTIVE' | 'INACTIVE';
export type CommissionSettlementStatus = 'PENDING' | 'PAID' | 'VOIDED';
export type CommissionSourceType = 'POS_SALE' | 'SESSION' | 'MANUAL_ADJUSTMENT';

export interface CoachDto {
  id: string;
  tenantId: string;
  branchId?: string | null;
  userId?: string | null;
  fullName: string;
  documentNumber?: string | null;
  phone?: string | null;
  email?: string | null;
  specialty?: string | null;
  scheduleMode: CoachScheduleMode;
  commissionType: CommissionType;
  commissionValue: number;
  baseSalary: number;
  status: CoachStatus;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateCoachRequest {
  branchId?: string | null;
  userId?: string | null;
  fullName: string;
  documentNumber?: string | null;
  phone?: string | null;
  email?: string | null;
  specialty?: string | null;
  scheduleMode: CoachScheduleMode;
  commissionType: CommissionType;
  commissionValue: number;
  baseSalary?: number | null;
  notes?: string | null;
}

export type UpdateCoachRequest = CreateCoachRequest;

export interface CoachCommissionEntryDto {
  id: string;
  tenantId: string;
  branchId: string;
  coachId: string;
  coachName: string;
  entryDate: string;
  sourceType: CommissionSourceType;
  sourceReference?: string | null;
  customerName?: string | null;
  serviceName: string;
  grossAmount: number;
  commissionRateOrFixed: number;
  commissionAmount: number;
  settlementStatus: CommissionSettlementStatus;
  settledAt?: string | null;
  settledBy?: string | null;
  notes?: string | null;
  createdAt?: string;
}

export interface RecordCoachCommissionRequest {
  branchId?: string | null;
  coachId: string;
  entryDate?: string | null;
  sourceType?: CommissionSourceType | null;
  sourceReference?: string | null;
  customerName?: string | null;
  serviceName: string;
  grossAmount: number;
  overrideCommissionAmount?: number | null;
  notes?: string | null;
}

export interface SettleCommissionsRequest {
  entryIds: string[];
  notes?: string | null;
}

export interface CoachSettlementSummaryDto {
  coachId: string;
  coachName: string;
  specialty?: string | null;
  scheduleMode?: CoachScheduleMode | null;
  commissionType?: CommissionType | null;
  commissionValue: number;
  entriesCount: number;
  grossAmount: number;
  totalCommission: number;
  pendingCommission: number;
  paidCommission: number;
}

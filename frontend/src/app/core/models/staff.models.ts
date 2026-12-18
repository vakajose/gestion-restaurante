export type StaffCategory =
  | 'COACH'
  | 'RECEPTIONIST'
  | 'CASHIER'
  | 'OPERATIONS'
  | 'CLEANING'
  | 'OTHER';

export type EngagementType = 'INTERNAL' | 'EXTERNAL_CONTRACTOR';

export type StaffStatus = 'ACTIVE' | 'INACTIVE';

export interface StaffMemberDto {
  id: string;
  tenantId: string;
  branchId?: string | null;
  branchName?: string | null;
  userId?: string | null;
  linkedUsername?: string | null;
  fullName: string;
  documentNumber?: string | null;
  phone?: string | null;
  email?: string | null;
  staffCategory: StaffCategory;
  staffCategoryLabel: string;
  engagementType: EngagementType;
  engagementTypeLabel: string;
  specialtySummary?: string | null;
  requireAttendanceOverride?: boolean | null;
  status: StaffStatus;
  statusLabel: string;
  notes?: string | null;
  createdAt?: string;
  updatedAt?: string;
}

export interface CreateStaffMemberRequest {
  branchId?: string | null;
  userId?: string | null;
  fullName: string;
  documentNumber?: string | null;
  phone?: string | null;
  email?: string | null;
  staffCategory: StaffCategory;
  engagementType: EngagementType;
  specialtySummary?: string | null;
  requireAttendanceOverride?: boolean | null;
  notes?: string | null;
}

export type UpdateStaffMemberRequest = CreateStaffMemberRequest;

export const STAFF_CATEGORY_OPTIONS: { value: StaffCategory; label: string }[] = [
  { value: 'COACH', label: 'Instructor / Coach' },
  { value: 'RECEPTIONIST', label: 'Recepción' },
  { value: 'CASHIER', label: 'Caja / Mostrador' },
  { value: 'OPERATIONS', label: 'Operaciones / Cocina' },
  { value: 'CLEANING', label: 'Limpieza / Mantenimiento' },
  { value: 'OTHER', label: 'Otro rol operativo' },
];

export const ENGAGEMENT_TYPE_OPTIONS: { value: EngagementType; label: string }[] = [
  { value: 'INTERNAL', label: 'Personal interno' },
  { value: 'EXTERNAL_CONTRACTOR', label: 'Externo / Tercerizado' },
];

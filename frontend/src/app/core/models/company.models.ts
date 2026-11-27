import { UserDto } from './auth.models';

export interface TenantDto {
  id: string;
  legalName: string;
  nitOrTaxId: string;
  slug: string;
  logoUrl?: string | null;
  isActive: boolean;
  businessVertical?: string;
  createdAt: string;
  updatedAt: string;
}

export interface VerticalCapabilitiesDto {
  hasRecipes: boolean;
  hasDailyMenus: boolean;
  hasModifiers: boolean;
  hasServiceModalities: boolean;
  hasKitchenComanda: boolean;
  hasDirectInventory: boolean;
  hasCustomers?: boolean;
  hasSubscriptions?: boolean;
  hasAccessControl?: boolean;
}

export interface VerticalTemplateOptionDto {
  code: string;
  title: string;
  subtitle: string;
  sampleItems: string[];
  emptyTemplate: boolean;
}

export interface VerticalProfileDto {
  code: string;
  displayName: string;
  description: string;
  enabled: boolean;
  comingSoon: boolean;
  capabilities: VerticalCapabilitiesDto;
  labels: Record<string, string>;
  defaultCancellationPolicy: string;
  availableTemplates: VerticalTemplateOptionDto[];
}

export interface BranchDto {
  id: string;
  tenantId: string;
  name: string;
  address?: string | null;
  phone?: string | null;
  timezone: string;
  isActive: boolean;
  createdAt: string;
}

export interface UpdateCompanyRequest {
  legalName: string;
  nitOrTaxId: string;
  slug: string;
}

export interface CreateBranchRequest {
  name: string;
  address?: string;
  phone?: string;
  timezone?: string;
}

export interface UpdateBranchRequest {
  name: string;
  address?: string;
  phone?: string;
  timezone?: string;
  isActive?: boolean;
}

export interface OnboardingCompanyDto {
  legalName: string;
  slug: string;
  nitOrTaxId?: string | null;
  logoUrl?: string | null;
}

export interface OnboardingBranchDto {
  name?: string | null;
  address?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  phone?: string | null;
  timezone?: string;
  currency?: string;
}

export interface OnboardingAdminDto {
  fullName?: string | null;
  username: string;
  email?: string | null;
  password: string;
}

export type BusinessTemplate = 'FAST_FOOD' | 'TRADITIONAL' | 'CAFE' | 'BAR' | 'GYM_STANDARD' | 'EMPTY';

export interface OnboardingRequest {
  company: OnboardingCompanyDto;
  branch?: OnboardingBranchDto | null;
  businessVertical?: string;
  businessTemplate: BusinessTemplate;
  includeDemoCatalog?: boolean;
  adminUser: OnboardingAdminDto;
}

export interface OnboardingResultDto {
  tenantId: string;
  branchId: string;
  adminUserId: string;
  slug: string;
  accessToken: string;
  token: string;
  refreshToken?: string | null;
  user: UserDto;
}

export interface CheckAvailabilityResultDto {
  available: boolean;
  suggestedAlternative?: string | null;
  suggestedSlug?: string | null;
  slugAvailable?: boolean;
  nitAvailable?: boolean;
}

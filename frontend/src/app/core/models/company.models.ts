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

/** Datos de la empresa que se imprimen en tickets, actas y reportes. */
export interface PrintableCompany {
  legalName: string;
  nitOrTaxId?: string | null;
  logoUrl?: string | null;
}

export interface PublicTenantMetadataDto {
  slug: string;
  commercialName: string;
  logoUrl?: string | null;
  active: boolean;
  businessVertical?: string;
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

export interface VerticalMenuChildDto {
  id: string;
  label: string;
  route: string;
  queryParams?: Record<string, string>;
  testId?: string;
  exactRoute?: boolean;
  visible?: boolean;
  requiredCapability?: keyof VerticalCapabilitiesDto | string | null;
  permissions?: string[];
  anyPermissions?: string[];
  roles?: string[];
  programCode?: string | null;
}

export interface VerticalMenuItemDto {
  id: string;
  label: string;
  shortLabel?: string;
  icon: string;
  route?: string | null;
  queryParams?: Record<string, string>;
  testId?: string;
  exactRoute?: boolean;
  defaultExpanded?: boolean;
  visible?: boolean;
  requiredCapability?: keyof VerticalCapabilitiesDto | string | null;
  permissions?: string[];
  anyPermissions?: string[];
  roles?: string[];
  children?: VerticalMenuChildDto[];
  programCode?: string | null;
}

export interface VerticalMenuSectionDto {
  id: string;
  caption: string;
  visible?: boolean;
  items: VerticalMenuItemDto[];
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
  menuSections?: VerticalMenuSectionDto[];
  effectiveProgramCodes?: string[];
  defaultPinnedApps?: string[];
}

export interface BranchDto {
  id: string;
  tenantId: string;
  name: string;
  address?: string | null;
  phone?: string | null;
  currency?: string;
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
  defaultTheme?: string;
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

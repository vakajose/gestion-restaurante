import { inject } from '@angular/core';
import { Router, Routes } from '@angular/router';
import { authGuard, entryRedirectGuard, guestGuard, permissionGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [entryRedirectGuard],
    loadComponent: () =>
      import('./features/auth/login/login.component').then((m) => m.LoginComponent),
    data: { fullscreenShell: true },
  },
  {
    path: 'auth/login',
    loadComponent: () =>
      import('./features/auth/login/login.component').then((m) => m.LoginComponent),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/login/login.component').then((m) => m.LoginComponent),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 'auth/forgot-password',
    loadComponent: () =>
      import('./features/auth/forgot-password/forgot-password.component').then(
        (m) => m.ForgotPasswordComponent
      ),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 'forgot-password',
    loadComponent: () =>
      import('./features/auth/forgot-password/forgot-password.component').then(
        (m) => m.ForgotPasswordComponent
      ),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 'auth/reset-password',
    loadComponent: () =>
      import('./features/auth/reset-password/reset-password.component').then(
        (m) => m.ResetPasswordComponent
      ),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 'reset-password',
    loadComponent: () =>
      import('./features/auth/reset-password/reset-password.component').then(
        (m) => m.ResetPasswordComponent
      ),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 't/:slug',
    loadComponent: () =>
      import('./features/auth/tenant-link/tenant-link.component').then((m) => m.TenantLinkComponent),
    data: { fullscreenShell: true },
  },
  {
    path: 'onboarding',
    loadComponent: () =>
      import('./features/onboarding/onboarding.component').then((m) => m.OnboardingComponent),
    canActivate: [guestGuard],
    data: { fullscreenShell: true },
  },
  {
    path: 'auth',
    pathMatch: 'full',
    redirectTo: 'auth/login',
  },
  {
    path: 'apps',
    loadComponent: () =>
      import('./features/apps/apps-launcher.component').then((m) => m.AppsLauncherComponent),
    canActivate: [authGuard],
  },
  {
    path: 'pos',
    loadComponent: () =>
      import('./features/pos/pos.component').then((m) => m.PosComponent),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['pos:access'] },
  },
  {
    path: 'cash-control',
    loadComponent: () =>
      import('./features/cash-control/cash-control.component').then((m) => m.CashControlComponent),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['finance:shifts'] },
  },
  {
    path: 'catalog/menus',
    loadComponent: () =>
      import('./features/catalog/catalog.component').then((m) => m.CatalogComponent),
    canActivate: [authGuard, permissionGuard],
    data: { initialTab: 'menus', permissions: ['catalog:read'], anyPermissions: ['catalog:write', 'inventory:read'] },
  },
  {
    path: 'catalog',
    loadComponent: () =>
      import('./features/catalog/catalog.component').then((m) => m.CatalogComponent),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['catalog:read'], anyPermissions: ['catalog:write', 'inventory:read'] },
  },
  {
    path: 'inventory',
    loadComponent: () =>
      import('./features/inventory/inventory.component').then((m) => m.InventoryComponent),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['inventory:read'] },
  },
  {
    path: 'finance',
    loadComponent: () =>
      import('./features/finance/finance.component').then((m) => m.FinanceComponent),
    canActivate: [authGuard, permissionGuard],
    data: { anyPermissions: ['finance:reports', 'finance:shifts_supervisor', 'finance:expenses_approve', 'reports:view'] },
  },
  {
    path: 'company',
    loadComponent: () =>
      import('./features/company/company.component').then((m) => m.CompanyComponent),
    canActivate: [authGuard, permissionGuard],
    data: { anyPermissions: ['company:read', 'users:read', 'roles:manage', 'company:recycle_bin'] },
  },
  {
    path: 'roles',
    redirectTo: () => inject(Router).createUrlTree(['/company'], { queryParams: { tab: 'roles' } }),
    pathMatch: 'full',
  },
  {
    path: 'users/roles',
    redirectTo: () => inject(Router).createUrlTree(['/company'], { queryParams: { tab: 'roles' } }),
    pathMatch: 'full',
  },
  {
    path: 'settings/roles',
    redirectTo: () => inject(Router).createUrlTree(['/company'], { queryParams: { tab: 'roles' } }),
    pathMatch: 'full',
  },
  {
    path: 'users',
    redirectTo: () => inject(Router).createUrlTree(['/company'], { queryParams: { tab: 'users' } }),
    pathMatch: 'full',
  },
  {
    path: 'settings/parameters',
    loadComponent: () =>
      import('./features/settings/parameters/parameters.component').then(
        (m) => m.ParametersComponent
      ),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['settings:read'] },
  },
  {
    path: 'settings/reporting',
    loadComponent: () =>
      import('./features/settings/reporting/reporting-templates.component').then(
        (m) => m.ReportingTemplatesComponent
      ),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['settings:read'] },
  },
  {
    path: 'profile',
    loadComponent: () =>
      import('./features/profile/profile.component').then((m) => m.ProfileComponent),
    canActivate: [authGuard],
  },
  {
    path: 'customers',
    loadComponent: () =>
      import('./features/gym/members/members.component').then((m) => m.MembersComponent),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['customers:read'] },
  },
  {
    path: 'subscriptions/plans',
    loadComponent: () =>
      import('./features/gym/plans/plans.component').then((m) => m.PlansComponent),
    canActivate: [authGuard, permissionGuard],
    data: { permissions: ['subscription_plans:read'] },
  },
  {
    path: 'subscriptions/reception',
    loadComponent: () =>
      import('./features/gym/reception/reception.component').then((m) => m.ReceptionComponent),
    canActivate: [authGuard, permissionGuard],
    data: { anyPermissions: ['subscriptions:read', 'access:checkin'] },
  },
  {
    path: 'subscriptions/kiosk',
    loadComponent: () =>
      import('./features/gym/kiosk/kiosk.component').then((m) => m.KioskComponent),
    canActivate: [authGuard, permissionGuard],
    data: { fullscreenShell: true, permissions: ['access:checkin_kiosk'] },
  },
  {
    path: 'scheduling',
    loadComponent: () =>
      import('./features/scheduling/scheduling.component').then((m) => m.SchedulingComponent),
    canActivate: [authGuard, permissionGuard],
    data: { anyPermissions: ['scheduling:read', 'scheduling:write'] },
  },
  {
    path: 'staff',
    loadComponent: () =>
      import('./features/staff/staff.component').then((m) => m.StaffComponent),
    canActivate: [authGuard, permissionGuard],
    data: { anyPermissions: ['staff:read', 'staff:write', 'compensation:read'] },
  },
  {
    path: 'coaches',
    redirectTo: 'staff',
    pathMatch: 'full',
  },
  {
    path: 'reports',
    loadComponent: () =>
      import('./features/reports/reports.component').then((m) => m.ReportsComponent),
    canActivate: [authGuard, permissionGuard],
    data: { anyPermissions: ['reports:view', 'access:logs_read', 'compensation:read', 'inventory:read'] },
  },
  // Alias heredados por compatibilidad con marcadores y URLs previas
  { path: 'gym/members', redirectTo: 'customers', pathMatch: 'full' },
  { path: 'gym/plans', redirectTo: 'subscriptions/plans', pathMatch: 'full' },
  { path: 'gym/reception', redirectTo: 'subscriptions/reception', pathMatch: 'full' },
  { path: 'gym/kiosk', redirectTo: 'subscriptions/kiosk', pathMatch: 'full' },
  {
    path: 'help/wiki',
    loadComponent: () =>
      import('./features/wiki/wiki.component').then((m) => m.WikiComponent),
    canActivate: [authGuard],
  },
  {
    path: '**',
    redirectTo: 'apps',
  },
];

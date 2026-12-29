import { CanActivateFn, Router, ActivatedRouteSnapshot } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth.service';
import { NavigationRegistryService } from '../services/navigation-registry.service';
import { TenantBindingService } from '../../features/auth/tenant-binding.service';

/**
 * Guard inteligente para la ruta raíz ('').
 * - Si está autenticado: ruta post-login según apps autorizadas (o /profile si mustChangePassword).
 * - Si existe slug en query params (?empresa= / ?tenant=) o empresa vinculada en localStorage: /auth/login.
 * - Si no existe contexto de empresa en dispositivo nuevo: /onboarding.
 */
export const entryRedirectGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const authService = inject(AuthService);
  const navigationRegistry = inject(NavigationRegistryService);
  const router = inject(Router);
  const tenantBindingService = inject(TenantBindingService);

  if (authService.isAuthenticated()) {
    if (authService.currentUser()?.mustChangePassword) {
      return router.parseUrl('/profile');
    }
    return router.parseUrl(navigationRegistry.resolvePostLoginRoute());
  }

  const queryEmpresa = (route.queryParamMap.get('empresa') || '').trim();
  const queryTenant = (route.queryParamMap.get('tenant') || '').trim();
  if (queryEmpresa.length > 0 || queryTenant.length > 0) {
    return router.createUrlTree(['/auth/login'], { queryParams: route.queryParams });
  }

  if (tenantBindingService.getBoundTenant()) {
    return router.parseUrl('/auth/login');
  }

  return router.parseUrl('/onboarding');
};

/**
 * Guard funcional que protege rutas autenticadas (/pos, /inventory, /finance, /company).
 * Si el usuario no está autenticado, redirige a /auth/login.
 * Si el usuario tiene mustChangePassword=true, bloquea cualquier ruta distinta de /profile.
 */
export const authGuard: CanActivateFn = (_route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!authService.isAuthenticated()) {
    return router.parseUrl('/auth/login');
  }

  if (authService.currentUser()?.mustChangePassword && !state?.url?.startsWith('/profile')) {
    return router.parseUrl('/profile');
  }

  return true;
};

/**
 * Guard funcional para rutas públicas/invitados (/auth/login).
 * Si el usuario ya está autenticado, redirige automáticamente a /profile (si debe cambiar clave) o según apps autorizadas.
 */
export const guestGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const navigationRegistry = inject(NavigationRegistryService);
  const router = inject(Router);

  if (authService.isAuthenticated()) {
    if (authService.currentUser()?.mustChangePassword) {
      return router.parseUrl('/profile');
    }
    return router.parseUrl(navigationRegistry.resolvePostLoginRoute());
  }

  return true;
};

/**
 * Guard funcional para autorización granular por roles.
 * Verifica si el usuario posee alguno de los roles requeridos especificados en data: { roles: [...] }.
 */
export const roleGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const authService = inject(AuthService);
  const navigationRegistry = inject(NavigationRegistryService);
  const router = inject(Router);

  if (!authService.isAuthenticated()) {
    return router.parseUrl('/auth/login');
  }

  if (authService.currentUser()?.mustChangePassword) {
    return router.parseUrl('/profile');
  }

  const expectedRoles = (route.data?.['roles'] as string[]) || [];
  if (expectedRoles.length === 0 || authService.hasAnyRole(expectedRoles)) {
    return true;
  }

  return router.parseUrl(navigationRegistry.resolvePostLoginRoute());
};

/**
 * Guard funcional para Control de Acceso Basado en Recursos (Granular Resource Permissions).
 * Verifica si el usuario posee los permisos requeridos (recurso:acción) en data: { permissions: [...] }.
 */
export const permissionGuard: CanActivateFn = (route: ActivatedRouteSnapshot) => {
  const authService = inject(AuthService);
  const navigationRegistry = inject(NavigationRegistryService);
  const router = inject(Router);

  if (!authService.isAuthenticated()) {
    return router.parseUrl('/auth/login');
  }

  if (authService.currentUser()?.mustChangePassword) {
    return router.parseUrl('/profile');
  }

  const expectedPermissions = (route.data?.['permissions'] as string[]) || [];
  const anyPermissions = (route.data?.['anyPermissions'] as string[]) || [];
  if (expectedPermissions.length === 0 && anyPermissions.length === 0) {
    return true;
  }

  const hasAll = expectedPermissions.length === 0 || expectedPermissions.every((perm) => authService.hasPermission(perm));
  const hasAny = anyPermissions.length === 0 || anyPermissions.some((perm) => authService.hasPermission(perm));
  if (hasAll && hasAny) {
    return true;
  }

  return router.parseUrl(navigationRegistry.resolvePostLoginRoute());
};

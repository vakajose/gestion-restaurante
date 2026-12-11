import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  convertToParamMap,
  Router,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { authGuard, entryRedirectGuard, guestGuard, roleGuard, permissionGuard } from './auth.guard';
import { AuthService } from '../services/auth.service';
import { UserDto } from '../models/auth.models';
import { BOUND_TENANT_STORAGE_KEY } from '../../features/auth/tenant-binding.service';

describe('Auth Guards', () => {
  let authService: AuthService;
  let router: Router;

  const mockRoute = {} as ActivatedRouteSnapshot;
  const mockState = {} as RouterStateSnapshot;

  const mockUser: UserDto = {
    id: 'user-id-1',
    username: 'admin',
    email: 'admin@restaurant.com',
    role: 'ADMIN_TENANT',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
    permissions: ['pos:access', 'company:read'],
  };

  beforeEach(() => {
    localStorage.clear();

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: Router,
          useValue: {
            parseUrl: vi.fn((url: string) => url as unknown as UrlTree),
            createUrlTree: vi.fn((commands: string[]) => commands.join('/') as unknown as UrlTree),
          },
        },
      ],
    });

    authService = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    localStorage.clear();
  });

  describe('authGuard', () => {
    it('debe permitir acceso si el usuario está autenticado', () => {
      authService.currentUser.set(mockUser);

      const result = TestBed.runInInjectionContext(() => authGuard(mockRoute, mockState));
      expect(result).toBe(true);
    });

    it('debe redirigir a /auth/login si el usuario no está autenticado', () => {
      authService.currentUser.set(null);

      const result = TestBed.runInInjectionContext(() => authGuard(mockRoute, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/auth/login');
      expect(result).toBe('/auth/login' as unknown as UrlTree);
    });

    it('debe redirigir forzadamente a /profile cuando mustChangePassword es true y la ruta no es /profile (TASK-628)', () => {
      authService.currentUser.set({ ...mockUser, mustChangePassword: true });

      const companyState = { url: '/company' } as RouterStateSnapshot;
      const blocked = TestBed.runInInjectionContext(() => authGuard(mockRoute, companyState));
      expect(router.parseUrl).toHaveBeenCalledWith('/profile');
      expect(blocked).toBe('/profile' as unknown as UrlTree);

      const profileState = { url: '/profile' } as RouterStateSnapshot;
      const allowed = TestBed.runInInjectionContext(() => authGuard(mockRoute, profileState));
      expect(allowed).toBe(true);
    });
  });

  describe('guestGuard', () => {
    it('debe permitir acceso a /auth/login si no está autenticado', () => {
      authService.currentUser.set(null);

      const result = TestBed.runInInjectionContext(() => guestGuard(mockRoute, mockState));
      expect(result).toBe(true);
    });

    it('debe redirigir a /apps si el usuario multi-app ya está autenticado', () => {
      authService.currentUser.set(mockUser);

      const result = TestBed.runInInjectionContext(() => guestGuard(mockRoute, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/apps');
      expect(result).toBe('/apps' as unknown as UrlTree);
    });

    it('debe redirigir directo a /pos si el usuario autenticado solo tiene 1 app operativa', () => {
      authService.currentUser.set({
        ...mockUser,
        role: 'CASHIER',
        permissions: ['pos:access'],
      });

      const result = TestBed.runInInjectionContext(() => guestGuard(mockRoute, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/pos');
      expect(result).toBe('/pos' as unknown as UrlTree);
    });
  });

  describe('roleGuard', () => {
    it('debe permitir acceso si el rol coincide', () => {
      authService.currentUser.set({ ...mockUser, role: 'BRANCH_MANAGER' });

      const route = {
        data: { roles: ['BRANCH_MANAGER', 'ADMIN_TENANT'] },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));
      expect(result).toBe(true);
    });

    it('debe denegar y redirigir a la ruta post-login (/pos si 1 app o /apps si múltiples) cuando el rol no coincide', () => {
      authService.currentUser.set({
        ...mockUser,
        role: 'CASHIER',
        permissions: ['pos:access'],
      });

      const route = {
        data: { roles: ['ADMIN_TENANT', 'BRANCH_MANAGER'] },
      } as unknown as ActivatedRouteSnapshot;

      const singleAppResult = TestBed.runInInjectionContext(() => roleGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/pos');
      expect(singleAppResult).toBe('/pos' as unknown as UrlTree);

      authService.currentUser.set({
        ...mockUser,
        role: 'CASHIER',
        permissions: ['pos:access', 'company:read'],
      });

      const multiAppResult = TestBed.runInInjectionContext(() => roleGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/apps');
      expect(multiAppResult).toBe('/apps' as unknown as UrlTree);
    });

    it('debe redirigir a /auth/login si no está autenticado', () => {
      authService.currentUser.set(null);

      const route = {
        data: { roles: ['ADMIN_TENANT'] },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/auth/login');
      expect(result).toBe('/auth/login' as unknown as UrlTree);
    });
  });

  describe('permissionGuard', () => {
    it('debe permitir acceso si el usuario posee los permisos requeridos', () => {
      authService.currentUser.set({
        ...mockUser,
        role: 'CASHIER',
        permissions: ['pos:access'],
      });

      const route = {
        data: { permissions: ['pos:access'] },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));
      expect(result).toBe(true);
    });

    it('debe permitir acceso implícito a administradores (ADMIN_TENANT)', () => {
      authService.currentUser.set({
        ...mockUser,
        role: 'ADMIN_TENANT',
        permissions: [],
      });

      const route = {
        data: { permissions: ['company:write', 'inventory:adjust'] },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));
      expect(result).toBe(true);
    });

    it('debe denegar acceso y redirigir a /pos si carece del permiso', () => {
      authService.currentUser.set({
        ...mockUser,
        role: 'CASHIER',
        permissions: ['pos:access'],
      });

      const route = {
        data: { permissions: ['company:read'] },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/pos');
      expect(result).toBe('/pos' as unknown as UrlTree);
    });
  });

  describe('entryRedirectGuard (PB-083)', () => {
    it('debe redirigir a /onboarding si no está autenticado y no hay slug ni localStorage', () => {
      authService.currentUser.set(null);
      const route = {
        queryParamMap: convertToParamMap({}),
        queryParams: {},
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => entryRedirectGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/onboarding');
      expect(result).toBe('/onboarding' as unknown as UrlTree);
    });

    it('debe redirigir a /auth/login si existe empresa vinculada en localStorage', () => {
      authService.currentUser.set(null);
      localStorage.setItem(
        BOUND_TENANT_STORAGE_KEY,
        JSON.stringify({ slug: 'mi-restaurante', commercialName: 'Mi Restaurante' })
      );
      const route = {
        queryParamMap: convertToParamMap({}),
        queryParams: {},
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => entryRedirectGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/auth/login');
      expect(result).toBe('/auth/login' as unknown as UrlTree);
    });

    it('debe redirigir a /auth/login conservando queryParams si viene ?empresa=<slug>', () => {
      authService.currentUser.set(null);
      const route = {
        queryParamMap: convertToParamMap({ empresa: 'bella-italia' }),
        queryParams: { empresa: 'bella-italia' },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => entryRedirectGuard(route, mockState));
      expect(router.createUrlTree).toHaveBeenCalledWith(['/auth/login'], {
        queryParams: { empresa: 'bella-italia' },
      });
      expect(result).toBe('/auth/login' as unknown as UrlTree);
    });

    it('debe redirigir a /apps si el usuario multi-app ya está autenticado', () => {
      authService.currentUser.set(mockUser);
      const route = {
        queryParamMap: convertToParamMap({}),
        queryParams: {},
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => entryRedirectGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/apps');
      expect(result).toBe('/apps' as unknown as UrlTree);
    });

    it('debe redirigir directo a /pos en entryRedirectGuard si solo posee 1 app operativa', () => {
      authService.currentUser.set({
        ...mockUser,
        role: 'CASHIER',
        permissions: ['pos:access'],
      });
      const route = {
        queryParamMap: convertToParamMap({}),
        queryParams: {},
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => entryRedirectGuard(route, mockState));
      expect(router.parseUrl).toHaveBeenCalledWith('/pos');
      expect(result).toBe('/pos' as unknown as UrlTree);
    });
  });
});

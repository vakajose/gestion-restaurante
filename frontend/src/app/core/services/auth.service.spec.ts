import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import {
  AuthService,
  AUTH_OFFLINE_SESSION_KEY,
  AUTH_REFRESH_TOKEN_KEY,
  AUTH_TOKEN_KEY,
  AUTH_USER_KEY,
} from './auth.service';
import { IdleTimerService } from './idle-timer.service';
import { ConfigurationService, SESSION_TIMEOUT_CACHE_PREFIX } from './configuration.service';
import { LoginResponse, UserDto } from '../models/auth.models';
import { SystemParameterDto } from '../models/configuration.model';

describe('AuthService', () => {
  let service: AuthService;
  let idleTimer: IdleTimerService;
  let httpTesting: HttpTestingController;
  let routerSpy: { navigate: ReturnType<typeof vi.fn> };

  function flushSecurityTimeoutRequest(timeoutMinutes = '15'): void {
    const paramReq = httpTesting.expectOne(
      (r) =>
        r.url === '/api/v1/parameters/runtime' &&
        r.params.get('scope') === 'TENANT' &&
        r.params.get('category') === 'SECURITY'
    );
    expect(paramReq.request.headers.get('X-Skip-Error-Toast')).toBe('true');
    const dto: SystemParameterDto = {
      key: 'security.session_inactivity_timeout_minutes',
      name: 'Timeout',
      description: 'Timeout',
      type: 'INTEGER',
      category: 'SECURITY',
      scope: 'TENANT',
      inheritedFrom: 'GLOBAL',
      defaultValue: '15',
      effectiveValue: timeoutMinutes,
      isOverridden: timeoutMinutes !== '15',
      criticality: 'HIGH',
      requiresRestart: false,
      options: [],
      help: { impact: 'Seguridad', example: '15' },
    };
    paramReq.flush([dto]);
  }

  const mockUser: UserDto = {
    id: '123e4567-e89b-12d3-a456-426614174000',
    username: 'admin',
    email: 'admin@restaurant.com',
    role: 'ADMIN_TENANT',
    tenantId: '123e4567-e89b-12d3-a456-426614174001',
    branchId: '123e4567-e89b-12d3-a456-426614174002',
  };

  const mockLoginResponse: LoginResponse = {
    token: 'jwt-test-token-12345',
    refreshToken: 'refresh-in-cookie-only',
    tokenType: 'Bearer',
    user: mockUser,
  };

  beforeEach(() => {
    localStorage.clear();
    routerSpy = { navigate: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Router, useValue: routerSpy },
      ],
    });

    service = TestBed.inject(AuthService);
    idleTimer = TestBed.inject(IdleTimerService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    service.ngOnDestroy();
    idleTimer.stopWatching();
    httpTesting.verify();
    localStorage.clear();
  });

  it('debe inicializarse sin usuario autenticado cuando localStorage está vacío', () => {
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(service.getToken()).toBeNull();
  });

  it('debe autenticar mediante login con cookie HttpOnly, guardar Access Token solo en RAM y cero tokens en localStorage', () => {
    localStorage.setItem(AUTH_TOKEN_KEY, 'legacy-token');
    localStorage.setItem(AUTH_REFRESH_TOKEN_KEY, 'legacy-refresh');

    let resultResponse: LoginResponse | undefined;

    service.login('admin', 'admin123').subscribe((res) => {
      resultResponse = res;
    });

    const req = httpTesting.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(req.request.body).toEqual({ login: 'admin', password: 'admin123' });

    req.flush(mockLoginResponse);
    flushSecurityTimeoutRequest('22');

    expect(resultResponse).toEqual(mockLoginResponse);
    expect(service.currentUser()).toEqual(mockUser);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.getToken()).toBe('jwt-test-token-12345');
    expect(service.getRefreshToken()).toBeNull();
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_REFRESH_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_USER_KEY)).toBe(JSON.stringify(mockUser));
    expect(localStorage.getItem(AUTH_OFFLINE_SESSION_KEY)).toBe('true');
    expect(idleTimer.timeoutMinutes()).toBe(22);
  });

  it('debe limpiar Signals, almacenamiento local y redirigir a /auth/login al hacer logout', () => {
    service.login('admin', 'admin123').subscribe();
    const req = httpTesting.expectOne('/api/v1/auth/login');
    req.flush(mockLoginResponse);
    flushSecurityTimeoutRequest('20');

    expect(service.isAuthenticated()).toBe(true);

    service.logout(true);

    const logoutReq = httpTesting.expectOne('/api/v1/auth/logout');
    expect(logoutReq.request.withCredentials).toBe(true);
    expect(logoutReq.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    logoutReq.flush({ message: 'ok' });

    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(service.getToken()).toBeNull();
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_REFRESH_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_USER_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_OFFLINE_SESSION_KEY)).toBeNull();
    expect(TestBed.inject(ConfigurationService).sessionInactivityTimeoutMinutes()).toBeNull();
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/auth/login']);
  });

  it('debe preservar perfil y marcador de sesión POS offline tras recarga F5 purgando tokens heredados de localStorage', () => {
    localStorage.setItem(AUTH_TOKEN_KEY, 'persisted-jwt-token');
    localStorage.setItem(AUTH_REFRESH_TOKEN_KEY, 'persisted-refresh-token');
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(mockUser));

    const freshService = TestBed.runInInjectionContext(() => new AuthService());

    expect(freshService.currentUser()).toEqual(mockUser);
    expect(freshService.isAuthenticated()).toBe(true);
    expect(freshService.hasOfflineSessionMarker()).toBe(true);
    expect(freshService.getToken()).toBeNull();
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_REFRESH_TOKEN_KEY)).toBeNull();
    freshService.ngOnDestroy();
  });

  it('debe limpiar almacenamiento corrupto si el JSON en localStorage es inválido', () => {
    localStorage.setItem(AUTH_TOKEN_KEY, 'persisted-jwt-token');
    localStorage.setItem(AUTH_USER_KEY, 'invalid-json-{broken');

    const freshService = TestBed.runInInjectionContext(() => new AuthService());

    expect(freshService.currentUser()).toBeNull();
    expect(freshService.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBeNull();
    freshService.ngOnDestroy();
  });

  it('debe enviar tenantIdentifier en el body cuando se proporciona', () => {
    service.login('admin', 'admin123', 'demo-restaurant').subscribe();

    const req = httpTesting.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      login: 'admin',
      password: 'admin123',
      tenantIdentifier: 'demo-restaurant',
    });
    req.flush(mockLoginResponse);
    flushSecurityTimeoutRequest('15');
  });

  it('debe verificar roles y permisos granulares con hasRole y hasPermission', () => {
    const cashierUser: UserDto = {
      ...mockUser,
      role: 'CASHIER',
      permissions: ['pos:access', 'pos:order_create'],
    };
    service['currentUser'].set(cashierUser);

    expect(service.hasRole('CASHIER')).toBe(true);
    expect(service.hasRole('ADMIN_TENANT')).toBe(false);
    expect(service.hasPermission('pos:access')).toBe(true);
    expect(service.hasPermission('company:write')).toBe(false);

    service['currentUser'].set(mockUser);
    expect(service.hasPermission('company:write')).toBe(true);
  });

  it('debe restaurar timeout cacheado por tenantId al reconstruir sesión autenticada tras recarga', () => {
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(mockUser));
    localStorage.setItem(`${SESSION_TIMEOUT_CACHE_PREFIX}${mockUser.tenantId}`, '12');

    const freshAuth = TestBed.runInInjectionContext(() => new AuthService());
    expect(freshAuth.isAuthenticated()).toBe(true);
    expect(TestBed.inject(ConfigurationService).sessionInactivityTimeoutMinutes()).toBe(12);
    freshAuth.ngOnDestroy();
  });

  it('debe enviar POST /api/v1/auth/forgot-password con email y tenantIdentifier opcional', () => {
    let responseMsg: string | undefined;
    service.requestPasswordReset('  ana@tecton.work ', 'mi-negocio').subscribe((res) => {
      responseMsg = res.message;
    });

    const req = httpTesting.expectOne('/api/v1/auth/forgot-password');
    expect(req.request.method).toBe('POST');
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(req.request.body).toEqual({
      email: 'ana@tecton.work',
      tenantIdentifier: 'mi-negocio',
    });
    req.flush({ message: 'Si el correo existe, recibirás instrucciones.' });
    expect(responseMsg).toBe('Si el correo existe, recibirás instrucciones.');
  });

  it('debe enviar POST /api/v1/auth/reset-password con token y nueva contraseña', () => {
    let resolvedSlug: string | null | undefined;
    service.confirmPasswordReset(' raw-token-123 ', 'NewPassword2026!').subscribe((res) => {
      resolvedSlug = res.tenantSlug;
    });

    const req = httpTesting.expectOne('/api/v1/auth/reset-password');
    expect(req.request.method).toBe('POST');
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(req.request.body).toEqual({
      token: 'raw-token-123',
      newPassword: 'NewPassword2026!',
    });
    req.flush({ message: 'Actualizada', tenantSlug: 'mi-negocio' });
    expect(resolvedSlug).toBe('mi-negocio');
  });
});

import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { AuthService, AUTH_TOKEN_KEY, AUTH_USER_KEY } from './auth.service';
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
        r.url === '/api/v1/parameters' &&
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
    idleTimer.stopWatching();
    httpTesting.verify();
    localStorage.clear();
  });

  it('debe inicializarse sin usuario autenticado cuando localStorage está vacío', () => {
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(service.getToken()).toBeNull();
  });

  it('debe autenticar mediante login, actualizar Signals y persistir en localStorage', () => {
    let resultResponse: LoginResponse | undefined;

    service.login('admin', 'admin123').subscribe((res) => {
      resultResponse = res;
    });

    const req = httpTesting.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ login: 'admin', password: 'admin123' });

    req.flush(mockLoginResponse);
    flushSecurityTimeoutRequest('22');

    expect(resultResponse).toEqual(mockLoginResponse);
    expect(service.currentUser()).toEqual(mockUser);
    expect(service.isAuthenticated()).toBe(true);
    expect(service.getToken()).toBe('jwt-test-token-12345');
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBe('jwt-test-token-12345');
    expect(localStorage.getItem(AUTH_USER_KEY)).toBe(JSON.stringify(mockUser));
    expect(idleTimer.timeoutMinutes()).toBe(22);
  });

  it('debe limpiar Signals, remover token de localStorage y redirigir a /auth/login al hacer logout', () => {
    // Simular sesión iniciada
    service.login('admin', 'admin123').subscribe();
    const req = httpTesting.expectOne('/api/v1/auth/login');
    req.flush(mockLoginResponse);
    flushSecurityTimeoutRequest('20');

    expect(service.isAuthenticated()).toBe(true);

    service.logout();

    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(service.getToken()).toBeNull();
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(AUTH_USER_KEY)).toBeNull();
    expect(TestBed.inject(ConfigurationService).sessionInactivityTimeoutMinutes()).toBeNull();
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/auth/login']);
  });

  it('debe restaurar la sesión automáticamente desde localStorage al crearse el servicio', () => {
    localStorage.setItem(AUTH_TOKEN_KEY, 'persisted-jwt-token');
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(mockUser));

    // Crear nueva instancia de TestBed para simular reinicio de la app
    const freshService = TestBed.runInInjectionContext(() => new AuthService());

    expect(freshService.currentUser()).toEqual(mockUser);
    expect(freshService.isAuthenticated()).toBe(true);
    expect(freshService.getToken()).toBe('persisted-jwt-token');
  });

  it('debe limpiar almacenamiento corrupto si el JSON en localStorage es inválido', () => {
    localStorage.setItem(AUTH_TOKEN_KEY, 'persisted-jwt-token');
    localStorage.setItem(AUTH_USER_KEY, 'invalid-json-{broken');

    const freshService = TestBed.runInInjectionContext(() => new AuthService());

    expect(freshService.currentUser()).toBeNull();
    expect(freshService.isAuthenticated()).toBe(false);
    expect(localStorage.getItem(AUTH_TOKEN_KEY)).toBeNull();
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

    // ADMIN_TENANT tiene acceso implícito
    service['currentUser'].set(mockUser);
    expect(service.hasPermission('company:write')).toBe(true);
  });

  it('debe restaurar timeout cacheado por tenantId al reconstruir sesión autenticada tras recarga', () => {
    localStorage.setItem(AUTH_TOKEN_KEY, 'persisted-jwt-token');
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(mockUser));
    localStorage.setItem(`${SESSION_TIMEOUT_CACHE_PREFIX}${mockUser.tenantId}`, '12');

    const freshAuth = TestBed.runInInjectionContext(() => new AuthService());
    expect(freshAuth.isAuthenticated()).toBe(true);
    expect(TestBed.inject(ConfigurationService).sessionInactivityTimeoutMinutes()).toBe(12);
  });
});

import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { authInterceptor, resetAuthInterceptorState } from './auth.interceptor';
import { AuthService, AUTH_OFFLINE_SESSION_KEY, AUTH_USER_KEY } from '../services/auth.service';
import { BranchContextService } from '../services/branch-context.service';
import { BranchDto } from '../models/company.models';

describe('authInterceptor (Cookie HttpOnly Silent Refresh & POS Offline Safeguard)', () => {
  let httpClient: HttpClient;
  let httpTesting: HttpTestingController;
  let authService: AuthService;
  let branchContextService: BranchContextService;
  let routerSpy: { navigate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    localStorage.clear();
    resetAuthInterceptorState();
    routerSpy = { navigate: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        AuthService,
        BranchContextService,
        { provide: Router, useValue: routerSpy },
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });

    httpClient = TestBed.inject(HttpClient);
    httpTesting = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);
    branchContextService = TestBed.inject(BranchContextService);
  });

  afterEach(() => {
    authService.ngOnDestroy();
    httpTesting.verify();
    localStorage.clear();
    resetAuthInterceptorState();
  });

  it('no debe agregar Authorization ni X-Branch-Id en auth público, pero sí withCredentials y X-Requested-With', () => {
    authService.token.set('some-jwt-token');
    const branch: BranchDto = {
      id: 'b-123',
      tenantId: 't-123',
      name: 'Central',
      timezone: 'America/La_Paz',
      isActive: true,
      createdAt: '2026-10-25T10:00:00Z',
    };
    branchContextService.setActiveBranch(branch);

    httpClient.post('/api/v1/auth/login', { login: 'admin', password: '123' }).subscribe();
    const loginReq = httpTesting.expectOne('/api/v1/auth/login');
    expect(loginReq.request.headers.has('Authorization')).toBe(false);
    expect(loginReq.request.headers.has('X-Branch-Id')).toBe(false);
    expect(loginReq.request.withCredentials).toBe(true);
    expect(loginReq.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    loginReq.flush({});

    httpClient.get('/api/v1/auth/check-slug?slug=test').subscribe();
    const slugReq = httpTesting.expectOne('/api/v1/auth/check-slug?slug=test');
    expect(slugReq.request.headers.has('Authorization')).toBe(false);
    slugReq.flush({ available: true });

    httpClient.post('/api/v1/auth/forgot-password', { email: 'admin@tecton.work' }).subscribe();
    const forgotReq = httpTesting.expectOne('/api/v1/auth/forgot-password');
    expect(forgotReq.request.headers.has('Authorization')).toBe(false);
    expect(forgotReq.request.headers.has('X-Branch-Id')).toBe(false);
    expect(forgotReq.request.withCredentials).toBe(true);
    expect(forgotReq.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    forgotReq.flush({ message: 'ok' });

    httpClient.post('/api/v1/auth/reset-password', { token: 'abc', newPassword: 'Password123' }).subscribe();
    const resetReq = httpTesting.expectOne('/api/v1/auth/reset-password');
    expect(resetReq.request.headers.has('Authorization')).toBe(false);
    expect(resetReq.request.headers.has('X-Branch-Id')).toBe(false);
    expect(resetReq.request.withCredentials).toBe(true);
    expect(resetReq.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    resetReq.flush({ message: 'ok', tenantSlug: 'tecton' });
  });

  it('debe agregar Authorization: Bearer <token> desde RAM, withCredentials y X-Branch-Id cuando están presentes', () => {
    authService.token.set('valid-test-token');
    const branch: BranchDto = {
      id: 'branch-uuid-456',
      tenantId: 't-123',
      name: 'Sucursal Central',
      timezone: 'America/La_Paz',
      isActive: true,
      createdAt: '2026-10-25T10:00:00Z',
    };
    branchContextService.setActiveBranch(branch);

    httpClient.get('/api/v1/pos/products').subscribe();

    const req = httpTesting.expectOne('/api/v1/pos/products');
    expect(req.request.headers.get('Authorization')).toBe('Bearer valid-test-token');
    expect(req.request.headers.get('X-Branch-Id')).toBe('branch-uuid-456');
    expect(req.request.withCredentials).toBe(true);
    req.flush([]);
  });

  it('debe realizar Silent Refresh por cookie HttpOnly ante 401 y encolar peticiones concurrentes sin duplicar POST /refresh', () => {
    authService.token.set('expired-access-token');

    let res1: unknown;
    let res2: unknown;

    httpClient.get('/api/v1/pos/products').subscribe((r) => (res1 = r));
    httpClient.get('/api/v1/inventory/stock').subscribe((r) => (res2 = r));

    const initialReq1 = httpTesting.expectOne('/api/v1/pos/products');
    const initialReq2 = httpTesting.expectOne('/api/v1/inventory/stock');

    initialReq1.flush({ message: 'Token expired' }, { status: 401, statusText: 'Unauthorized' });
    initialReq2.flush({ message: 'Token expired' }, { status: 401, statusText: 'Unauthorized' });

    const refreshReqs = httpTesting.match('/api/v1/auth/refresh');
    expect(refreshReqs.length).toBe(1);
    expect(refreshReqs[0].request.withCredentials).toBe(true);
    expect(refreshReqs[0].request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(refreshReqs[0].request.body).toEqual({});

    refreshReqs[0].flush({
      token: 'fresh-access-token-2',
      refreshToken: 'rotated-in-cookie',
    });

    const retriedReq1 = httpTesting.expectOne('/api/v1/pos/products');
    const retriedReq2 = httpTesting.expectOne('/api/v1/inventory/stock');

    expect(retriedReq1.request.headers.get('Authorization')).toBe('Bearer fresh-access-token-2');
    expect(retriedReq2.request.headers.get('Authorization')).toBe('Bearer fresh-access-token-2');

    retriedReq1.flush([{ id: 'prod-1' }]);
    retriedReq2.flush([{ id: 'stock-1' }]);

    expect(res1).toEqual([{ id: 'prod-1' }]);
    expect(res2).toEqual([{ id: 'stock-1' }]);
    expect(authService.getToken()).toBe('fresh-access-token-2');
  });

  it('debe ejecutar logout y redirigir a /auth/login si el refresh falla con 401 real', () => {
    authService.token.set('expired-access-token');

    let caughtError: unknown;
    httpClient.get('/api/v1/pos/products').subscribe({
      error: (err) => (caughtError = err),
    });

    const initialReq = httpTesting.expectOne('/api/v1/pos/products');
    initialReq.flush({}, { status: 401, statusText: 'Unauthorized' });

    const refreshReq = httpTesting.expectOne('/api/v1/auth/refresh');
    refreshReq.flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(caughtError).toBeTruthy();
    expect(authService.getToken()).toBeNull();
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/auth/login']);
  });

  it('debe adquirir token proactivamente en una sola llamada /refresh tras F5 si hay usuario sin token en RAM (0 errores 401)', () => {
    const restoredUser = {
      id: 'u-f5',
      username: 'admin1',
      email: 'admin@test.com',
      role: 'ADMIN_TENANT',
      tenantId: 't-1',
      branchId: 'b-1',
    };
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(restoredUser));
    authService.currentUser.set(restoredUser);
    authService.token.set(null);

    let branchesRes: unknown;
    let companyRes: unknown;
    let shiftRes: unknown;

    httpClient.get('/api/v1/branches').subscribe((r) => (branchesRes = r));
    httpClient.get('/api/v1/company').subscribe((r) => (companyRes = r));
    httpClient.get('/api/v1/finance/shifts/current').subscribe((r) => (shiftRes = r));

    // No debe dispararse ninguna petición de negocio antes de renovar el access token
    expect(httpTesting.match('/api/v1/branches').length).toBe(0);
    expect(httpTesting.match('/api/v1/company').length).toBe(0);
    expect(httpTesting.match('/api/v1/finance/shifts/current').length).toBe(0);

    const refreshReqs = httpTesting.match('/api/v1/auth/refresh');
    expect(refreshReqs.length).toBe(1);
    refreshReqs[0].flush({
      token: 'proactive-jwt-after-f5',
      refreshToken: 'rotated-in-cookie',
    });

    const branchesReq = httpTesting.expectOne('/api/v1/branches');
    const companyReq = httpTesting.expectOne('/api/v1/company');
    const shiftReq = httpTesting.expectOne('/api/v1/finance/shifts/current');

    expect(branchesReq.request.headers.get('Authorization')).toBe('Bearer proactive-jwt-after-f5');
    expect(companyReq.request.headers.get('Authorization')).toBe('Bearer proactive-jwt-after-f5');
    expect(shiftReq.request.headers.get('Authorization')).toBe('Bearer proactive-jwt-after-f5');

    branchesReq.flush([{ id: 'b-1' }]);
    companyReq.flush({ id: 't-1' });
    shiftReq.flush({ id: 'shift-1' });

    expect(branchesRes).toEqual([{ id: 'b-1' }]);
    expect(companyRes).toEqual({ id: 't-1' });
    expect(shiftRes).toEqual({ id: 'shift-1' });
    expect(authService.getToken()).toBe('proactive-jwt-after-f5');
  });

  it('no debe bloquear peticiones con refresh proactivo cuando navigator.onLine es false', () => {
    const restoredUser = {
      id: 'u-offline',
      username: 'cajero1',
      email: null,
      role: 'CASHIER',
      tenantId: 't-1',
      branchId: 'b-1',
    };
    authService.currentUser.set(restoredUser);
    authService.token.set(null);

    const onLineSpy = vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false);
    try {
      let caughtError: unknown;
      httpClient.get('/api/v1/pos/orders').subscribe({
        error: (err) => (caughtError = err),
      });

      expect(httpTesting.match('/api/v1/auth/refresh').length).toBe(0);
      const req = httpTesting.expectOne('/api/v1/pos/orders');
      req.error(new ProgressEvent('error'), { status: 0, statusText: 'Offline' });
      expect(caughtError).toBeTruthy();
    } finally {
      onLineSpy.mockRestore();
    }
  });

  it('debe preservar sesión POS offline (sin logout) si refresh proactivo falla por falta de red (status 0) tras F5', () => {
    const offlineUser = {
      id: 'u-pos',
      username: 'cajero1',
      email: null,
      role: 'CASHIER',
      tenantId: 't-1',
      branchId: 'b-1',
    };
    localStorage.setItem(AUTH_USER_KEY, JSON.stringify(offlineUser));
    localStorage.setItem(AUTH_OFFLINE_SESSION_KEY, 'true');
    authService.currentUser.set(offlineUser);

    let caughtError: unknown;
    httpClient.get('/api/v1/pos/orders').subscribe({
      error: (err) => (caughtError = err),
    });

    const refreshReq = httpTesting.expectOne('/api/v1/auth/refresh');
    refreshReq.error(new ProgressEvent('error'), { status: 0, statusText: 'Unknown Error' });

    expect(caughtError).toBeTruthy();
    expect(authService.isAuthenticated()).toBe(true);
    expect(authService.hasOfflineSessionMarker()).toBe(true);
    expect(routerSpy.navigate).not.toHaveBeenCalled();
  });
});

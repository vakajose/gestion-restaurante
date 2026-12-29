import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, apiRequest, tryBootstrapSession } from './httpClient';
import { tokenStorage } from './tokenStorage';

const SAMPLE_ADMIN = {
  adminId: '00000000-0000-0000-0000-000000000001',
  username: 'superadmin',
  email: 'sa@platform.local',
  fullName: 'Superadmin',
  role: 'SUPERADMIN' as const,
  mustChangePassword: false,
};

describe('httpClient', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    tokenStorage.clear();
    localStorage.clear();
    window.__ENV__ = { API_BASE_URL: '' };
  });

  it('mantiene Access Token exclusivamente en RAM sin escribir secretos en localStorage', () => {
    localStorage.setItem('backoffice_access_token', 'legacy-access');
    localStorage.setItem('backoffice_refresh_token', 'legacy-refresh');

    tokenStorage.saveSession('ram-jwt', null, SAMPLE_ADMIN);

    expect(tokenStorage.getAccessToken()).toBe('ram-jwt');
    expect(tokenStorage.getRefreshToken()).toBeNull();
    expect(localStorage.getItem('backoffice_access_token')).toBeNull();
    expect(localStorage.getItem('backoffice_refresh_token')).toBeNull();
  });

  it('ejecuta refresh single-flight via cookie HttpOnly ante múltiples 401 concurrentes y reintenta con el nuevo token', async () => {
    window.__ENV__ = { API_BASE_URL: '' };
    tokenStorage.saveSession('expired-jwt', null, SAMPLE_ADMIN);

    let refreshCalls = 0;
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input);
      if (url.endsWith('/api/v1/backoffice/auth/refresh')) {
        refreshCalls += 1;
        expect(init?.credentials).toBe('include');
        expect(new Headers(init?.headers).get('X-Requested-With')).toBe('XMLHttpRequest');
        expect(init?.body).toBe(JSON.stringify({}));
        return new Response(
          JSON.stringify({
            accessToken: 'fresh-jwt',
            refreshToken: 'rotated-in-cookie',
            expiresInSeconds: 900,
            admin: SAMPLE_ADMIN,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        );
      }

      const authHeader = new Headers(init?.headers).get('Authorization');
      if (authHeader === 'Bearer expired-jwt') {
        return new Response(JSON.stringify({ detail: 'Token expirado' }), {
          status: 401,
          headers: { 'Content-Type': 'application/json' },
        });
      }

      return new Response(JSON.stringify({ ok: true, endpoint: url }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      });
    });

    vi.stubGlobal('fetch', fetchMock);

    const [r1, r2] = await Promise.all([
      apiRequest<{ ok: boolean }>('/api/v1/backoffice/plans'),
      apiRequest<{ ok: boolean }>('/api/v1/backoffice/dashboard/overview'),
    ]);

    expect(r1.ok).toBe(true);
    expect(r2.ok).toBe(true);
    expect(refreshCalls).toBe(1);
    expect(tokenStorage.getAccessToken()).toBe('fresh-jwt');
    expect(localStorage.getItem('backoffice_access_token')).toBeNull();
    expect(localStorage.getItem('backoffice_refresh_token')).toBeNull();
  });

  it('recupera Access Token en RAM tras recarga F5 mediante tryBootstrapSession()', async () => {
    window.__ENV__ = { API_BASE_URL: '' };
    tokenStorage.updateAdmin(SAMPLE_ADMIN);
    expect(tokenStorage.getAccessToken()).toBeNull();

    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        new Response(
          JSON.stringify({
            accessToken: 'bootstrapped-jwt',
            refreshToken: 'cookie',
            expiresInSeconds: 900,
            admin: SAMPLE_ADMIN,
          }),
          { status: 200, headers: { 'Content-Type': 'application/json' } },
        ),
      ),
    );

    const ok = await tryBootstrapSession();
    expect(ok).toBe(true);
    expect(tokenStorage.getAccessToken()).toBe('bootstrapped-jwt');
  });

  it('parsea ProblemDetail RFC 7807 con errorCode en ApiError', async () => {
    window.__ENV__ = { API_BASE_URL: '' };
    tokenStorage.saveSession('valid-jwt', null, SAMPLE_ADMIN);

    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        new Response(
          JSON.stringify({
            status: 422,
            errorCode: 'LAST_SUPERADMIN_PROTECTED',
            detail: 'No se puede desactivar el último SUPERADMIN activo.',
          }),
          { status: 422, headers: { 'Content-Type': 'application/json' } },
        ),
      ),
    );

    await expect(apiRequest('/api/v1/backoffice/admins/1/status', { method: 'PATCH' })).rejects.toEqual(
      expect.objectContaining<Partial<ApiError>>({
        status: 422,
        errorCode: 'LAST_SUPERADMIN_PROTECTED',
        detail: 'No se puede desactivar el último SUPERADMIN activo.',
      }),
    );
  });
});

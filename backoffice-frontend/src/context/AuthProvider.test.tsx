import { act, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from './authContext';
import {
  AuthProvider,
  BACKOFFICE_IDLE_TIMEOUT_MS,
  BACKOFFICE_WARNING_SECONDS,
} from './AuthProvider';
import { tokenStorage } from '../services/tokenStorage';
import type { PlatformPrincipal } from '../types/api';

const ADMIN: PlatformPrincipal = {
  adminId: 'sa-1',
  username: 'superadmin',
  email: 'sa@platform.local',
  fullName: 'Superadmin',
  role: 'SUPERADMIN',
  mustChangePassword: false,
};

function Probe() {
  const { isAuthenticated, sessionWarningSeconds, continueSession } = useAuth();
  return (
    <div>
      <span data-testid="auth-state">{isAuthenticated ? 'auth' : 'anon'}</span>
      <span data-testid="warn-seconds">{sessionWarningSeconds ?? 'none'}</span>
      <button type="button" onClick={() => void continueSession?.()}>
        Continuar
      </button>
    </div>
  );
}

describe('AuthProvider (Keep-Alive por actividad y modal de inactividad)', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    tokenStorage.clear();
    localStorage.clear();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    tokenStorage.clear();
    localStorage.clear();
  });

  it('renueva silenciosamente el Access Token por cookie HttpOnly mientras hay actividad antes de expirar', async () => {
    tokenStorage.saveSession('jwt-initial', null, ADMIN, 200);

    let refreshCount = 0;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.endsWith('/api/v1/backoffice/auth/me')) {
          return new Response(JSON.stringify(ADMIN), { status: 200 });
        }
        if (url.endsWith('/api/v1/backoffice/auth/refresh')) {
          refreshCount += 1;
          return new Response(
            JSON.stringify({
              accessToken: `jwt-refreshed-${refreshCount}`,
              refreshToken: 'cookie-rotated',
              expiresInSeconds: 900,
              admin: ADMIN,
            }),
            { status: 200 },
          );
        }
        return new Response('{}', { status: 404 });
      }),
    );

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>,
    );

    await act(async () => {
      await Promise.resolve();
      await Promise.resolve();
    });

    expect(screen.getByTestId('auth-state')).toHaveTextContent('auth');

    // Usuario activo trabajando -> dispara renovación proactiva porque quedan <= 3 min en TTL 200s
    await act(async () => {
      window.dispatchEvent(new Event('keydown'));
      await vi.advanceTimersByTimeAsync(30_000);
      await Promise.resolve();
      await Promise.resolve();
    });

    expect(refreshCount).toBe(1);
    expect(tokenStorage.getAccessToken()).toBe('jwt-refreshed-1');
    expect(screen.getByTestId('warn-seconds')).toHaveTextContent('none');
  });

  it('muestra cuenta regresiva de inactividad y permite extender la sesión con continueSession()', async () => {
    tokenStorage.saveSession('jwt-initial', null, ADMIN, 3600);

    let refreshCount = 0;
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        if (url.endsWith('/api/v1/backoffice/auth/me')) {
          return new Response(JSON.stringify(ADMIN), { status: 200 });
        }
        if (url.endsWith('/api/v1/backoffice/auth/refresh')) {
          refreshCount += 1;
          return new Response(
            JSON.stringify({
              accessToken: 'jwt-continued',
              refreshToken: 'cookie-continued',
              expiresInSeconds: 900,
              admin: ADMIN,
            }),
            { status: 200 },
          );
        }
        return new Response('{}', { status: 404 });
      }),
    );

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>,
    );

    await act(async () => {
      await Promise.resolve();
      await Promise.resolve();
    });

    const idleUntilWarning = BACKOFFICE_IDLE_TIMEOUT_MS - BACKOFFICE_WARNING_SECONDS * 1000 + 10_000;
    await act(async () => {
      await vi.advanceTimersByTimeAsync(idleUntilWarning);
    });

    expect(screen.getByTestId('warn-seconds')).not.toHaveTextContent('none');

    await act(async () => {
      screen.getByRole('button', { name: 'Continuar' }).click();
      await Promise.resolve();
      await Promise.resolve();
    });

    expect(refreshCount).toBe(1);
    expect(screen.getByTestId('warn-seconds')).toHaveTextContent('none');
    expect(tokenStorage.getAccessToken()).toBe('jwt-continued');
  });
});

import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AppLayout } from '../components/AppLayout';
import { AuthContext, type AuthContextValue } from './authContext';
import { BrandingProvider } from './BrandingProvider';
import { useBranding } from './brandingContext';
import { ThemeProvider } from './ThemeProvider';
import { LoginPage } from '../pages/LoginPage';
import { PlatformSettingsPage } from '../pages/PlatformSettingsPage';
import type { PlatformPrincipal } from '../types/api';

const SUPERADMIN: PlatformPrincipal = {
  adminId: 'sa-1',
  username: 'superadmin',
  email: 'sa@platform.local',
  fullName: 'Superadmin',
  role: 'SUPERADMIN',
  mustChangePassword: false,
};

function BrandProbe() {
  const { brandName } = useBranding();
  return <span data-testid="brand-probe">{brandName}</span>;
}

describe('BrandingProvider & Dynamic Branding (TASK-706)', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('carga el branding público y actualiza document.title y LoginPage', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        if (String(input).endsWith('/api/v1/public/platform/branding')) {
          return new Response(JSON.stringify({ brandName: 'Tecton Cloud' }), { status: 200 });
        }
        return new Response('{}', { status: 404 });
      }),
    );

    const authCtx: AuthContextValue = {
      admin: null,
      isAuthenticated: false,
      isSuperAdmin: false,
      isBootstrapping: false,
      login: vi.fn(),
      logout: vi.fn(),
      refreshProfile: vi.fn(),
      applyUpdatedPrincipal: vi.fn(),
    };

    render(
      <BrandingProvider>
        <MemoryRouter initialEntries={['/login']}>
          <AuthContext.Provider value={authCtx}>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
            </Routes>
          </AuthContext.Provider>
        </MemoryRouter>
      </BrandingProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('bo-login-brand')).toHaveTextContent('Tecton Cloud — Backoffice');
      expect(document.title).toBe('Tecton Cloud — Control Plane Backoffice');
    });
  });

  it('usa fallback "Tecton" cuando el endpoint público falla o responde vacío', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => new Response('{}', { status: 503 })),
    );

    render(
      <BrandingProvider>
        <BrandProbe />
      </BrandingProvider>,
    );

    await waitFor(() => {
      expect(screen.getByTestId('brand-probe')).toHaveTextContent('Tecton');
      expect(document.title).toBe('Tecton — Control Plane Backoffice');
    });
  });

  it('refresca el branding activo en AppLayout y document.title al guardar platform.brand_name', async () => {
    let currentBrand = 'Tecton';
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
        const url = String(input);
        if (url.endsWith('/api/v1/public/platform/branding')) {
          return new Response(JSON.stringify({ brandName: currentBrand }), { status: 200 });
        }
        if (url.endsWith('/api/v1/backoffice/settings') && (!init?.method || init.method === 'GET')) {
          return new Response(
            JSON.stringify([
              {
                key: 'platform.brand_name',
                value: currentBrand,
                valueType: 'STRING',
                description: 'Nombre de la plataforma',
                updatedAt: '2026-11-20T12:00:00Z',
                updatedBy: null,
              },
            ]),
            { status: 200 },
          );
        }
        if (url.endsWith('/api/v1/backoffice/settings/platform.brand_name') && init?.method === 'PUT') {
          const parsed = JSON.parse(String(init.body ?? '{}')) as { value: string };
          currentBrand = parsed.value;
          return new Response(
            JSON.stringify({
              key: 'platform.brand_name',
              value: currentBrand,
              valueType: 'STRING',
              description: 'Nombre de la plataforma',
              updatedAt: '2026-11-20T12:05:00Z',
              updatedBy: 'sa-1',
            }),
            { status: 200 },
          );
        }
        return new Response('{}', { status: 404 });
      }),
    );

    const authCtx: AuthContextValue = {
      admin: SUPERADMIN,
      isAuthenticated: true,
      isSuperAdmin: true,
      isBootstrapping: false,
      login: vi.fn(),
      logout: vi.fn(),
      refreshProfile: vi.fn(),
      applyUpdatedPrincipal: vi.fn(),
    };

    render(
      <ThemeProvider>
        <BrandingProvider>
          <MemoryRouter initialEntries={['/platform/settings']}>
            <AuthContext.Provider value={authCtx}>
              <Routes>
                <Route element={<AppLayout />}>
                  <Route path="/platform/settings" element={<PlatformSettingsPage />} />
                </Route>
              </Routes>
            </AuthContext.Provider>
          </MemoryRouter>
        </BrandingProvider>
      </ThemeProvider>,
    );

    expect(await screen.findByTestId('bo-brand-name')).toHaveTextContent('Tecton');

    const input = await screen.findByLabelText('platform.brand_name');
    const user = userEvent.setup();
    await user.clear(input);
    await user.type(input, 'Tecton Pro');
    await user.click(screen.getByRole('button', { name: /Guardar Cambio/i }));

    await waitFor(() => {
      expect(screen.getByTestId('bo-brand-name')).toHaveTextContent('Tecton Pro');
      expect(document.title).toBe('Tecton Pro — Control Plane Backoffice');
    });
  });
});

import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthContext } from '../context/authContext';
import { BrandingContext } from '../context/brandingContext';
import { operationsApi } from '../services/backofficeApi';
import { PlatformSettingsPage } from './PlatformSettingsPage';

describe('PlatformSettingsPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('renderiza parámetros de rate limiting con ayuda de recarga en caliente y permite guardar cambios', async () => {
    const user = userEvent.setup();
    vi.spyOn(operationsApi, 'listSettings').mockResolvedValue([
      {
        key: 'security.rate_limit.enabled',
        value: 'true',
        valueType: 'BOOLEAN',
        description: 'Activa o desactiva el Rate Limiting adaptativo',
        updatedAt: '2026-11-25T12:00:00Z',
        updatedBy: null,
      },
      {
        key: 'security.rate_limit.login_per_account_per_minute',
        value: '10',
        valueType: 'NUMBER',
        description: 'Máximo de intentos de login por minuto por clave compuesta',
        updatedAt: '2026-11-25T12:00:00Z',
        updatedBy: null,
      },
    ]);
    const updateSpy = vi.spyOn(operationsApi, 'updateSetting').mockResolvedValue({
      key: 'security.rate_limit.login_per_account_per_minute',
      value: '15',
      valueType: 'NUMBER',
      description: 'Máximo de intentos de login por minuto por clave compuesta',
      updatedAt: '2026-11-25T12:05:00Z',
      updatedBy: 'admin-1',
    });

    render(
      <AuthContext.Provider
        value={{
          admin: {
            adminId: 'admin-1',
            username: 'superadmin',
            email: 'sa@platform.local',
            fullName: 'Superadmin',
            role: 'SUPERADMIN',
            mustChangePassword: false,
          },
          isAuthenticated: true,
          isSuperAdmin: true,
          isBootstrapping: false,
          login: vi.fn(),
          logout: vi.fn(),
          refreshProfile: vi.fn(),
          applyUpdatedPrincipal: vi.fn(),
        }}
      >
        <BrandingContext.Provider
          value={{
            brandName: 'Tecton',
            refreshBranding: vi.fn(),
            setBrandName: vi.fn(),
          }}
        >
          <PlatformSettingsPage />
        </BrandingContext.Provider>
      </AuthContext.Provider>,
    );

    const limitInput = await screen.findByLabelText('security.rate_limit.login_per_account_per_minute');
    expect(limitInput).toHaveAttribute('type', 'number');
    expect(screen.getAllByText(/Se aplica en caliente sin reiniciar/i).length).toBeGreaterThan(0);

    await user.clear(limitInput);
    await user.type(limitInput, '15');

    const saveButtons = screen.getAllByRole('button', { name: /Guardar Cambio/i });
    await user.click(saveButtons[1]);

    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledWith('security.rate_limit.login_per_account_per_minute', '15');
    });
    expect(
      await screen.findByText(/Parámetro "security\.rate_limit\.login_per_account_per_minute" actualizado/i),
    ).toBeInTheDocument();
  });

  it('filtra parámetros de plataforma por texto y categoría desde el buscador', async () => {
    const user = userEvent.setup();
    vi.spyOn(operationsApi, 'listSettings').mockResolvedValue([
      {
        key: 'storage.active_provider',
        value: 'LOCAL',
        valueType: 'STRING',
        description: 'Proveedor activo',
        updatedAt: null,
        updatedBy: null,
      },
      {
        key: 'security.rate_limit.enabled',
        value: 'true',
        valueType: 'BOOLEAN',
        description: 'Activa o desactiva el Rate Limiting adaptativo',
        updatedAt: null,
        updatedBy: null,
      },
    ]);

    render(
      <AuthContext.Provider
        value={{
          admin: {
            adminId: 'admin-1',
            username: 'superadmin',
            email: null,
            fullName: 'Superadmin',
            role: 'SUPERADMIN',
            mustChangePassword: false,
          },
          isAuthenticated: true,
          isSuperAdmin: true,
          isBootstrapping: false,
          login: vi.fn(),
          logout: vi.fn(),
          refreshProfile: vi.fn(),
          applyUpdatedPrincipal: vi.fn(),
        }}
      >
        <BrandingContext.Provider
          value={{
            brandName: 'Tecton',
            refreshBranding: vi.fn(),
            setBrandName: vi.fn(),
          }}
        >
          <PlatformSettingsPage />
        </BrandingContext.Provider>
      </AuthContext.Provider>,
    );

    const searchInput = await screen.findByLabelText(/Buscar parámetro de plataforma/i);
    await user.type(searchInput, 'rate_limit');

    expect(screen.getByText('security.rate_limit.enabled')).toBeInTheDocument();
    expect(screen.queryByText('storage.active_provider')).not.toBeInTheDocument();

    await user.clear(searchInput);
    await user.click(screen.getByRole('button', { name: 'Storage' }));
    expect(screen.getByText('storage.active_provider')).toBeInTheDocument();
    expect(screen.queryByText('security.rate_limit.enabled')).not.toBeInTheDocument();
  });
});

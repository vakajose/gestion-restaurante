import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { tenantsApi } from '../../services/backofficeApi';
import type { TenantProgramsAndMenuDto } from '../../types/api';
import { TenantProgramsMenuTab } from './TenantProgramsMenuTab';

const SAMPLE_RESPONSE: TenantProgramsAndMenuDto = {
  tenantId: 'tenant-1',
  businessVertical: 'GYM',
  inheritedProgramCodes: ['POS_TERMINAL', 'CRM_CUSTOMERS', 'ACCESS_KIOSK'],
  effectiveProgramCodes: ['POS_TERMINAL', 'CRM_CUSTOMERS', 'ACCESS_KIOSK'],
  overrides: [],
  hasCustomMenu: false,
  menuSections: [
    {
      id: 'daily-ops',
      caption: 'Operaciones Diarias',
      visible: true,
      items: [
        {
          id: 'customers',
          label: 'Clientes',
          shortLabel: 'Clientes',
          icon: 'id-card',
          route: '/customers',
          testId: 'nav-customers',
          visible: true,
          programCode: 'CRM_CUSTOMERS',
          children: [],
        },
      ],
    },
  ],
  availablePrograms: [
    {
      code: 'POS_TERMINAL',
      parentCode: null,
      routePath: '/pos',
      queryParams: {},
      defaultLabel: 'Punto de Venta (POS)',
      defaultShortLabel: 'POS',
      defaultIcon: 'pos-terminal',
      testId: 'nav-pos',
      exactRoute: false,
      module: 'POS',
      sortOrder: 10,
      active: true,
      permissions: ['pos:access'],
    },
    {
      code: 'POS_KDS',
      parentCode: 'POS_TERMINAL',
      routePath: '/pos',
      queryParams: { view: 'kds' },
      defaultLabel: 'Monitor de Cocina (KDS)',
      defaultShortLabel: 'KDS',
      defaultIcon: 'chef-hat',
      testId: 'nav-pos-kds',
      exactRoute: false,
      module: 'POS',
      sortOrder: 15,
      active: true,
      permissions: ['pos:kds'],
    },
    {
      code: 'CRM_CUSTOMERS',
      parentCode: null,
      routePath: '/customers',
      queryParams: {},
      defaultLabel: 'Clientes',
      defaultShortLabel: 'Clientes',
      defaultIcon: 'id-card',
      testId: 'nav-customers',
      exactRoute: false,
      module: 'CRM',
      sortOrder: 30,
      active: true,
      permissions: ['customers:read'],
    },
    {
      code: 'ACCESS_KIOSK',
      parentCode: null,
      routePath: '/subscriptions/kiosk',
      queryParams: {},
      defaultLabel: 'Kiosco de Acceso',
      defaultShortLabel: 'Kiosco',
      defaultIcon: 'qr-code',
      testId: 'nav-gym-kiosk',
      exactRoute: false,
      module: 'ACCESS',
      sortOrder: 50,
      active: true,
      permissions: ['access:checkin_kiosk'],
    },
  ],
};

describe('TenantProgramsMenuTab', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('calcula deltas GRANT/REVOKE mínimos al alternar programas heredados y no heredados', async () => {
    vi.spyOn(tenantsApi, 'getProgramsAndMenu').mockResolvedValue(SAMPLE_RESPONSE);
    const updateProgramsSpy = vi.spyOn(tenantsApi, 'updatePrograms').mockResolvedValue({
      ...SAMPLE_RESPONSE,
      effectiveProgramCodes: ['POS_TERMINAL', 'CRM_CUSTOMERS', 'POS_KDS'],
      overrides: [
        { programCode: 'POS_KDS', effect: 'GRANT', reason: 'Barra cafe', updatedAt: '2026-11-28T00:00:00Z' },
        { programCode: 'ACCESS_KIOSK', effect: 'REVOKE', reason: 'Barra cafe', updatedAt: '2026-11-28T00:00:00Z' },
      ],
    });

    const onSuccess = vi.fn();
    render(
      <TenantProgramsMenuTab
        tenantId="tenant-1"
        isSuperAdmin={true}
        onError={vi.fn()}
        onSuccess={onSuccess}
      />,
    );

    const kdsCheckbox = await screen.findByLabelText(/Monitor de Cocina \(KDS\)/i);
    const kioskCheckbox = screen.getByLabelText(/Kiosco de Acceso/i);
    const user = userEvent.setup();

    await user.click(kdsCheckbox);
    await user.click(kioskCheckbox);

    const reasonInput = screen.getByLabelText(/Motivo del ajuste de programas/i);
    await user.type(reasonInput, 'Barra cafe');

    await user.click(screen.getByRole('button', { name: /Guardar Programas/i }));

    await waitFor(() => {
      expect(updateProgramsSpy).toHaveBeenCalledTimes(1);
    });

    expect(updateProgramsSpy).toHaveBeenCalledWith('tenant-1', {
      overrides: [
        { programCode: 'POS_KDS', effect: 'GRANT', reason: 'Barra cafe' },
        { programCode: 'ACCESS_KIOSK', effect: 'REVOKE', reason: 'Barra cafe' },
      ],
    });
    expect(onSuccess).toHaveBeenCalled();
  });

  it('soporta Copy-on-Write en menú del tenant y reversión al rubro base', async () => {
    vi.spyOn(tenantsApi, 'getProgramsAndMenu').mockResolvedValue(SAMPLE_RESPONSE);
    const updateMenuSpy = vi.spyOn(tenantsApi, 'updateMenu').mockResolvedValue({
      ...SAMPLE_RESPONSE,
      hasCustomMenu: true,
    });
    const resetMenuSpy = vi.spyOn(tenantsApi, 'resetMenu').mockResolvedValue({
      ...SAMPLE_RESPONSE,
      hasCustomMenu: false,
    });

    render(
      <TenantProgramsMenuTab
        tenantId="tenant-1"
        isSuperAdmin={true}
        onError={vi.fn()}
        onSuccess={vi.fn()}
      />,
    );

    const customerInput = await screen.findByLabelText('Título de grupo customers');
    const user = userEvent.setup();
    await user.clear(customerInput);
    await user.type(customerInput, 'Socios VIP');

    await user.click(screen.getByRole('button', { name: /Guardar Menú Personalizado/i }));
    await waitFor(() => {
      expect(updateMenuSpy).toHaveBeenCalledTimes(1);
    });

    const resetBtn = await screen.findByRole('button', { name: /Volver a heredar del rubro/i });
    await user.click(resetBtn);
    await waitFor(() => {
      expect(resetMenuSpy).toHaveBeenCalledWith('tenant-1');
    });
  });
});

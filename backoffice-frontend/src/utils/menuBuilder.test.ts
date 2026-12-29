import { describe, expect, it } from 'vitest';
import {
  ERP_SCREEN_PRESETS,
  MENU_ICON_OPTIONS,
  deriveHubPreviewModel,
  isTabModuleRoute,
  movePinnedAppId,
  togglePinnedAppId,
} from './menuBuilder';

describe('menuBuilder presets (Sprint 10)', () => {
  it('incluye staff (/staff), scheduling (/scheduling) y reports-center (/reports) en ERP_SCREEN_PRESETS', () => {
    const staff = ERP_SCREEN_PRESETS.find((p) => p.id === 'staff');
    const scheduling = ERP_SCREEN_PRESETS.find((p) => p.id === 'scheduling');
    const reports = ERP_SCREEN_PRESETS.find((p) => p.id === 'reports-center');

    expect(staff).toBeDefined();
    expect(staff?.route).toBe('/staff');
    expect(staff?.programCode).toBe('STAFF_MANAGEMENT');

    expect(scheduling).toBeDefined();
    expect(scheduling?.route).toBe('/scheduling');
    expect(scheduling?.programCode).toBe('SCHEDULING_CALENDAR');

    expect(reports).toBeDefined();
    expect(reports?.route).toBe('/reports');
    expect(reports?.programCode).toBe('REPORTS_CENTER');
  });

  it('incluye pie-chart, tune y trash-bin en MENU_ICON_OPTIONS y consolida empresa/roles/papelera bajo /company', () => {
    expect(MENU_ICON_OPTIONS.some((o) => o.value === 'pie-chart')).toBe(true);
    expect(MENU_ICON_OPTIONS.some((o) => o.value === 'tune')).toBe(true);
    expect(MENU_ICON_OPTIONS.some((o) => o.value === 'trash-bin')).toBe(true);

    const companyPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'company');
    const branchesPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'company-branches');
    const usersPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'users');
    const rolesPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'roles');
    const trashPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'company-trash');
    const paramsPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'parameters');

    expect(companyPreset?.route).toBe('/company');
    expect(companyPreset?.queryParams).toEqual({ tab: 'company' });
    expect(branchesPreset?.route).toBe('/company');
    expect(branchesPreset?.queryParams).toEqual({ tab: 'branches' });
    expect(usersPreset?.route).toBe('/company');
    expect(usersPreset?.queryParams).toEqual({ tab: 'users' });
    expect(rolesPreset?.route).toBe('/company');
    expect(rolesPreset?.queryParams).toEqual({ tab: 'roles' });
    expect(rolesPreset?.anyPermissions).toContain('roles:manage');
    expect(trashPreset?.route).toBe('/company');
    expect(trashPreset?.queryParams).toEqual({ tab: 'trash' });
    expect(trashPreset?.programCode).toBe('COMPANY_RECYCLE_BIN');
    expect(paramsPreset?.icon).toBe('tune');
  });

  it('proyecta el modelo Hub /apps + Sidebar fijado (PB-108) y gestiona pines por defecto', () => {
    expect(isTabModuleRoute('/catalog')).toBe(true);
    expect(isTabModuleRoute('/inventory')).toBe(true);
    expect(isTabModuleRoute('/company')).toBe(true);
    expect(isTabModuleRoute('/pos')).toBe(false);

    const preview = deriveHubPreviewModel(
      [
        {
          id: 'ops',
          caption: 'Operación',
          visible: true,
          items: [
            {
              id: 'pos',
              label: 'Punto de Venta',
              shortLabel: 'POS',
              icon: 'pos-terminal',
              route: '/pos',
              testId: 'nav-pos',
              visible: true,
              children: [],
            },
            {
              id: 'catalog',
              label: 'Catálogo',
              shortLabel: 'Catálogo',
              icon: 'store',
              route: '/catalog',
              testId: 'nav-catalog',
              visible: true,
              children: [
                {
                  id: 'catalog-dishes',
                  label: 'Productos',
                  route: '/catalog',
                  queryParams: { tab: 'dishes' },
                  testId: 'nav-catalog-dishes',
                  visible: true,
                },
                {
                  id: 'catalog-hidden',
                  label: 'Oculta',
                  route: '/catalog',
                  queryParams: { tab: 'menus' },
                  testId: 'nav-catalog-menus',
                  visible: false,
                },
              ],
            },
          ],
        },
      ],
      ['pos'],
    );

    expect(preview.pinnedApps.map((a) => a.id)).toEqual(['pos']);
    expect(preview.hubSections[0].items[1].tabsCount).toBe(1);

    const toggled = togglePinnedAppId(['pos', 'catalog'], 'finance');
    expect(toggled).toEqual(['pos', 'catalog', 'finance']);
    expect(togglePinnedAppId(toggled, 'catalog')).toEqual(['pos', 'finance']);
    expect(movePinnedAppId(['pos', 'catalog', 'finance'], 2, -1)).toEqual([
      'pos',
      'finance',
      'catalog',
    ]);
  });
});

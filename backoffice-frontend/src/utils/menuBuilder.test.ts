import { describe, expect, it } from 'vitest';
import { ERP_SCREEN_PRESETS, MENU_ICON_OPTIONS } from './menuBuilder';

describe('menuBuilder presets (Sprint 10)', () => {
  it('incluye gym-coaches (/coaches) y reports-center (/reports) en ERP_SCREEN_PRESETS', () => {
    const coaches = ERP_SCREEN_PRESETS.find((p) => p.id === 'gym-coaches');
    const reports = ERP_SCREEN_PRESETS.find((p) => p.id === 'reports-center');

    expect(coaches).toBeDefined();
    expect(coaches?.route).toBe('/coaches');
    expect(coaches?.programCode).toBe('COACHES_MANAGEMENT');

    expect(reports).toBeDefined();
    expect(reports?.route).toBe('/reports');
    expect(reports?.programCode).toBe('REPORTS_CENTER');
  });

  it('incluye pie-chart en MENU_ICON_OPTIONS y permiso roles:read en el preset de roles', () => {
    expect(MENU_ICON_OPTIONS.some((o) => o.value === 'pie-chart')).toBe(true);
    const rolesPreset = ERP_SCREEN_PRESETS.find((p) => p.id === 'roles');
    expect(rolesPreset?.route).toBe('/users/roles');
    expect(rolesPreset?.anyPermissions).toContain('roles:read');
  });
});

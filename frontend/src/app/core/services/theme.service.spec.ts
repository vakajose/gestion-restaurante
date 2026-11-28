import { TestBed } from '@angular/core/testing';
import {
  CURATED_THEMES,
  THEME_STORAGE_KEY,
  ThemeService,
  UI_PREFERENCES_STORAGE_KEY,
} from './theme.service';

describe('ThemeService (Design System v3.1)', () => {
  let service: ThemeService;

  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
    document.documentElement.removeAttribute('data-theme');
    document.documentElement.removeAttribute('data-surface');
    document.documentElement.removeAttribute('data-brand');
    TestBed.configureTestingModule({
      providers: [ThemeService],
    });
    service = TestBed.inject(ThemeService);
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
    document.documentElement.removeAttribute('data-theme');
    document.documentElement.removeAttribute('data-surface');
    document.documentElement.removeAttribute('data-brand');
  });

  it('should default to tecton-light curated theme with 8 curated themes across 4 families', () => {
    expect(service).toBeTruthy();
    expect(CURATED_THEMES.length).toBe(8);
    expect(service.activeThemeId()).toBe('tecton-light');
    expect(service.activeFamily()).toBe('tecton');
    expect(service.isDarkMode()).toBe(false);
    expect(service.sidebarCollapseMode()).toBe('mini-rail');
    expect(document.documentElement.getAttribute('data-theme')).toBe('tecton-light');

    service.setThemeFamily('ocean');
    expect(service.activeThemeId()).toBe('ocean-light');
    service.setTheme(true);
    expect(service.activeThemeId()).toBe('ocean-dark');

    service.setThemeFamily('wine');
    expect(service.activeThemeId()).toBe('wine-dark');
    service.setTheme(false);
    expect(service.activeThemeId()).toBe('wine-light');
  });

  it('should toggle dark/light within the active curated family', () => {
    service.setThemeById('forest-light');
    expect(service.activeFamily()).toBe('forest');
    expect(service.isDarkMode()).toBe(false);
    expect(document.documentElement.getAttribute('data-theme')).toBe('forest-light');
    expect(document.documentElement.classList.contains('dark')).toBe(false);

    service.toggleTheme();
    expect(service.activeThemeId()).toBe('forest-dark');
    expect(service.isDarkMode()).toBe(true);
    expect(document.documentElement.getAttribute('data-theme')).toBe('forest-dark');
    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');

    service.toggleTheme();
    expect(service.activeThemeId()).toBe('forest-light');
    expect(localStorage.getItem(THEME_STORAGE_KEY)).toBe('light');
  });

  it('should switch curated family preserving dark/light mode and persist preferences', () => {
    service.setTheme(true);
    expect(service.activeThemeId()).toBe('tecton-dark');

    service.setThemeFamily('forest');
    expect(service.activeThemeId()).toBe('forest-dark');
    expect(document.documentElement.getAttribute('data-theme')).toBe('forest-dark');

    const stored = JSON.parse(localStorage.getItem(UI_PREFERENCES_STORAGE_KEY) || '{}');
    expect(stored.activeThemeId).toBe('forest-dark');
    expect(stored.themeMode).toBe('dark');
  });

  it('should toggle desktop sidebar collapse state and mode', () => {
    expect(service.isDesktopSidebarCollapsed()).toBe(false);
    service.toggleDesktopSidebar();
    expect(service.isDesktopSidebarCollapsed()).toBe(true);

    service.setSidebarCollapseMode('full-hide');
    expect(service.sidebarCollapseMode()).toBe('full-hide');
  });

  it('should reset all preferences to tecton-light defaults', () => {
    service.setThemeById('forest-dark');
    service.setSidebarCollapseMode('full-hide');
    service.setDesktopSidebarCollapsed(true);

    service.resetToDefaults();
    expect(service.activeThemeId()).toBe('tecton-light');
    expect(service.isDarkMode()).toBe(false);
    expect(service.sidebarCollapseMode()).toBe('mini-rail');
    expect(service.isDesktopSidebarCollapsed()).toBe(false);
    expect(document.documentElement.getAttribute('data-theme')).toBe('tecton-light');
  });
});

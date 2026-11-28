import { Injectable, signal, effect, inject, PLATFORM_ID, computed } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';

export const THEME_STORAGE_KEY = 'app_theme';
export const UI_PREFERENCES_STORAGE_KEY = 'app_ui_preferences';

export type ThemeId =
  | 'tecton-light'
  | 'tecton-dark'
  | 'forest-light'
  | 'forest-dark'
  | 'ocean-light'
  | 'ocean-dark'
  | 'wine-light'
  | 'wine-dark';
export type ThemeFamily = 'tecton' | 'forest' | 'ocean' | 'wine';
export type ThemeMode = 'light' | 'dark';
export type SidebarCollapseMode = 'mini-rail' | 'full-hide';

export const THEME_FAMILY_LABELS: Record<ThemeFamily, string> = {
  tecton: 'Tecton',
  forest: 'Forest',
  ocean: 'Océano',
  wine: 'Burdeos',
};

export interface CuratedThemeDefinition {
  id: ThemeId;
  family: ThemeFamily;
  mode: ThemeMode;
  label: string;
  description: string;
  swatches: {
    canvas: string;
    surface: string;
    primary: string;
    accent: string;
  };
}

export const CURATED_THEMES: readonly CuratedThemeDefinition[] = [
  {
    id: 'tecton-light',
    family: 'tecton',
    mode: 'light',
    label: 'Tecton Claro',
    description: 'Slate claro, tarjetas nítidas, Azul marca y acento Naranja',
    swatches: {
      canvas: '#EEF2F7',
      surface: '#FFFFFF',
      primary: '#5D87FF',
      accent: '#EA580C',
    },
  },
  {
    id: 'tecton-dark',
    family: 'tecton',
    mode: 'dark',
    label: 'Tecton Oscuro',
    description: 'Azul noche suave, superficies elevadas y acento Naranja',
    swatches: {
      canvas: '#141C2B',
      surface: '#1E293B',
      primary: '#5D87FF',
      accent: '#F97316',
    },
  },
  {
    id: 'forest-light',
    family: 'forest',
    mode: 'light',
    label: 'Forest Claro',
    description: 'Butter Cream, sidebar Forest Green y acento Rojo Terracota',
    swatches: {
      canvas: '#F4EAD5',
      surface: '#FCF8EE',
      primary: '#1E3B2F',
      accent: '#B9382C',
    },
  },
  {
    id: 'forest-dark',
    family: 'forest',
    mode: 'dark',
    label: 'Forest Oscuro',
    description: 'Bosque profundo suave, títulos crema y acento Terracota',
    swatches: {
      canvas: '#13201A',
      surface: '#1C2E26',
      primary: '#4F9D7A',
      accent: '#DF5A49',
    },
  },
  {
    id: 'ocean-light',
    family: 'ocean',
    mode: 'light',
    label: 'Océano Claro',
    description: 'Slate costero fresco, cian profundo y acento Naranja',
    swatches: {
      canvas: '#EDF4F7',
      surface: '#FFFFFF',
      primary: '#0E7490',
      accent: '#EA580C',
    },
  },
  {
    id: 'ocean-dark',
    family: 'ocean',
    mode: 'dark',
    label: 'Océano Oscuro',
    description: 'Slate abisal nocturno, cian luminoso y acento Naranja',
    swatches: {
      canvas: '#0F1B24',
      surface: '#172834',
      primary: '#22D3EE',
      accent: '#EA580C',
    },
  },
  {
    id: 'wine-light',
    family: 'wine',
    mode: 'light',
    label: 'Burdeos Claro',
    description: 'Piedra rosa cálida, burdeos ejecutivo y acento Ámbar',
    swatches: {
      canvas: '#F6F0F2',
      surface: '#FFFFFF',
      primary: '#881337',
      accent: '#D97706',
    },
  },
  {
    id: 'wine-dark',
    family: 'wine',
    mode: 'dark',
    label: 'Burdeos Oscuro',
    description: 'Ciruela nocturno, rosa carmesí y acento Ámbar dorado',
    swatches: {
      canvas: '#1C1216',
      surface: '#291B20',
      primary: '#FB7185',
      accent: '#D97706',
    },
  },
];

export interface UiThemePreferences {
  activeThemeId: ThemeId;
  themeMode: ThemeMode;
  sidebarCollapseMode: SidebarCollapseMode;
  isDesktopSidebarCollapsed: boolean;
}

const DEFAULT_PREFERENCES: UiThemePreferences = {
  activeThemeId: 'tecton-light',
  themeMode: 'light',
  sidebarCollapseMode: 'mini-rail',
  isDesktopSidebarCollapsed: false,
};

export function isValidThemeId(val: unknown): val is ThemeId {
  return typeof val === 'string' && CURATED_THEMES.some((t) => t.id === val);
}

@Injectable({
  providedIn: 'root',
})
export class ThemeService {
  private readonly platformId = inject(PLATFORM_ID);

  readonly themes = CURATED_THEMES;
  readonly activeThemeId = signal<ThemeId>(DEFAULT_PREFERENCES.activeThemeId);
  readonly activeTheme = computed<CuratedThemeDefinition>(
    () => CURATED_THEMES.find((t) => t.id === this.activeThemeId()) ?? CURATED_THEMES[0]
  );
  readonly activeFamily = computed<ThemeFamily>(() => this.activeTheme().family);
  readonly isDarkMode = computed<boolean>(() => this.activeTheme().mode === 'dark');
  readonly themeMode = computed<ThemeMode>(() => this.activeTheme().mode);
  readonly sidebarCollapseMode = signal<SidebarCollapseMode>(DEFAULT_PREFERENCES.sidebarCollapseMode);
  readonly isDesktopSidebarCollapsed = signal<boolean>(DEFAULT_PREFERENCES.isDesktopSidebarCollapsed);

  constructor() {
    if (this.isBrowser()) {
      this.hydrateFromStorage();
      this.applyDomAttributes();
    }

    effect(() => {
      const theme = this.activeTheme();
      const collapseMode = this.sidebarCollapseMode();
      const collapsed = this.isDesktopSidebarCollapsed();

      if (this.isBrowser()) {
        this.applyDomAttributes(theme);
        this.persistPreferences({
          activeThemeId: theme.id,
          themeMode: theme.mode,
          sidebarCollapseMode: collapseMode,
          isDesktopSidebarCollapsed: collapsed,
        });
      }
    });
  }

  setThemeById(themeId: ThemeId): void {
    if (!isValidThemeId(themeId)) {
      return;
    }
    this.activeThemeId.set(themeId);
    if (this.isBrowser()) {
      this.applyDomAttributes();
      this.persistPreferences();
    }
  }

  setThemeFamily(family: ThemeFamily): void {
    const mode = this.themeMode();
    const target = CURATED_THEMES.find((t) => t.family === family && t.mode === mode);
    if (target) {
      this.setThemeById(target.id);
    }
  }

  toggleTheme(): void {
    this.setTheme(!this.isDarkMode());
  }

  setTheme(dark: boolean): void {
    const family = this.activeFamily();
    const targetMode: ThemeMode = dark ? 'dark' : 'light';
    const target = CURATED_THEMES.find((t) => t.family === family && t.mode === targetMode);
    this.setThemeById(target ? target.id : dark ? 'tecton-dark' : 'tecton-light');
  }

  setSidebarCollapseMode(mode: SidebarCollapseMode): void {
    this.sidebarCollapseMode.set(mode);
    if (this.isBrowser()) {
      this.persistPreferences();
    }
  }

  toggleDesktopSidebar(): void {
    this.setDesktopSidebarCollapsed(!this.isDesktopSidebarCollapsed());
  }

  setDesktopSidebarCollapsed(collapsed: boolean): void {
    this.isDesktopSidebarCollapsed.set(collapsed);
    if (this.isBrowser()) {
      this.persistPreferences();
    }
  }

  /**
   * Aplica valores predeterminados corporativos únicamente si el operador no tiene
   * una preferencia personalizada activa en localStorage, o si force = true.
   */
  applyCompanyDefaults(defaults: Partial<UiThemePreferences>, force = false): void {
    if (!force && this.isBrowser() && localStorage.getItem(UI_PREFERENCES_STORAGE_KEY)) {
      return;
    }
    if (defaults.activeThemeId && isValidThemeId(defaults.activeThemeId)) {
      this.activeThemeId.set(defaults.activeThemeId);
    } else if (defaults.themeMode !== undefined) {
      this.setTheme(defaults.themeMode === 'dark');
    }
    if (defaults.sidebarCollapseMode !== undefined) {
      this.sidebarCollapseMode.set(defaults.sidebarCollapseMode);
    }
    if (this.isBrowser()) {
      this.applyDomAttributes();
      this.persistPreferences();
    }
  }

  resetToDefaults(): void {
    this.activeThemeId.set(DEFAULT_PREFERENCES.activeThemeId);
    this.sidebarCollapseMode.set(DEFAULT_PREFERENCES.sidebarCollapseMode);
    this.isDesktopSidebarCollapsed.set(false);
    if (this.isBrowser()) {
      this.applyDomAttributes();
      this.persistPreferences();
    }
  }

  private hydrateFromStorage(): void {
    const savedTheme = localStorage.getItem(THEME_STORAGE_KEY);
    const rawPrefs = localStorage.getItem(UI_PREFERENCES_STORAGE_KEY);

    if (rawPrefs) {
      try {
        const parsed = JSON.parse(rawPrefs) as Partial<UiThemePreferences> & {
          brandPalette?: string;
        };
        if (isValidThemeId(parsed.activeThemeId)) {
          this.activeThemeId.set(parsed.activeThemeId);
        } else if (parsed.themeMode === 'dark' || savedTheme === 'dark') {
          this.activeThemeId.set('tecton-dark');
        } else {
          this.activeThemeId.set('tecton-light');
        }

        if (parsed.sidebarCollapseMode && ['mini-rail', 'full-hide'].includes(parsed.sidebarCollapseMode)) {
          this.sidebarCollapseMode.set(parsed.sidebarCollapseMode);
        }
        if (typeof parsed.isDesktopSidebarCollapsed === 'boolean') {
          this.isDesktopSidebarCollapsed.set(parsed.isDesktopSidebarCollapsed);
        }
        return;
      } catch {
        // Fallback si el JSON está corrupto
      }
    }

    const prefersDark = window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
    const initialDark = savedTheme !== null ? savedTheme === 'dark' : prefersDark;
    this.activeThemeId.set(initialDark ? 'tecton-dark' : 'tecton-light');
  }

  private applyDomAttributes(theme = this.activeTheme()): void {
    if (!this.isBrowser()) return;
    const root = document.documentElement;
    root.setAttribute('data-theme', theme.id);
    if (theme.mode === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    root.removeAttribute('data-surface');
    root.removeAttribute('data-brand');
  }

  private persistPreferences(prefs?: UiThemePreferences): void {
    if (!this.isBrowser()) return;
    const current: UiThemePreferences = prefs ?? {
      activeThemeId: this.activeThemeId(),
      themeMode: this.themeMode(),
      sidebarCollapseMode: this.sidebarCollapseMode(),
      isDesktopSidebarCollapsed: this.isDesktopSidebarCollapsed(),
    };
    localStorage.setItem(THEME_STORAGE_KEY, current.themeMode);
    localStorage.setItem(UI_PREFERENCES_STORAGE_KEY, JSON.stringify(current));
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId) && typeof document !== 'undefined';
  }
}

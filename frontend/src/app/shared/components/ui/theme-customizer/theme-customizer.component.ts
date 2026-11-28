import { Component, HostListener, inject, signal } from '@angular/core';
import {
  SidebarCollapseMode,
  THEME_FAMILY_LABELS,
  ThemeService,
} from '../../../../core/services/theme.service';
import { IconComponent } from '../icon/icon.component';

/**
 * Selector de Temas Curados 60-30-10 en Caliente (Design System v3.1 / ADR-0037).
 * Permite alternar entre Tecton (Claro/Oscuro) y Forest (Claro/Oscuro) y
 * configurar el modo de colapso del sidebar en escritorio.
 */
@Component({
  selector: 'app-theme-customizer',
  standalone: true,
  imports: [IconComponent],
  template: `
    <div class="relative">
      <button
        type="button"
        data-testid="theme-customizer-btn"
        (click)="toggleOpen()"
        class="w-9 h-9 rounded-full bg-surface border border-border shadow-sm text-bodytext hover:text-primary hover:border-primary transition-colors cursor-pointer flex items-center justify-center"
        title="Personalizar tema 60-30-10 y navegación"
        aria-label="Personalizar tema 60-30-10 y navegación"
        [attr.aria-expanded]="isOpen()"
      >
        <app-icon name="palette" size="md"></app-icon>
      </button>

      @if (isOpen()) {
        <div
          class="fixed inset-0 z-40"
          (click)="close()"
          aria-hidden="true"
        ></div>

        <div
          data-testid="theme-customizer-panel"
          class="absolute right-0 mt-2 w-80 rounded-lg shadow-xl bg-surface border border-border p-4 z-50 text-xs space-y-4 animate-modal-in"
        >
          <div class="flex items-center justify-between border-b border-border pb-2.5">
            <div>
              <h3 class="text-sm font-bold text-link">Apariencia y Tema</h3>
              <p class="text-[12px] text-bodytext">Paletas curadas 60-30-10 en caliente</p>
            </div>
            <button
              type="button"
              data-testid="theme-reset-btn"
              (click)="themeService.resetToDefaults()"
              class="text-[12px] text-primary hover:underline font-semibold cursor-pointer"
            >
              Restaurar
            </button>
          </div>

          <!-- 1. Brillo dentro de la familia activa -->
          <div class="space-y-1.5">
            <span class="font-semibold uppercase tracking-wider text-bodytext text-[11px]">
              1. Modo de Brillo ({{ familyLabels[themeService.activeFamily()] }})
            </span>
            <div class="grid grid-cols-2 gap-2">
              <button
                type="button"
                data-testid="theme-mode-light"
                (click)="themeService.setTheme(false)"
                [class.border-primary]="!themeService.isDarkMode()"
                [class.bg-lightprimary]="!themeService.isDarkMode()"
                [class.text-primary-soft-text]="!themeService.isDarkMode()"
                class="flex items-center justify-center gap-2 py-2 px-3 rounded border border-border hover:border-primary transition-all font-semibold cursor-pointer text-[13px]"
              >
                <app-icon name="sun" size="sm"></app-icon>
                <span>Claro</span>
              </button>
              <button
                type="button"
                data-testid="theme-mode-dark"
                (click)="themeService.setTheme(true)"
                [class.border-primary]="themeService.isDarkMode()"
                [class.bg-lightprimary]="themeService.isDarkMode()"
                [class.text-primary-soft-text]="themeService.isDarkMode()"
                class="flex items-center justify-center gap-2 py-2 px-3 rounded border border-border hover:border-primary transition-all font-semibold cursor-pointer text-[13px]"
              >
                <app-icon name="moon" size="sm"></app-icon>
                <span>Oscuro</span>
              </button>
            </div>
          </div>

          <!-- 2. Catálogo Extensible de Temas Curados (60-30-10) -->
          <div class="space-y-1.5">
            <span class="font-semibold uppercase tracking-wider text-bodytext text-[11px]">
              2. Paleta 60-30-10
            </span>
            <div class="space-y-1.5 max-h-64 overflow-y-auto pr-0.5">
              @for (theme of themeService.themes; track theme.id) {
                <button
                  type="button"
                  [attr.data-testid]="'theme-option-' + theme.id"
                  (click)="themeService.setThemeById(theme.id)"
                  [class.border-primary]="themeService.activeThemeId() === theme.id"
                  [class.bg-lightprimary]="themeService.activeThemeId() === theme.id"
                  class="w-full text-left p-2.5 rounded border border-border hover:border-primary transition-all flex items-center justify-between gap-2.5 cursor-pointer"
                >
                  <div class="min-w-0">
                    <p class="font-semibold text-[13px] text-link truncate">{{ theme.label }}</p>
                    <p class="text-[12px] text-bodytext truncate">{{ theme.description }}</p>
                  </div>
                  <div class="flex items-center gap-1 shrink-0" aria-hidden="true">
                    <span class="w-3.5 h-3.5 rounded-sm border border-border" [style.background-color]="theme.swatches.canvas"></span>
                    <span class="w-3.5 h-3.5 rounded-sm border border-border" [style.background-color]="theme.swatches.surface"></span>
                    <span class="w-3.5 h-3.5 rounded-sm border border-border" [style.background-color]="theme.swatches.primary"></span>
                    <span class="w-3.5 h-3.5 rounded-sm border border-border" [style.background-color]="theme.swatches.accent"></span>
                  </div>
                </button>
              }
            </div>
          </div>

          <!-- 3. Modo de Colapso del Menú en Desktop -->
          <div class="space-y-1.5 pt-2 border-t border-border">
            <span class="font-semibold uppercase tracking-wider text-bodytext text-[11px]">
              3. Menú Lateral en Escritorio
            </span>
            <div class="grid grid-cols-2 gap-2">
              <button
                type="button"
                data-testid="sidebar-mode-mini-rail"
                (click)="setCollapseMode('mini-rail')"
                [class.border-primary]="themeService.sidebarCollapseMode() === 'mini-rail'"
                [class.bg-lightprimary]="themeService.sidebarCollapseMode() === 'mini-rail'"
                [class.text-primary-soft-text]="themeService.sidebarCollapseMode() === 'mini-rail'"
                class="py-2 px-2.5 rounded border border-border hover:border-primary transition-all font-medium text-center cursor-pointer text-[12px]"
              >
                Mini-Rail (76px)
              </button>
              <button
                type="button"
                data-testid="sidebar-mode-full-hide"
                (click)="setCollapseMode('full-hide')"
                [class.border-primary]="themeService.sidebarCollapseMode() === 'full-hide'"
                [class.bg-lightprimary]="themeService.sidebarCollapseMode() === 'full-hide'"
                [class.text-primary-soft-text]="themeService.sidebarCollapseMode() === 'full-hide'"
                class="py-2 px-2.5 rounded border border-border hover:border-primary transition-all font-medium text-center cursor-pointer text-[12px]"
              >
                Ocultar (0px)
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
})
export class ThemeCustomizerComponent {
  readonly themeService = inject(ThemeService);
  readonly familyLabels = THEME_FAMILY_LABELS;
  readonly isOpen = signal<boolean>(false);

  toggleOpen(): void {
    this.isOpen.update((v) => !v);
  }

  close(): void {
    this.isOpen.set(false);
  }

  setCollapseMode(mode: SidebarCollapseMode): void {
    this.themeService.setSidebarCollapseMode(mode);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.isOpen()) {
      this.close();
    }
  }
}

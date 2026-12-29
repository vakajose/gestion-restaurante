import { CommonModule } from '@angular/common';
import { Component, input, output } from '@angular/core';
import { IconComponent, SolarIconName } from '../icon/icon.component';

export interface ModuleContextTab {
  key: string;
  label: string;
  badge?: number | string | null;
  icon?: SolarIconName;
  testId?: string;
}

export interface ModuleContextExtension {
  label: string;
  backLabel: string;
  badge?: string | null;
  testId?: string;
}

/**
 * Floating Context Chips (Design System v3.1 / PB-100).
 * Muestra las pestañas hermanas de un módulo como píldoras flotantes sobre el canvas,
 * y cuando se abre una extensión/sub-vista enfocada (ej. Importador .xlsx, Historial,
 * Editor de Combos), repliega suavemente las pestañas hermanas y despliega la navegación
 * de contexto hijo ("← Volver a ..."). Respeta prefers-reduced-motion.
 */
@Component({
  selector: 'app-module-context-chips',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <nav
      role="tablist"
      [attr.aria-label]="ariaLabel()"
      class="flex flex-wrap items-center gap-2"
      data-testid="module-context-chips"
    >
      @if (activeExtension(); as ext) {
        <div
          data-testid="module-context-extension-bar"
          class="inline-flex flex-wrap items-center gap-2 transition-all duration-200 motion-reduce:transition-none animate-fade-in"
        >
          <button
            type="button"
            data-testid="module-context-back-btn"
            (click)="exitExtension.emit()"
            class="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full border border-border bg-surface shadow-sm hover:border-primary text-link hover:text-primary text-xs font-semibold transition-colors cursor-pointer"
          >
            <app-icon name="arrow-left" size="xs"></app-icon>
            <span>{{ ext.backLabel }}</span>
          </button>

          <div
            [attr.data-testid]="ext.testId || 'module-context-extension-chip'"
            class="inline-flex items-center gap-2 px-4 py-2 rounded-full bg-lightprimary border border-primary/30 text-primary text-xs font-bold shadow-xs"
          >
            <span>{{ ext.label }}</span>
            @if (ext.badge) {
              <span class="px-2 py-0.5 rounded-full bg-surface text-primary text-[11px] font-semibold border border-primary/20">
                {{ ext.badge }}
              </span>
            }
          </div>
        </div>
      } @else {
        <div
          class="inline-flex flex-wrap items-center gap-1 p-1 rounded-full bg-surface border border-border shadow-sm transition-all duration-200 motion-reduce:transition-none"
        >
          @for (tab of items(); track tab.key) {
            <button
              type="button"
              role="tab"
              [attr.aria-selected]="activeKey() === tab.key"
              [attr.data-testid]="tab.testId || ('tab-' + tab.key)"
              (click)="tabChange.emit(tab.key)"
              class="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-xs font-semibold transition-all duration-150 motion-reduce:transition-none cursor-pointer whitespace-nowrap"
              [ngClass]="
                activeKey() === tab.key
                  ? 'bg-lightprimary text-primary shadow-xs font-bold'
                  : 'text-bodytext hover:text-link hover:bg-surface-muted'
              "
            >
              @if (tab.icon) {
                <app-icon [name]="tab.icon" size="xs"></app-icon>
              }
              <span>{{ tab.label }}</span>
              @if (tab.badge !== undefined && tab.badge !== null && tab.badge !== 0 && tab.badge !== '') {
                <span
                  class="rounded-full px-1.5 py-0.5 text-[10px] font-bold leading-none"
                  [ngClass]="
                    activeKey() === tab.key
                      ? 'bg-primary text-white'
                      : 'bg-surface-muted text-bodytext'
                  "
                >
                  {{ tab.badge }}
                </span>
              }
            </button>
          }
        </div>
      }
    </nav>
  `,
})
export class ModuleContextChipsComponent {
  readonly items = input.required<ModuleContextTab[]>();
  readonly activeKey = input.required<string>();
  readonly ariaLabel = input<string>('Navegación del módulo');
  readonly activeExtension = input<ModuleContextExtension | null>(null);

  readonly tabChange = output<string>();
  readonly exitExtension = output<void>();
}

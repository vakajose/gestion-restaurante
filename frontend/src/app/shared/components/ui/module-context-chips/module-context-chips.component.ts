import { CommonModule } from '@angular/common';
import {
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  output,
} from '@angular/core';
import { TopbarContextService } from '../../../../core/services/topbar-context.service';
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
 * Floating Context Chips (Design System v3.2 / Stitch Toolbar Standard).
 *
 * Proyecta las pestañas hermanas de un módulo al centro del Topbar global cuando
 * AppComponent está montado (`hasHostOutlet() === true`), y cae automáticamente
 * a render inline en tests aislados sin AppComponent.
 *
 * Todos los chips (nivel 1, botón "← Volver a ..." y subnivel activo) comparten
 * altura exacta `h-8` (32px) y animan la transición con `@starting-style`
 * respetando `prefers-reduced-motion`.
 */
@Component({
  selector: 'app-module-context-chips',
  standalone: true,
  // Permite encoger en el Topbar: si no, el menú ensancha la pantalla en móvil en vez de desplazarse.
  host: { class: 'min-w-0 max-w-full' },
  imports: [CommonModule, IconComponent],
  template: `
    @if (!shouldPortal()) {
      <nav
        role="tablist"
        [attr.aria-label]="ariaLabel()"
        class="max-w-full overflow-x-auto no-scrollbar py-0.5"
        data-testid="module-context-chips"
      >
        @if (activeExtension(); as ext) {
          <div
            data-testid="module-context-extension-bar"
            class="ctx-chips-ext-shell inline-flex items-center gap-1.5 p-1 rounded-full bg-surface border border-border shadow-sm whitespace-nowrap"
          >
            <button
              type="button"
              data-testid="module-context-back-btn"
              (click)="exitExtension.emit()"
              class="ctx-chips-ext-back inline-flex items-center gap-1.5 h-8 px-3.5 rounded-full border border-border bg-surface-muted/70 hover:border-primary hover:bg-surface text-link hover:text-primary text-xs font-semibold transition-colors cursor-pointer whitespace-nowrap"
            >
              <app-icon name="arrow-left" size="xs"></app-icon>
              <span>{{ ext.backLabel }}</span>
            </button>

            <span
              class="h-4 w-px bg-border/80 shrink-0"
              aria-hidden="true"
            ></span>

            <div
              [attr.data-testid]="ext.testId || 'module-context-extension-chip'"
              class="ctx-chips-ext-pill inline-flex items-center gap-2 h-8 px-3.5 rounded-full bg-lightprimary border border-primary/30 text-primary text-xs font-bold whitespace-nowrap"
            >
              <span>{{ ext.label }}</span>
              @if (ext.badge) {
                <span class="inline-flex items-center h-5 px-2 rounded-full bg-surface text-primary text-[10px] font-bold leading-none border border-primary/20">
                  {{ ext.badge }}
                </span>
              }
            </div>
          </div>
        } @else {
          <div
            class="ctx-chips-tabs inline-flex items-center gap-1 p-1 rounded-full bg-surface border border-border shadow-sm whitespace-nowrap"
          >
            @for (tab of items(); track tab.key) {
              <button
                type="button"
                role="tab"
                [attr.aria-selected]="activeKey() === tab.key"
                [attr.data-testid]="tab.testId || ('tab-' + tab.key)"
                (click)="tabChange.emit(tab.key)"
                class="inline-flex items-center gap-1.5 h-8 px-3.5 rounded-full text-xs font-semibold transition-colors duration-150 cursor-pointer whitespace-nowrap"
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
                    class="inline-flex items-center justify-center h-5 min-w-5 px-1.5 rounded-full text-[10px] font-bold leading-none"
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
    }
  `,
})
export class ModuleContextChipsComponent {
  private readonly topbarContext = inject(TopbarContextService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly ownerToken = Symbol('module-context-chips');

  readonly items = input.required<ModuleContextTab[]>();
  readonly activeKey = input.required<string>();
  readonly ariaLabel = input<string>('Navegación del módulo');
  readonly activeExtension = input<ModuleContextExtension | null>(null);
  readonly portalToTopbar = input<boolean>(true);
  readonly isHostInstance = input<boolean>(false);

  readonly tabChange = output<string>();
  readonly exitExtension = output<void>();

  readonly shouldPortal = computed<boolean>(
    () => this.portalToTopbar() && !this.isHostInstance() && this.topbarContext.hasHostOutlet()
  );

  constructor() {
    effect(() => {
      if (this.shouldPortal()) {
        this.topbarContext.register(this.ownerToken, {
          items: this.items(),
          activeKey: this.activeKey(),
          ariaLabel: this.ariaLabel(),
          activeExtension: this.activeExtension(),
          onTabChange: (key) => this.tabChange.emit(key),
          onExitExtension: () => this.exitExtension.emit(),
        });
      } else if (!this.isHostInstance()) {
        this.topbarContext.unregister(this.ownerToken);
      }
    });

    this.destroyRef.onDestroy(() => {
      if (!this.isHostInstance()) {
        this.topbarContext.unregister(this.ownerToken);
      }
    });
  }
}

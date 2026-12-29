import { Component, HostListener, computed, effect, input, output, signal } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

export type UiDrawerWidth = 'md' | 'lg';

/**
 * Slide-Over Drawer Push-Container Relativo (Design System v3.1 / ADR-0037).
 * En escritorio (lg+) se renderiza dentro del flujo flex del módulo padre
 * (empujando hacia la izquierda los elementos del contenedor, sin tapar la pantalla, Topbar ni Footer).
 * En pantallas móviles (< lg) cae limpiamente a slide-over superpuesto.
 */
@Component({
  selector: 'app-drawer',
  standalone: true,
  imports: [IconComponent],
  host: {
    class: 'contents',
  },
  template: `
    @if (isOpen()) {
      <!-- Backdrop solo en móvil/tablet (< lg) cuando el drawer se superpone -->
      <div
        data-testid="ui-drawer-backdrop"
        class="fixed inset-0 bg-slate-900/20 backdrop-blur-[1px] z-30 lg:hidden transition-opacity"
        [class.pointer-events-none]="!closeOnBackdrop() && !isDirty()"
        (click)="onBackdropClick()"
        aria-hidden="true"
      ></div>

      <aside
        role="dialog"
        aria-modal="false"
        [attr.aria-label]="title()"
        data-testid="ui-drawer-panel"
        [class]="panelClasses()"
      >
        <!-- Sticky Drawer Header -->
        <header class="sticky top-0 z-10 bg-surface border-b border-border px-6 py-4 flex items-start justify-between gap-3 shrink-0">
          <div class="min-w-0 flex-1">
            @if (title()) {
              <h2 class="text-[18px] leading-6 font-bold text-link truncate">{{ title() }}</h2>
            }
            @if (subtitle()) {
              <p class="text-[13px] text-bodytext truncate mt-0.5">{{ subtitle() }}</p>
            }
            <ng-content select="[drawerHeaderExtra]"></ng-content>
          </div>

          <div class="flex items-center gap-2 shrink-0">
            <ng-content select="[drawerHeaderActions]"></ng-content>
            <button
              type="button"
              data-testid="ui-drawer-close-btn"
              (click)="requestClose()"
              aria-label="Cerrar panel lateral"
              class="w-8 h-8 rounded hover:bg-surface-muted text-bodytext hover:text-link flex items-center justify-center transition-colors cursor-pointer"
            >
              <app-icon name="close" size="md"></app-icon>
            </button>
          </div>
        </header>

        <!-- Alerta de Confirmación si hay cambios sin guardar (isDirty) -->
        @if (confirmDiscardOpen()) {
          <div
            data-testid="ui-drawer-discard-guard"
            role="alert"
            class="mx-6 mt-4 p-3.5 rounded-md bg-lightwarning border border-warning/40 flex flex-col gap-2.5 shrink-0 animate-step-enter"
          >
            <p class="text-[13px] font-semibold text-link">
              Tienes cambios sin guardar. ¿Estás seguro de salir y perder la edición?
            </p>
            <div class="flex items-center justify-end gap-2">
              <button
                type="button"
                data-testid="ui-drawer-keep-editing-btn"
                (click)="cancelDiscard()"
                class="px-3 py-1.5 rounded text-[12px] font-semibold bg-surface border border-border text-link hover:border-primary cursor-pointer"
              >
                Seguir editando
              </button>
              <button
                type="button"
                data-testid="ui-drawer-confirm-discard-btn"
                (click)="confirmDiscard()"
                class="px-3 py-1.5 rounded text-[12px] font-semibold bg-error text-white hover:bg-error-emphasis cursor-pointer"
              >
                Descartar cambios
              </button>
            </div>
          </div>
        }

        <!-- Scrollable Body -->
        <div class="flex-1 overflow-y-auto p-6">
          <ng-content></ng-content>
        </div>

        <!-- Sticky Footer opcional -->
        @if (hasFooter()) {
          <footer class="sticky bottom-0 z-10 bg-surface border-t border-border px-6 py-4 shrink-0">
            <ng-content select="[drawerFooter]"></ng-content>
          </footer>
        }
      </aside>
    }
  `,
})
export class DrawerComponent {
  readonly isOpen = input<boolean>(false);
  readonly title = input<string>('');
  readonly subtitle = input<string>('');
  readonly width = input<UiDrawerWidth>('md');
  readonly isDirty = input<boolean>(false);
  readonly closeOnBackdrop = input<boolean>(false);
  readonly hasFooter = input<boolean>(false);

  readonly closed = output<void>();
  readonly discardConfirmed = output<void>();

  readonly confirmDiscardOpen = signal<boolean>(false);

  readonly panelClasses = computed<string>(() => {
    const widthClass =
      this.width() === 'lg'
        ? 'w-full sm:w-[480px] lg:w-[440px] xl:w-[500px]'
        : 'w-full sm:w-[440px] lg:w-[400px] xl:w-[460px]';
    return `fixed inset-y-0 right-0 z-40 lg:static lg:z-10 lg:shrink-0 lg:self-start lg:sticky lg:top-2 lg:max-h-[calc(100vh-10rem)] ${widthClass} bg-surface border-l lg:border border-border lg:rounded-lg shadow-xl lg:shadow-sm flex flex-col overflow-hidden animate-drawer-in`;
  });

  constructor() {
    effect(() => {
      if (!this.isOpen()) {
        this.confirmDiscardOpen.set(false);
      }
    });
  }

  requestClose(): void {
    if (this.isDirty()) {
      this.confirmDiscardOpen.set(true);
      return;
    }
    this.closed.emit();
  }

  onBackdropClick(): void {
    if (this.isDirty()) {
      this.confirmDiscardOpen.set(true);
      return;
    }
    if (this.closeOnBackdrop()) {
      this.closed.emit();
    }
  }

  cancelDiscard(): void {
    this.confirmDiscardOpen.set(false);
  }

  confirmDiscard(): void {
    this.confirmDiscardOpen.set(false);
    this.discardConfirmed.emit();
    this.closed.emit();
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.isOpen()) {
      this.requestClose();
    }
  }
}

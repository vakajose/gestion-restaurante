import { CommonModule } from '@angular/common';
import {
  Component,
  ElementRef,
  HostListener,
  computed,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { IconComponent } from '../icon/icon.component';

export interface TableColumnDef {
  key: string;
  label: string;
  defaultVisible?: boolean;
  locked?: boolean;
}

/**
 * Selector dinámico de columnas visibles para tablas ERP (Design System v3.2).
 * Renderiza el popover con `position: fixed` calculado desde el botón disparador
 * para evitar recortes dentro de `<app-card>` (`overflow-hidden`) o tablas apiladas (BUG-1103).
 */
@Component({
  selector: 'app-column-picker',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <div class="relative inline-block">
      <button
        #triggerBtn
        type="button"
        [attr.data-testid]="testId()"
        (click)="toggleOpen()"
        class="inline-flex items-center gap-1.5 h-8 px-3 rounded-md border border-border bg-surface text-xs font-semibold text-bodytext hover:text-link hover:border-primary transition-colors cursor-pointer whitespace-nowrap"
        [attr.aria-expanded]="isOpen()"
        aria-haspopup="menu"
        title="Mostrar u ocultar columnas"
      >
        <app-icon name="tune" size="xs"></app-icon>
        <span>Columnas</span>
        <span class="px-1.5 py-0.5 rounded-full bg-surface-muted text-[10px] font-bold leading-none text-link">
          {{ visibleCount() }}/{{ columns().length }}
        </span>
      </button>

      @if (isOpen()) {
        <div
          class="fixed inset-0 z-[9998]"
          (click)="close()"
          aria-hidden="true"
        ></div>

        <div
          role="menu"
          data-testid="column-picker-popover"
          [style.top.px]="popoverTop()"
          [style.left.px]="popoverLeft()"
          [style.maxHeight.px]="popoverMaxHeight()"
          class="fixed z-[9999] w-56 overflow-y-auto rounded-lg bg-surface border border-border shadow-xl p-2 space-y-1"
        >
          <div class="flex items-center justify-between px-2 py-1 border-b border-border mb-1">
            <span class="text-[11px] font-bold uppercase tracking-wider text-bodytext">Columnas visibles</span>
            <button
              type="button"
              data-testid="column-picker-reset-btn"
              (click)="resetDefaults()"
              class="text-[11px] font-semibold text-primary hover:underline cursor-pointer"
            >
              Restaurar
            </button>
          </div>

          @for (col of columns(); track col.key) {
            <label
              class="flex items-center gap-2 px-2 py-1.5 rounded-md text-xs transition-colors"
              [ngClass]="
                col.locked
                  ? 'opacity-60 cursor-not-allowed text-bodytext'
                  : 'hover:bg-surface-muted cursor-pointer text-link'
              "
            >
              <input
                type="checkbox"
                class="rounded border-border text-primary focus:ring-primary/30"
                [checked]="isVisible(col.key)"
                [disabled]="!!col.locked"
                [attr.data-testid]="'col-toggle-' + col.key"
                (change)="toggleColumn(col)"
              />
              <span class="flex-1 truncate">{{ col.label }}</span>
              @if (col.locked) {
                <span class="text-[10px] text-bodytext">Fija</span>
              }
            </label>
          }
        </div>
      }
    </div>
  `,
})
export class ColumnPickerComponent {
  readonly columns = input.required<TableColumnDef[]>();
  readonly visibleKeys = input.required<Set<string>>();
  readonly testId = input<string>('column-picker-btn');

  readonly visibleKeysChange = output<Set<string>>();

  private readonly triggerBtn = viewChild<ElementRef<HTMLButtonElement>>('triggerBtn');

  readonly isOpen = signal(false);
  readonly popoverTop = signal(0);
  readonly popoverLeft = signal(0);
  readonly popoverMaxHeight = signal(320);

  readonly visibleCount = computed<number>(() => {
    const visible = this.visibleKeys();
    return this.columns().filter((c) => c.locked || visible.has(c.key)).length;
  });

  toggleOpen(): void {
    if (this.isOpen()) {
      this.close();
      return;
    }
    this.updatePopoverPosition();
    this.isOpen.set(true);
  }

  close(): void {
    this.isOpen.set(false);
  }

  @HostListener('window:keydown.escape')
  onEscapeKey(): void {
    if (this.isOpen()) {
      this.close();
    }
  }

  @HostListener('window:resize')
  onWindowResize(): void {
    if (this.isOpen()) {
      this.updatePopoverPosition();
    }
  }

  @HostListener('window:scroll')
  onWindowScroll(): void {
    if (this.isOpen()) {
      this.updatePopoverPosition();
    }
  }

  private updatePopoverPosition(): void {
    const btn = this.triggerBtn()?.nativeElement;
    if (!btn || typeof window === 'undefined') {
      return;
    }
    const rect = btn.getBoundingClientRect();
    const popoverWidth = 224; // w-56
    const gap = 6;
    const viewportPadding = 8;
    const estimatedHeight = Math.min(40 + this.columns().length * 32, 320);

    const spaceBelow = window.innerHeight - rect.bottom - viewportPadding;
    const spaceAbove = rect.top - viewportPadding;
    const openUpward = spaceBelow < estimatedHeight && spaceAbove > spaceBelow;

    if (openUpward) {
      const maxH = Math.max(140, Math.min(320, spaceAbove - gap));
      this.popoverMaxHeight.set(maxH);
      this.popoverTop.set(Math.max(viewportPadding, rect.top - Math.min(estimatedHeight, maxH) - gap));
    } else {
      const maxH = Math.max(140, Math.min(320, spaceBelow - gap));
      this.popoverMaxHeight.set(maxH);
      this.popoverTop.set(rect.bottom + gap);
    }

    const desiredLeft = rect.right - popoverWidth;
    const maxLeft = Math.max(viewportPadding, window.innerWidth - popoverWidth - viewportPadding);
    this.popoverLeft.set(Math.min(maxLeft, Math.max(viewportPadding, desiredLeft)));
  }

  isVisible(key: string): boolean {
    const col = this.columns().find((c) => c.key === key);
    if (col?.locked) return true;
    return this.visibleKeys().has(key);
  }

  toggleColumn(col: TableColumnDef): void {
    if (col.locked) return;
    const next = new Set(this.visibleKeys());
    if (next.has(col.key)) {
      next.delete(col.key);
    } else {
      next.add(col.key);
    }
    this.visibleKeysChange.emit(next);
  }

  resetDefaults(): void {
    const next = new Set<string>();
    for (const col of this.columns()) {
      if (col.locked || col.defaultVisible !== false) {
        next.add(col.key);
      }
    }
    this.visibleKeysChange.emit(next);
  }
}

export function loadPersistedColumns(storageKey: string, columns: TableColumnDef[]): Set<string> {
  const defaults = new Set<string>();
  for (const col of columns) {
    if (col.locked || col.defaultVisible !== false) {
      defaults.add(col.key);
    }
  }
  try {
    const raw = localStorage.getItem(storageKey);
    if (!raw) return defaults;
    const parsed = JSON.parse(raw) as unknown;
    if (!Array.isArray(parsed)) return defaults;
    const valid = new Set(columns.map((c) => c.key));
    const restored = new Set<string>();
    for (const key of parsed) {
      if (typeof key === 'string' && valid.has(key)) {
        restored.add(key);
      }
    }
    for (const col of columns) {
      if (col.locked) restored.add(col.key);
    }
    return restored.size > 0 ? restored : defaults;
  } catch {
    return defaults;
  }
}

export function savePersistedColumns(storageKey: string, visibleKeys: Set<string>): void {
  try {
    localStorage.setItem(storageKey, JSON.stringify(Array.from(visibleKeys)));
  } catch {
    // Ignore storage quota errors
  }
}

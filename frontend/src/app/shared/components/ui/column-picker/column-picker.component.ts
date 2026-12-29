import { CommonModule } from '@angular/common';
import { Component, computed, input, output, signal } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

export interface TableColumnDef {
  key: string;
  label: string;
  defaultVisible?: boolean;
  locked?: boolean;
}

/**
 * Selector dinámico de columnas visibles para tablas ERP (Design System v3.2).
 * Muestra un botón compacto "Columnas" con un popover de checkboxes y acción
 * "Restaurar". La persistencia por tabla/usuario se gestiona en la vista host
 * usando `loadVisibleColumns()` / `saveVisibleColumns()`.
 */
@Component({
  selector: 'app-column-picker',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <div class="relative inline-block">
      <button
        type="button"
        [attr.data-testid]="testId()"
        (click)="isOpen.set(!isOpen())"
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
          class="fixed inset-0 z-40"
          (click)="isOpen.set(false)"
          aria-hidden="true"
        ></div>

        <div
          role="menu"
          data-testid="column-picker-popover"
          class="absolute right-0 mt-1.5 w-56 rounded-lg bg-surface border border-border shadow-xl z-50 p-2 space-y-1"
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

  readonly isOpen = signal(false);

  readonly visibleCount = computed<number>(() => {
    const visible = this.visibleKeys();
    return this.columns().filter((c) => c.locked || visible.has(c.key)).length;
  });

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

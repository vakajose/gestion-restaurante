import { CommonModule } from '@angular/common';
import {
  Component,
  ElementRef,
  HostListener,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { IconComponent } from '../icon/icon.component';

export interface MultiSelectChipOption {
  value: string;
  label: string;
  description?: string | null;
}

/**
 * Selector múltiple con chips legibles y desplegable de sugerencias (TASK-1001).
 * Mantiene siempre al menos `minSelections` elementos cuando se configura así.
 */
@Component({
  selector: 'app-multi-select-chips',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <div class="relative w-full space-y-2" [attr.data-testid]="testIdPrefix()">
      <div class="flex flex-wrap items-center gap-1.5 min-h-[36px] p-2 rounded-lg border border-border dark:border-darkborder bg-canvas/50 dark:bg-dark/40">
        @for (item of selectedOptions(); track item.value) {
          <span
            class="inline-flex items-center gap-1.5 pl-2.5 pr-1.5 py-1 rounded-md text-xs font-medium bg-lightprimary/80 text-primary dark:bg-primary/20 dark:text-white border border-primary/20"
            [attr.data-testid]="testIdPrefix() + '-chip-' + item.value"
            [title]="item.description || item.label"
          >
            <span>{{ item.label }}</span>
            <button
              type="button"
              (click)="removeValue(item.value)"
              [disabled]="disabled() || !canRemove()"
              [attr.aria-label]="'Quitar ' + item.label"
              [title]="canRemove() ? 'Quitar ' + item.label : 'Debe mantener al menos ' + minSelections() + ' opción'"
              class="inline-flex items-center justify-center w-4 h-4 rounded hover:bg-primary/20 dark:hover:bg-white/15 transition-colors cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed text-[11px] leading-none"
              [attr.data-testid]="testIdPrefix() + '-remove-' + item.value"
            >
              ×
            </button>
          </span>
        }

        @if (availableOptions().length > 0) {
          <button
            type="button"
            (click)="toggleOpen()"
            [disabled]="disabled()"
            [attr.aria-expanded]="isOpen()"
            class="inline-flex items-center gap-1 px-2.5 py-1 rounded-md text-xs font-medium border border-dashed border-primary/50 text-primary hover:bg-lightprimary/40 dark:hover:bg-primary/15 transition-colors cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
            [attr.data-testid]="testIdPrefix() + '-add-btn'"
          >
            <span>+ {{ placeholder() }}</span>
            <app-icon
              name="alt-arrow-down"
              size="xs"
              class="transition-transform duration-150"
              [class.rotate-180]="isOpen()"
            ></app-icon>
          </button>
        }
      </div>

      @if (isOpen() && availableOptions().length > 0) {
        <div
          class="absolute left-0 right-0 mt-1 rounded-lg border border-border dark:border-darkborder bg-surface dark:bg-darksurface shadow-xl z-50 overflow-hidden"
          [attr.data-testid]="testIdPrefix() + '-dropdown'"
        >
          <ul role="listbox" class="max-h-56 overflow-y-auto py-1 divide-y divide-border/40 dark:divide-darkborder/40">
            @for (opt of availableOptions(); track opt.value) {
              <li>
                <button
                  type="button"
                  role="option"
                  aria-selected="false"
                  (click)="addValue(opt.value)"
                  class="w-full text-left px-3 py-2 text-xs text-link dark:text-white hover:bg-canvas dark:hover:bg-dark transition-colors cursor-pointer flex flex-col gap-0.5"
                  [attr.data-testid]="testIdPrefix() + '-option-' + opt.value"
                >
                  <span class="font-medium">{{ opt.label }}</span>
                  @if (opt.description) {
                    <span class="text-[11px] text-bodytext/75 dark:text-darklink/75">{{ opt.description }}</span>
                  }
                </button>
              </li>
            }
          </ul>
        </div>
      }
    </div>
  `,
})
export class MultiSelectChipsComponent {
  private readonly hostRef = inject(ElementRef<HTMLElement>);

  readonly options = input<MultiSelectChipOption[]>([]);
  readonly selectedValues = input<string[]>([]);
  readonly minSelections = input<number>(1);
  readonly disabled = input<boolean>(false);
  readonly placeholder = input<string>('Agregar opción');
  readonly testIdPrefix = input<string>('multi-select');

  readonly selectionChange = output<string[]>();

  readonly isOpen = signal<boolean>(false);

  readonly selectedOptions = computed<MultiSelectChipOption[]>(() => {
    const optsMap = new Map(this.options().map((o) => [o.value, o]));
    return this.selectedValues().map((val) => optsMap.get(val) ?? { value: val, label: val });
  });

  readonly availableOptions = computed<MultiSelectChipOption[]>(() => {
    const selectedSet = new Set(this.selectedValues());
    return this.options().filter((opt) => !selectedSet.has(opt.value));
  });

  readonly canRemove = computed<boolean>(() => this.selectedValues().length > this.minSelections());

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: Event): void {
    if (!this.isOpen()) {
      return;
    }
    const target = event.target as Node | null;
    if (target && !this.hostRef.nativeElement.contains(target)) {
      this.isOpen.set(false);
    }
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.isOpen()) {
      this.isOpen.set(false);
    }
  }

  toggleOpen(): void {
    if (this.disabled()) {
      return;
    }
    this.isOpen.update((open) => !open);
  }

  addValue(value: string): void {
    if (this.disabled()) {
      return;
    }
    const current = this.selectedValues();
    if (!current.includes(value)) {
      this.selectionChange.emit([...current, value]);
    }
    if (this.availableOptions().length <= 1) {
      this.isOpen.set(false);
    }
  }

  removeValue(value: string): void {
    if (this.disabled() || !this.canRemove()) {
      return;
    }
    const next = this.selectedValues().filter((v) => v !== value);
    if (next.length >= this.minSelections()) {
      this.selectionChange.emit(next);
    }
  }
}

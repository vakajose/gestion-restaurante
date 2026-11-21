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
  viewChild,
} from '@angular/core';
import { IconComponent } from '../icon/icon.component';

export interface SearchableSelectOption {
  value: string;
  label: string;
  code?: string | null;
  sublabel?: string | null;
}

let nextListboxUid = 0;

/**
 * Selector desplegable reutilizable con buscador instantáneo por código/SKU o nombre (TASK-809).
 */
@Component({
  selector: 'app-searchable-select',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <div class="relative w-full" [attr.data-testid]="testId() || null">
      <button
        type="button"
        role="combobox"
        [attr.aria-expanded]="isOpen()"
        [attr.aria-controls]="listboxId"
        [attr.aria-label]="ariaLabel() || placeholder()"
        [disabled]="disabled()"
        (click)="toggleOpen()"
        [class]="triggerClass()"
        [attr.data-testid]="testId() ? testId() + '-trigger' : null"
      >
        <span class="truncate flex-1 text-left">
          @if (selectedOption(); as sel) {
            @if (sel.code) {
              <span class="font-mono text-primary font-semibold mr-1.5">{{ sel.code }}</span>
            }
            <span>{{ sel.label }}</span>
          } @else {
            <span class="text-bodytext/70 dark:text-darklink/70">{{ placeholder() }}</span>
          }
        </span>

        @if (allowClear() && value() && !disabled()) {
          <span
            role="button"
            tabindex="0"
            aria-label="Limpiar selección"
            (click)="clearSelection($event)"
            (keydown.enter)="clearSelection($event)"
            class="px-1 text-bodytext hover:text-error cursor-pointer text-xs leading-none"
          >
            ✕
          </span>
        }
        <app-icon
          name="alt-arrow-down"
          size="xs"
          class="shrink-0 text-bodytext transition-transform duration-150"
          [class.rotate-180]="isOpen()"
        ></app-icon>
      </button>

      @if (isOpen()) {
        <div
          class="absolute left-0 right-0 mt-1 rounded-lg border border-border dark:border-darkborder bg-surface dark:bg-darksurface shadow-xl z-50 overflow-hidden animate-step-enter"
          [attr.data-testid]="testId() ? testId() + '-panel' : null"
        >
          <div class="p-2 border-b border-border dark:border-darkborder bg-canvas/50 dark:bg-dark/40">
            <input
              #searchInput
              type="text"
              [value]="searchQuery()"
              (input)="onSearchInput($event)"
              (keydown)="onSearchKeydown($event)"
              [placeholder]="searchPlaceholder()"
              class="w-full px-2.5 py-1.5 text-xs rounded-md border border-border dark:border-darkborder bg-surface dark:bg-darksurface text-link dark:text-white focus:outline-none focus:border-primary"
              [attr.data-testid]="testId() ? testId() + '-search' : null"
            />
          </div>

          <ul
            role="listbox"
            [id]="listboxId"
            class="max-h-56 overflow-y-auto py-1 divide-y divide-border/40 dark:divide-darkborder/40"
          >
            @for (opt of filteredOptions(); track opt.value; let i = $index) {
              <li>
                <button
                  type="button"
                  role="option"
                  [attr.aria-selected]="opt.value === value()"
                  (click)="selectOption(opt)"
                  class="w-full text-left px-3 py-2 text-xs transition-colors flex items-center justify-between gap-2 cursor-pointer"
                  [ngClass]="{
                    'bg-lightprimary/70 text-primary dark:bg-primary/20 dark:text-white font-semibold':
                      opt.value === value() || i === highlightedIndex(),
                    'text-link dark:text-white hover:bg-canvas dark:hover:bg-dark':
                      opt.value !== value() && i !== highlightedIndex()
                  }"
                  [attr.data-testid]="testId() ? testId() + '-option-' + opt.value : null"
                >
                  <div class="min-w-0 flex-1">
                    <div class="truncate">
                      @if (opt.code) {
                        <span class="font-mono text-[11px] font-bold text-primary mr-1.5">{{ opt.code }}</span>
                      }
                      <span>{{ opt.label }}</span>
                    </div>
                    @if (opt.sublabel) {
                      <div class="text-[10px] text-bodytext dark:text-darklink truncate mt-0.5">
                        {{ opt.sublabel }}
                      </div>
                    }
                  </div>
                  @if (opt.value === value()) {
                    <span class="text-primary text-xs font-bold shrink-0">✓</span>
                  }
                </button>
              </li>
            } @empty {
              <li class="px-3 py-4 text-center text-xs text-bodytext dark:text-darklink italic">
                {{ emptyText() }}
              </li>
            }
          </ul>
        </div>
      }
    </div>
  `,
})
export class SearchableSelectComponent {
  private readonly hostRef = inject(ElementRef<HTMLElement>);
  private readonly searchInputRef = viewChild<ElementRef<HTMLInputElement>>('searchInput');
  readonly listboxId = `searchable-select-listbox-${++nextListboxUid}`;

  readonly options = input<SearchableSelectOption[]>([]);
  readonly value = input<string>('');
  readonly placeholder = input<string>('Seleccione una opción...');
  readonly searchPlaceholder = input<string>('Buscar por código o nombre...');
  readonly emptyText = input<string>('Sin coincidencias');
  readonly disabled = input<boolean>(false);
  readonly allowClear = input<boolean>(true);
  readonly ariaLabel = input<string>('');
  readonly testId = input<string>('');
  readonly compact = input<boolean>(false);

  readonly valueChange = output<string>();

  readonly isOpen = signal<boolean>(false);
  readonly searchQuery = signal<string>('');
  readonly highlightedIndex = signal<number>(0);

  readonly selectedOption = computed<SearchableSelectOption | null>(() => {
    const val = this.value();
    if (!val) return null;
    return this.options().find((o) => o.value === val) ?? null;
  });

  readonly filteredOptions = computed<SearchableSelectOption[]>(() => {
    const q = this.searchQuery().trim().toLowerCase();
    const list = this.options();
    if (!q) {
      return list;
    }
    return list.filter((opt) => {
      const haystack = `${opt.code ?? ''} ${opt.label} ${opt.sublabel ?? ''}`.toLowerCase();
      return haystack.includes(q);
    });
  });

  readonly triggerClass = computed<string>(() => {
    const pad = this.compact() ? 'py-1.5 px-2.5 text-xs' : 'py-2 px-3 text-sm';
    return `form-control ${pad} flex items-center justify-between gap-2 text-left cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed`;
  });

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.isOpen()) return;
    const target = event.target as Node | null;
    if (target && !this.hostRef.nativeElement.contains(target)) {
      this.close();
    }
  }

  toggleOpen(): void {
    if (this.disabled()) return;
    if (this.isOpen()) {
      this.close();
    } else {
      this.searchQuery.set('');
      this.highlightedIndex.set(0);
      this.isOpen.set(true);
      queueMicrotask(() => {
        this.searchInputRef()?.nativeElement?.focus();
      });
    }
  }

  close(): void {
    this.isOpen.set(false);
    this.searchQuery.set('');
  }

  onSearchInput(event: Event): void {
    const val = (event.target as HTMLInputElement).value ?? '';
    this.searchQuery.set(val);
    this.highlightedIndex.set(0);
  }

  onSearchKeydown(event: KeyboardEvent): void {
    const opts = this.filteredOptions();
    if (event.key === 'Escape') {
      event.preventDefault();
      this.close();
      return;
    }
    if (event.key === 'ArrowDown' && opts.length > 0) {
      event.preventDefault();
      this.highlightedIndex.update((i) => (i + 1) % opts.length);
      return;
    }
    if (event.key === 'ArrowUp' && opts.length > 0) {
      event.preventDefault();
      this.highlightedIndex.update((i) => (i - 1 + opts.length) % opts.length);
      return;
    }
    if (event.key === 'Enter' && opts.length > 0) {
      event.preventDefault();
      const target = opts[this.highlightedIndex()] ?? opts[0];
      if (target) {
        this.selectOption(target);
      }
    }
  }

  selectOption(opt: SearchableSelectOption): void {
    this.valueChange.emit(opt.value);
    this.close();
  }

  clearSelection(event: Event): void {
    event.stopPropagation();
    this.valueChange.emit('');
    this.close();
  }
}

import { Component, computed, input, output } from '@angular/core';
import { IconComponent } from '../icon/icon.component';

/**
 * Barra de paginación reutilizable estilo Stitch para tablas y grillas del ERP.
 * Usa índices base 0 compatibles con Page<T> de Spring Data y paginación local con Signals.
 */
@Component({
  selector: 'app-table-pagination',
  standalone: true,
  imports: [IconComponent],
  template: `
    @if (totalItems() > 0) {
      <div
        [attr.data-testid]="testId()"
        class="px-4 py-3 border-t border-border bg-surface-muted/40 flex flex-wrap items-center justify-between gap-3 text-xs"
      >
        <div class="flex flex-wrap items-center gap-3 text-bodytext">
          <span>
            Mostrando <strong class="text-link">{{ startItem() }}–{{ endItem() }}</strong> de
            <strong class="text-link">{{ totalItems() }} {{ itemLabel() }}</strong>
          </span>

          <label class="inline-flex items-center gap-1.5">
            <span class="text-[11px] text-bodytext">Por página</span>
            <select
              [attr.data-testid]="testId() + '-size'"
              [value]="pageSize()"
              (change)="onSizeSelectChange($event)"
              aria-label="Cantidad de registros por página"
              class="px-2 py-1 text-xs rounded-md border border-border bg-surface text-link focus:border-primary focus:outline-none"
            >
              @for (sizeOpt of pageSizeOptions(); track sizeOpt) {
                <option [value]="sizeOpt" [selected]="sizeOpt === pageSize()">{{ sizeOpt }}</option>
              }
            </select>
          </label>
        </div>

        <div class="flex items-center gap-1">
          <button
            type="button"
            [attr.data-testid]="testId() + '-prev'"
            [disabled]="page() <= 0"
            (click)="goToPage(page() - 1)"
            aria-label="Página anterior"
            class="min-h-[44px] min-w-[44px] justify-center md:min-h-0 md:min-w-0 px-2.5 py-1.5 rounded-md border border-border bg-surface text-link hover:border-primary disabled:opacity-45 disabled:cursor-not-allowed cursor-pointer inline-flex items-center gap-1 font-semibold transition-colors"
          >
            <app-icon name="arrow-left" size="xs"></app-icon>
            <span class="hidden md:inline">Anterior</span>
          </button>

          @for (p of visiblePages(); track p) {
            <button
              type="button"
              [attr.data-testid]="testId() + '-page-' + p"
              (click)="goToPage(p)"
              [class.bg-primary]="p === page()"
              [class.text-white]="p === page()"
              [class.border-primary]="p === page()"
              [class.bg-surface]="p !== page()"
              [class.text-link]="p !== page()"
              [class.border-border]="p !== page()"
              class="hidden md:inline-block min-w-[30px] h-[30px] px-2 rounded-md border text-xs font-bold hover:border-primary cursor-pointer transition-colors"
            >
              {{ p + 1 }}
            </button>
          }

          <button
            type="button"
            [attr.data-testid]="testId() + '-next'"
            [disabled]="page() >= totalPages() - 1"
            (click)="goToPage(page() + 1)"
            aria-label="Página siguiente"
            class="min-h-[44px] min-w-[44px] justify-center md:min-h-0 md:min-w-0 px-2.5 py-1.5 rounded-md border border-border bg-surface text-link hover:border-primary disabled:opacity-45 disabled:cursor-not-allowed cursor-pointer inline-flex items-center gap-1 font-semibold transition-colors"
          >
            <span class="hidden md:inline">Siguiente</span>
            <app-icon name="alt-arrow-right" size="xs"></app-icon>
          </button>
        </div>
      </div>
    }
  `,
})
export class TablePaginationComponent {
  readonly page = input.required<number>();
  readonly pageSize = input.required<number>();
  readonly totalItems = input.required<number>();
  readonly pageSizeOptions = input<number[]>([10, 20, 50]);
  readonly itemLabel = input<string>('registros');
  readonly testId = input<string>('table-pagination');

  readonly pageChange = output<number>();
  readonly pageSizeChange = output<number>();

  readonly totalPages = computed<number>(() =>
    Math.max(1, Math.ceil(this.totalItems() / Math.max(1, this.pageSize())))
  );

  readonly startItem = computed<number>(() =>
    this.totalItems() === 0 ? 0 : this.page() * this.pageSize() + 1
  );

  readonly endItem = computed<number>(() =>
    Math.min(this.totalItems(), (this.page() + 1) * this.pageSize())
  );

  readonly visiblePages = computed<number[]>(() => {
    const total = this.totalPages();
    const current = Math.max(0, Math.min(this.page(), total - 1));
    const maxButtons = 5;
    let start = Math.max(0, current - Math.floor(maxButtons / 2));
    const end = Math.min(total - 1, start + maxButtons - 1);
    start = Math.max(0, end - maxButtons + 1);

    const pages: number[] = [];
    for (let i = start; i <= end; i += 1) {
      pages.push(i);
    }
    return pages;
  });

  goToPage(targetPage: number): void {
    const clamped = Math.max(0, Math.min(targetPage, this.totalPages() - 1));
    if (clamped !== this.page()) {
      this.pageChange.emit(clamped);
    }
  }

  onSizeSelectChange(event: Event): void {
    const nextSize = Number((event.target as HTMLSelectElement).value);
    if (Number.isFinite(nextSize) && nextSize > 0 && nextSize !== this.pageSize()) {
      this.pageSizeChange.emit(nextSize);
    }
  }
}

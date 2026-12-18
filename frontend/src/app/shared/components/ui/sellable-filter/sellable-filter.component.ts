import { CommonModule } from '@angular/common';
import { Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CategoryDto } from '../../../../core/models/catalog.models';
import { resolveCategoryEmoji } from '../../../utils/category-icon.utils';

export type SellableFilterArchetype = 'ALL' | 'PHYSICAL_DIRECT' | 'PHYSICAL_PREPARED' | 'SERVICE';

@Component({
  selector: 'app-sellable-filter',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="flex flex-col gap-2.5 w-full">
      <div class="flex flex-col md:flex-row gap-2.5 items-stretch md:items-center">
        <div class="relative flex-1 min-w-[200px]">
          <span class="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-bodytext/60">
            🔍
          </span>
          <input
            type="text"
            data-testid="dish-search-input"
            [ngModel]="searchQuery()"
            (ngModelChange)="searchQuery.set($event)"
            [placeholder]="searchPlaceholder()"
            class="form-control !pl-10 text-sm"
          />
        </div>

        <div class="w-full md:w-52">
          <select
            data-testid="dish-category-filter"
            [ngModel]="selectedCategoryId()"
            (ngModelChange)="selectedCategoryId.set($event)"
            class="form-control text-sm"
            aria-label="Filtrar por categoría"
          >
            <option value="">Todas las categorías</option>
            @for (cat of categories(); track cat.id) {
              <option [value]="cat.id">{{ categoryEmoji(cat.icon) }} {{ cat.name }}</option>
            }
          </select>
        </div>

        <div class="w-full md:w-56">
          <select
            data-testid="sellable-archetype-filter"
            [ngModel]="selectedArchetype()"
            (ngModelChange)="selectedArchetype.set($event)"
            class="form-control text-sm"
            aria-label="Filtrar por tipo de producto o servicio"
          >
            <option value="ALL">Todos los tipos</option>
            <option value="PHYSICAL_DIRECT">Producto Físico Directo</option>
            @if (showPreparedOption()) {
              <option value="PHYSICAL_PREPARED">Elaborado (Materias Primas)</option>
            }
            <option value="SERVICE">Servicio / Intangible</option>
          </select>
        </div>
      </div>

      @if (selectable() && visibleCount() > 0) {
        <div class="flex flex-wrap items-center justify-between gap-2 text-xs bg-lightgray/40 dark:bg-darkborder/20 px-3 py-1.5 rounded-[6px] border border-border/70 dark:border-darkborder">
          <div class="flex items-center gap-2 text-bodytext dark:text-darklink">
            <span>
              Mostrando <strong class="text-link dark:text-white">{{ visibleCount() }}</strong> vendible(s)
            </span>
            @if (selectedCount() > 0) {
              <span
                data-testid="sellable-selected-badge"
                class="px-2 py-0.5 rounded-full bg-lightprimary text-primary font-bold"
              >
                {{ selectedCount() }} seleccionado(s)
              </span>
            }
          </div>

          <div class="flex items-center gap-2">
            <button
              type="button"
              data-testid="sellable-select-all-btn"
              (click)="selectAllVisible.emit()"
              class="text-primary hover:underline font-semibold cursor-pointer"
            >
              Seleccionar visibles
            </button>
            @if (selectedCount() > 0) {
              <button
                type="button"
                data-testid="sellable-clear-selection-btn"
                (click)="clearSelection.emit()"
                class="text-error hover:underline font-semibold cursor-pointer"
              >
                Limpiar selección
              </button>
            }
          </div>
        </div>
      }
    </div>
  `,
})
export class SellableFilterComponent {
  readonly categoryEmoji = resolveCategoryEmoji;
  readonly searchQuery = model<string>('');
  readonly selectedCategoryId = model<string>('');
  readonly selectedArchetype = model<SellableFilterArchetype>('ALL');
  readonly categories = input<CategoryDto[]>([]);
  readonly showPreparedOption = input<boolean>(true);
  readonly selectable = input<boolean>(false);
  readonly selectedCount = input<number>(0);
  readonly visibleCount = input<number>(0);
  readonly searchPlaceholder = input<string>('Buscar producto o servicio por nombre o código SKU...');

  readonly selectAllVisible = output<void>();
  readonly clearSelection = output<void>();
}

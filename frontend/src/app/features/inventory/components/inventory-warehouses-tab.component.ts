import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { StoredProductDto, WarehouseDto, WarehouseType } from '../../../core/models/warehouse.models';
import { WarehouseService } from '../../../core/services/warehouse.service';
import { RouterLink } from '@angular/router';
import { ReplenishmentConfigDrawerComponent } from './replenishment-config-drawer.component';
import {
  BadgeComponent,
  ButtonComponent,
  CardComponent,
  DrawerComponent,
  StackedCellDirective,
  StackedRowsDirective,
  TablePaginationComponent,
} from '../../../shared/components/ui';

interface TransferDraftLine {
  productId: string;
  quantity: number | null;
}

const EMPTY_LINE: TransferDraftLine = { productId: '', quantity: null };

/** Almacenes y mostradores de la sucursal y su stock (TASK-1128). */
@Component({
  selector: 'app-inventory-warehouses-tab',
  standalone: true,
  imports: [
    DatePipe,
    DecimalPipe,
    BadgeComponent,
    ButtonComponent,
    CardComponent,
    DrawerComponent,
    StackedCellDirective,
    StackedRowsDirective,
    TablePaginationComponent,
    ReplenishmentConfigDrawerComponent,
    RouterLink,
  ],
  host: { class: 'block' },
  template: `
    <div class="flex flex-col lg:flex-row gap-4 items-start">
      <div class="flex-1 min-w-0 w-full space-y-3">
        @if (replenishCounterId()) {
          <a
            routerLink="/finance"
            [queryParams]="{ tab: 'sessions', openSession: 1 }"
            data-testid="back-to-session"
            class="inline-block text-xs font-semibold text-primary hover:underline"
          >
            ← Volver a la jornada
          </a>
        }
        @if (openedPlace(); as place) {
          <app-card [noPadding]="true">
            <div class="p-4 border-b border-border flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <input
                type="search"
                data-testid="warehouse-stock-search"
                class="form-control text-xs sm:max-w-xs"
                placeholder="Buscar producto o código..."
                aria-label="Buscar producto"
                [value]="search()"
                (input)="searchFor($any($event.target).value)"
              />
              @if (canTransfer() && place.active) {
                <app-button variant="soft-primary" size="sm" iconLeft="refresh" data-testid="transfer-from-place" (btnClick)="openTransfer()">
                  Trasladar desde aquí
                </app-button>
              }
            </div>

            @if (stockFailed()) {
              <div role="alert" class="py-12 text-center text-sm text-bodytext">
                No se pudo cargar el stock.
                <button type="button" (click)="loadStock()" class="text-primary font-semibold hover:underline cursor-pointer">Reintentar</button>
              </div>
            } @else if (!stockLoading() && filteredStock().length === 0) {
              <div data-testid="warehouse-stock-empty" class="py-12 text-center text-sm text-bodytext">
                {{ search() ? 'Ningún producto coincide.' : 'Aquí no hay productos.' }}
              </div>
            } @else {
              <div class="overflow-x-auto" [attr.aria-busy]="stockLoading()">
                <table appStackedRows class="w-full text-left text-xs text-link">
                  <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
                    <tr>
                      <th class="py-2.5 px-4">Producto</th>
                      <th class="py-2.5 px-3">Lotes</th>
                      <th class="py-2.5 px-4 text-right">Cantidad</th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-border">
                    @for (product of pagedStock(); track product.inventoryItemId) {
                      <tr role="row" data-testid="warehouse-stock-row">
                        <td appStackedCell="title" class="py-3 px-4">
                          <span class="font-semibold">{{ product.itemName }}</span>
                          <span class="block text-[11px] text-bodytext">{{ product.itemCode }}</span>
                        </td>
                        <td appStackedCell="meta" class="py-3 px-3 text-[11px] text-bodytext">
                          @for (lot of product.lots; track lot.lotCode) {
                            <span class="block">
                              {{ lot.lotCode }}: {{ lot.quantity | number: '1.0-3' }}
                              @if (lot.expirationDate) {
                                · vence {{ lot.expirationDate | date: 'dd/MM/yyyy' }}
                              }
                            </span>
                          } @empty {
                            Sin lotes
                          }
                        </td>
                        <td appStackedCell="value" stackedLabel="Cantidad" class="py-3 px-4 text-right font-bold whitespace-nowrap">
                          {{ product.quantity | number: '1.0-3' }} {{ product.unit }}
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <app-table-pagination
                testId="warehouse-stock-pagination"
                itemLabel="productos"
                [page]="page()"
                [pageSize]="pageSize()"
                [totalItems]="filteredStock().length"
                (pageChange)="page.set($event)"
                (pageSizeChange)="pageSize.set($event); page.set(0)"
              ></app-table-pagination>
            }
          </app-card>
        } @else {
          <app-card [noPadding]="true">
            @if (loadFailed()) {
              <div role="alert" class="py-12 text-center text-sm text-bodytext">
                No se pudieron cargar los almacenes.
                <button type="button" (click)="loadPlaces()" class="text-primary font-semibold hover:underline cursor-pointer">Reintentar</button>
              </div>
            } @else {
              <div class="overflow-x-auto">
                <table appStackedRows class="w-full text-left text-xs text-link">
                  <thead class="bg-canvas border-b border-border text-[11px] font-semibold text-bodytext uppercase tracking-wider">
                    <tr>
                      <th class="py-2.5 px-4">Nombre</th>
                      <th class="py-2.5 px-3">Tipo</th>
                      <th class="py-2.5 px-3">Estado</th>
                      <th class="py-2.5 px-4"><span class="sr-only">Acciones</span></th>
                    </tr>
                  </thead>
                  <tbody class="divide-y divide-border">
                    @for (place of pagedPlaces(); track place.id) {
                      <tr role="row" data-testid="warehouse-row">
                        <td appStackedCell="title" class="py-3 px-4">
                          <span class="font-semibold">{{ place.name }}</span>
                          @if (place.defaultSalesPoint) {
                            <app-badge size="sm" color="primary" class="ml-2">Aquí se vende</app-badge>
                          }
                        </td>
                        <td appStackedCell="meta" class="py-3 px-3">{{ place.type === 'COUNTER' ? 'Mostrador' : 'Almacén' }}</td>
                        <td appStackedCell="status" class="py-3 px-3">
                          <app-badge size="sm" [color]="place.active ? 'success' : 'warning'">
                            {{ place.active ? 'Activo' : 'Inactivo' }}
                          </app-badge>
                        </td>
                        <td appStackedCell="action" class="py-3 px-4">
                          <div class="flex items-center justify-end gap-2">
                            <app-button variant="soft-primary" size="sm" [attr.data-testid]="'warehouse-open-' + place.id" (btnClick)="openPlace(place)">
                              Ver stock
                            </app-button>
                            @if (canManage() && place.type === 'COUNTER' && place.active) {
                              <app-button variant="neutral" size="sm" [attr.data-testid]="'warehouse-replenishment-' + place.id" (btnClick)="configuring.set(place)">
                                Reposición
                              </app-button>
                            }
                            @if (canManage()) {
                              <app-button variant="neutral" size="sm" [attr.data-testid]="'warehouse-edit-' + place.id" (btnClick)="openEdit(place)">
                                Editar
                              </app-button>
                            }
                          </div>
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <app-table-pagination
                testId="warehouses-pagination"
                itemLabel="lugares"
                [page]="placesPage()"
                [pageSize]="placesPageSize()"
                [totalItems]="places().length"
                (pageChange)="placesPage.set($event)"
                (pageSizeChange)="placesPageSize.set($event); placesPage.set(0)"
              ></app-table-pagination>
            }
          </app-card>
        }
      </div>

      <app-drawer
        pageDrawer
        data-testid="transfer-drawer"
        title="Trasladar productos"
        subtitle="El total de la sucursal no cambia."
        width="md"
        [isOpen]="drawer() === 'transfer'"
        [hasFooter]="true"
        (closed)="closeDrawer()"
      >
        <div class="space-y-4 text-xs">
          <label class="block space-y-1 font-semibold text-bodytext">
            Desde
            <select data-testid="transfer-source" class="form-control text-xs" (change)="chooseSource($any($event.target).value)">
              @for (place of activePlaces(); track place.id) {
                <option [value]="place.id" [selected]="place.id === sourceId()">{{ place.name }}</option>
              }
            </select>
          </label>
          <label class="block space-y-1 font-semibold text-bodytext">
            Hacia
            <select data-testid="transfer-destination" class="form-control text-xs" (change)="chooseDestination($any($event.target).value)">
              <option value="" [selected]="!destinationId()">Elige el destino</option>
              @for (place of destinations(); track place.id) {
                <option [value]="place.id" [selected]="place.id === destinationId()">{{ place.name }}</option>
              }
            </select>
          </label>

          <div class="space-y-3">
            @for (line of lines(); track $index; let i = $index) {
              <div class="space-y-1">
                <div class="flex items-center gap-2">
                  <select
                    class="form-control text-xs flex-1 min-w-0"
                    aria-label="Producto a trasladar"
                    [attr.data-testid]="'transfer-product-' + i"
                    (change)="editLine(i, { productId: $any($event.target).value })"
                  >
                    <option value="" [selected]="!line.productId">Elige un producto</option>
                    @for (product of optionsFor(i); track product.inventoryItemId) {
                      <option [value]="product.inventoryItemId" [selected]="product.inventoryItemId === line.productId">
                        {{ product.itemName }} ({{ product.quantity | number: '1.0-3' }})
                      </option>
                    }
                  </select>
                  <input
                    type="number"
                    min="0"
                    step="any"
                    class="form-control text-xs w-24"
                    aria-label="Cantidad a trasladar"
                    [attr.data-testid]="'transfer-quantity-' + i"
                    [value]="line.quantity ?? ''"
                    (input)="editLine(i, { quantity: $any($event.target).value === '' ? null : +$any($event.target).value })"
                  />
                  @if (lines().length > 1) {
                    <button type="button" class="text-error font-bold px-1 cursor-pointer" aria-label="Quitar producto" (click)="removeLine(i)">&times;</button>
                  }
                </div>
                @if (lineError(line); as error) {
                  <p class="text-[11px] text-error font-semibold" [attr.data-testid]="'transfer-line-error-' + i">{{ error }}</p>
                }
              </div>
            }
            <button type="button" data-testid="transfer-add-line" class="text-primary font-semibold hover:underline cursor-pointer" (click)="addLine()">
              + Añadir otro producto
            </button>
          </div>

          <label class="block space-y-1 font-semibold text-bodytext">
            Nota (opcional)
            <textarea rows="2" maxlength="500" class="form-control text-xs" data-testid="transfer-notes" [value]="notes()" (input)="writeNotes($any($event.target).value)"></textarea>
          </label>

          @if (drawerError(); as error) {
            <p role="alert" data-testid="transfer-error" class="text-error font-semibold">{{ error }}</p>
          }
        </div>
        <div drawerFooter class="flex items-center justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="closeDrawer()">Cancelar</app-button>
          <app-button variant="primary" size="sm" data-testid="transfer-confirm" [disabled]="!canConfirmTransfer()" [loading]="saving()" (btnClick)="confirmTransfer()">
            Confirmar traslado
          </app-button>
        </div>
      </app-drawer>

      <app-replenishment-config-drawer
        [counter]="configuring()"
        (closed)="configuring.set(null)"
      ></app-replenishment-config-drawer>

      <app-drawer
        pageDrawer
        data-testid="warehouse-drawer"
        [title]="editing() ? 'Editar lugar' : 'Nuevo almacén o mostrador'"
        width="md"
        [isOpen]="drawer() === 'place'"
        [hasFooter]="true"
        (closed)="closeDrawer()"
      >
        <div class="space-y-4 text-xs">
          <label class="block space-y-1 font-semibold text-bodytext">
            Nombre
            <input data-testid="warehouse-name" class="form-control text-xs" maxlength="80" [value]="name()" (input)="name.set($any($event.target).value)" />
          </label>
          @if (!editing()) {
            <label class="block space-y-1 font-semibold text-bodytext">
              Tipo
              <select data-testid="warehouse-type" class="form-control text-xs" (change)="type.set($any($event.target).value)">
                <option value="STORAGE" [selected]="type() === 'STORAGE'">Almacén (guarda mercadería)</option>
                <option value="COUNTER" [selected]="type() === 'COUNTER'">Mostrador (puesto de venta)</option>
              </select>
            </label>
          } @else {
            <label class="flex items-center gap-2 font-semibold text-bodytext">
              <input type="checkbox" data-testid="warehouse-active" [checked]="active()" [disabled]="editing()!.defaultSalesPoint" (change)="active.set($any($event.target).checked)" />
              Activo
            </label>
            @if (editing()!.defaultSalesPoint) {
              <p class="text-[11px] text-bodytext">Las ventas descuentan de aquí, así que no se puede desactivar.</p>
            }
          }
          @if (drawerError(); as error) {
            <p role="alert" data-testid="warehouse-error" class="text-error font-semibold">{{ error }}</p>
          }
        </div>
        <div drawerFooter class="flex items-center justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="closeDrawer()">Cancelar</app-button>
          <app-button variant="primary" size="sm" data-testid="warehouse-save" [disabled]="!name().trim()" [loading]="saving()" (btnClick)="savePlace()">
            Guardar
          </app-button>
        </div>
      </app-drawer>
    </div>
  `,
})
export class InventoryWarehousesTabComponent {
  private readonly warehouseService = inject(WarehouseService);
  private placesRequest?: Subscription;
  private stockRequest?: Subscription;
  private sourceRequest?: Subscription;
  /** Se repite al reintentar el mismo traslado, para que no se aplique dos veces. */
  private transferId = crypto.randomUUID();

  readonly branchId = input.required<string>();
  readonly canTransfer = input<boolean>(false);
  readonly canManage = input<boolean>(false);
  readonly completed = output<void>();
  /** Mostrador cuya reposición se pidió ajustar desde Abrir jornada. */
  readonly replenishCounterId = input<string | null>(null);
  readonly configuring = signal<WarehouseDto | null>(null);

  readonly places = signal<WarehouseDto[]>([]);
  readonly loadFailed = signal(false);
  readonly placesPage = signal(0);
  readonly placesPageSize = signal(10);
  readonly pagedPlaces = computed(() => this.slice(this.places(), this.placesPage(), this.placesPageSize()));

  readonly openedPlace = signal<WarehouseDto | null>(null);
  readonly stock = signal<StoredProductDto[]>([]);
  readonly stockLoading = signal(false);
  readonly stockFailed = signal(false);
  readonly search = signal('');
  readonly page = signal(0);
  readonly pageSize = signal(10);
  readonly filteredStock = computed(() => {
    const term = this.search().trim().toLowerCase();
    return term
      ? this.stock().filter((p) => `${p.itemName} ${p.itemCode}`.toLowerCase().includes(term))
      : this.stock();
  });
  readonly pagedStock = computed(() => this.slice(this.filteredStock(), this.page(), this.pageSize()));

  readonly drawer = signal<'transfer' | 'place' | null>(null);
  readonly drawerError = signal<string | null>(null);
  readonly saving = signal(false);

  readonly sourceId = signal('');
  readonly destinationId = signal('');
  readonly sourceStock = signal<StoredProductDto[]>([]);
  readonly lines = signal<TransferDraftLine[]>([EMPTY_LINE]);
  readonly notes = signal('');
  readonly activePlaces = computed(() => this.places().filter((p) => p.active));
  readonly destinations = computed(() => this.activePlaces().filter((p) => p.id !== this.sourceId()));
  readonly canConfirmTransfer = computed(
    () =>
      !this.saving() &&
      !!this.sourceId() &&
      !!this.destinationId() &&
      this.lines().every((l) => l.productId && l.quantity !== null && l.quantity > 0 && !this.lineError(l))
  );

  readonly editing = signal<WarehouseDto | null>(null);
  readonly name = signal('');
  readonly type = signal<WarehouseType>('STORAGE');
  readonly active = signal(true);

  constructor() {
    effect(() => {
      this.branchId();
      untracked(() => {
        this.closeDrawer();
        this.closePlace();
        this.configuring.set(null);
        this.places.set([]);
        this.loadPlaces();
      });
    });
  }

  loadPlaces(): void {
    this.placesRequest?.unsubscribe();
    this.loadFailed.set(false);
    if (!this.branchId()) return;
    this.placesRequest = this.warehouseService.list(this.branchId()).subscribe({
      next: (places) => {
        this.places.set(places);
        const wanted = places.find((place) => place.id === this.replenishCounterId());
        if (wanted && this.canManage()) this.configuring.set(wanted);
      },
      error: () => this.loadFailed.set(true),
    });
  }

  openPlace(place: WarehouseDto): void {
    this.openedPlace.set(place);
    this.stock.set([]);
    this.search.set('');
    this.page.set(0);
    this.loadStock();
  }

  closePlace(): void {
    this.stockRequest?.unsubscribe();
    this.openedPlace.set(null);
  }

  loadStock(): void {
    const place = this.openedPlace();
    if (!place) return;
    this.stockRequest?.unsubscribe();
    this.stockFailed.set(false);
    this.stockLoading.set(true);
    this.stockRequest = this.warehouseService.stock(place.id).subscribe({
      next: (stock) => {
        this.stock.set(stock);
        this.stockLoading.set(false);
      },
      error: () => {
        this.stockFailed.set(true);
        this.stockLoading.set(false);
      },
    });
  }

  searchFor(term: string): void {
    this.search.set(term);
    this.page.set(0);
  }

  openTransfer(): void {
    const opened = this.openedPlace();
    const source = opened?.active
      ? opened
      : (this.activePlaces().find((p) => p.type === 'STORAGE') ?? this.activePlaces()[0]);
    if (!source) return;
    this.notes.set('');
    this.drawerError.set(null);
    this.drawer.set('transfer');
    this.chooseSource(source.id);
    const others = this.destinations();
    this.destinationId.set(others.length === 1 ? others[0].id : '');
  }

  chooseSource(id: string): void {
    this.sourceId.set(id);
    if (this.destinationId() === id) this.destinationId.set('');
    this.lines.set([EMPTY_LINE]);
    this.sourceStock.set([]);
    this.changeTransfer();
    this.sourceRequest?.unsubscribe();
    this.sourceRequest = this.warehouseService.stock(id).subscribe({
      next: (stock) => this.sourceStock.set(stock.filter((p) => p.quantity > 0)),
      error: () => this.drawerError.set('No se pudo cargar el stock del origen.'),
    });
  }

  chooseDestination(id: string): void {
    this.destinationId.set(id);
    this.changeTransfer();
  }

  editLine(index: number, change: Partial<TransferDraftLine>): void {
    this.lines.update((lines) => lines.map((line, i) => (i === index ? { ...line, ...change } : line)));
    this.changeTransfer();
  }

  addLine(): void {
    this.lines.update((lines) => [...lines, EMPTY_LINE]);
    this.changeTransfer();
  }

  removeLine(index: number): void {
    this.lines.update((lines) => lines.filter((_, i) => i !== index));
    this.changeTransfer();
  }

  writeNotes(value: string): void {
    this.notes.set(value);
    this.changeTransfer();
  }

  /** Cada producto se elige una sola vez. */
  optionsFor(index: number): StoredProductDto[] {
    const taken = new Set(this.lines().filter((_, i) => i !== index).map((l) => l.productId));
    return this.sourceStock().filter((p) => !taken.has(p.inventoryItemId));
  }

  lineError(line: TransferDraftLine): string | null {
    const product = this.sourceStock().find((p) => p.inventoryItemId === line.productId);
    if (!product || line.quantity === null) return null;
    if (line.quantity <= 0) return 'La cantidad debe ser mayor que cero.';
    return line.quantity > product.quantity ? `Solo hay ${product.quantity} en el origen.` : null;
  }

  confirmTransfer(): void {
    if (!this.canConfirmTransfer()) return;
    this.saving.set(true);
    this.drawerError.set(null);
    this.warehouseService
      .transfer({
        clientTransferId: this.transferId,
        sourceWarehouseId: this.sourceId(),
        destinationWarehouseId: this.destinationId(),
        lines: this.lines().map((l) => ({ inventoryItemId: l.productId, quantity: l.quantity! })),
        notes: this.notes().trim() || undefined,
      })
      .subscribe({
        next: () => {
          this.saving.set(false);
          this.closeDrawer();
          this.transferId = crypto.randomUUID();
          this.loadStock();
          this.completed.emit();
        },
        error: (error: HttpErrorResponse) => this.fail(error, 'No se pudo hacer el traslado.'),
      });
  }

  openCreate(): void {
    this.editing.set(null);
    this.name.set('');
    this.type.set('STORAGE');
    this.active.set(true);
    this.drawerError.set(null);
    this.drawer.set('place');
  }

  openEdit(place: WarehouseDto): void {
    this.editing.set(place);
    this.name.set(place.name);
    this.active.set(place.active);
    this.drawerError.set(null);
    this.drawer.set('place');
  }

  savePlace(): void {
    const name = this.name().trim();
    if (!name || this.saving()) return;
    const editing = this.editing();
    this.saving.set(true);
    this.drawerError.set(null);
    const request = editing
      ? this.warehouseService.update(editing.id, name, this.active())
      : this.warehouseService.create(this.branchId(), name, this.type());
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.closeDrawer();
        this.loadPlaces();
      },
      error: (error: HttpErrorResponse) => this.fail(error, 'No se pudo guardar.'),
    });
  }

  closeDrawer(): void {
    this.sourceRequest?.unsubscribe();
    this.drawer.set(null);
  }

  /** Un traslado distinto es una solicitud nueva. */
  private changeTransfer(): void {
    this.transferId = crypto.randomUUID();
    this.drawerError.set(null);
  }

  private fail(error: HttpErrorResponse, fallback: string): void {
    this.saving.set(false);
    this.drawerError.set(error.error?.detail ?? fallback);
  }

  private slice<T>(items: T[], page: number, size: number): T[] {
    return items.slice(page * size, (page + 1) * size);
  }
}

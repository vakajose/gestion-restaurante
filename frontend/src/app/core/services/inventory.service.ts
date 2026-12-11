import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import {
  CreateInventoryBatchLoadRequest,
  CreateInventoryItemRequest,
  InitialStockRequest,
  InventoryBatchLoadDto,
  InventoryItemDto,
  InventoryItemType,
  InventoryPageResponse,
  KardexMovementDto,
  StockAdjustmentRequest,
  StockBalanceDto,
  UpdateInventoryItemRequest,
} from '../models/inventory.models';
import {
  ArchivedEntityDto,
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
  LifecycleStatusUpdateRequest,
} from '../models/lifecycle.models';

@Injectable({
  providedIn: 'root',
})
export class InventoryService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/inventory';

  // Signals de estado
  readonly stockList = signal<StockBalanceDto[]>([]);
  readonly inventoryItems = signal<InventoryItemDto[]>([]);
  readonly batchLoads = signal<InventoryBatchLoadDto[]>([]);
  readonly batchLoadsTotal = signal<number>(0);
  readonly batchLoadsTotalPages = signal<number>(0);
  readonly selectedBatchLoad = signal<InventoryBatchLoadDto | null>(null);
  readonly kardexMovements = signal<KardexMovementDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  // Computed signals para métricas y KPIs (Stock legado)
  readonly totalIngredientsCount = computed(() => this.stockList().length);
  readonly lowStockCount = computed(
    () => this.stockList().filter((item) => item.isLowStock).length
  );
  readonly totalInventoryValue = computed(() =>
    this.stockList().reduce((acc, item) => acc + (item.totalValue || 0), 0)
  );

  // Computed signals para KPIs del maestro agnóstico de inventario
  readonly totalItemsCount = computed(() => this.inventoryItems().length);
  readonly lowStockItemsCount = computed(
    () =>
      this.inventoryItems().filter(
        (item) => item.isActive && (item.currentStock || 0) <= (item.minStock || 0)
      ).length
  );
  readonly totalItemsValue = computed(() =>
    this.inventoryItems().reduce(
      (acc, item) => acc + (item.currentStock || 0) * (item.baseUnitCost || 0),
      0
    )
  );

  loadItems(filters?: {
    branchId?: string | null;
    search?: string;
    itemType?: InventoryItemType | '';
    activeOnly?: boolean;
  }): Observable<InventoryItemDto[]> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (filters?.branchId) {
      params = params.set('branchId', filters.branchId);
    }
    if (filters?.search?.trim()) {
      params = params.set('search', filters.search.trim());
    }
    if (filters?.itemType) {
      params = params.set('itemType', filters.itemType);
    }
    if (filters?.activeOnly !== undefined) {
      params = params.set('activeOnly', String(filters.activeOnly));
    }

    return this.http.get<InventoryItemDto[]>(`${this.baseUrl}/items`, { params }).pipe(
      tap({
        next: (items) => {
          this.inventoryItems.set(items ?? []);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al cargar los ítems de inventario')
          );
        },
      })
    );
  }

  getItemById(id: string): Observable<InventoryItemDto> {
    return this.http.get<InventoryItemDto>(`${this.baseUrl}/items/${id}`);
  }

  getItemLifecycleImpact(itemId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/items/${itemId}/lifecycle-impact`, {
      params,
    });
  }

  updateItemStatus(
    itemId: string,
    request: LifecycleStatusUpdateRequest
  ): Observable<InventoryItemDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http
      .patch<InventoryItemDto>(`${this.baseUrl}/items/${itemId}/status`, request)
      .pipe(
        tap({
          next: (updated) => {
            this.inventoryItems.update((list) =>
              list.map((item) => (item.id === updated.id ? updated : item))
            );
            this.successMessage.set(
              updated.isActive
                ? `Ítem "${updated.name}" reactivado correctamente`
                : `Ítem "${updated.name}" pausado correctamente`
            );
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(
              this.extractErrorDetail(err, 'Error al actualizar el estado del ítem de inventario')
            );
          },
        })
      );
  }

  deleteItem(itemId: string, request?: LifecycleExecutionRequest): Observable<void> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http
      .delete<void>(`${this.baseUrl}/items/${itemId}`, request ? { body: request } : undefined)
      .pipe(
        tap({
          next: () => {
            this.inventoryItems.update((list) => list.filter((item) => item.id !== itemId));
            this.successMessage.set('Ítem archivado correctamente');
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(
              this.extractErrorDetail(err, 'Error al archivar el ítem de inventario')
            );
          },
        })
      );
  }

  getArchivedItems(q?: string): Observable<ArchivedEntityDto[]> {
    let params = new HttpParams();
    if (q?.trim()) {
      params = params.set('q', q.trim());
    }
    return this.http.get<ArchivedEntityDto[]>(`${this.baseUrl}/items/archived`, { params });
  }

  restoreItem(itemId: string): Observable<InventoryItemDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http.post<InventoryItemDto>(`${this.baseUrl}/items/${itemId}/restore`, {}).pipe(
      tap({
        next: (restored) => {
          this.inventoryItems.update((list) => {
            const exists = list.some((i) => i.id === restored.id);
            const next = exists
              ? list.map((i) => (i.id === restored.id ? restored : i))
              : [...list, restored];
            return next.sort((a, b) => a.name.localeCompare(b.name));
          });
          this.successMessage.set(
            `Ítem "${restored.name}" restaurado en estado pausado`
          );
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al restaurar el ítem de inventario')
          );
        },
      })
    );
  }

  createItem(request: CreateInventoryItemRequest): Observable<InventoryItemDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http.post<InventoryItemDto>(`${this.baseUrl}/items`, request).pipe(
      tap({
        next: (created) => {
          this.inventoryItems.update((list) =>
            [...list, created].sort((a, b) => a.name.localeCompare(b.name))
          );
          this.successMessage.set(
            `Ítem "${created.name}" (${created.code}) creado en inventario`
          );
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al crear el ítem de inventario')
          );
        },
      })
    );
  }

  updateItem(id: string, request: UpdateInventoryItemRequest): Observable<InventoryItemDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http.put<InventoryItemDto>(`${this.baseUrl}/items/${id}`, request).pipe(
      tap({
        next: (updated) => {
          this.inventoryItems.update((list) =>
            list.map((item) => (item.id === updated.id ? updated : item))
          );
          this.successMessage.set(
            `Ítem "${updated.name}" (${updated.code}) actualizado correctamente`
          );
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al actualizar el ítem de inventario')
          );
        },
      })
    );
  }

  createBatchLoad(
    request: CreateInventoryBatchLoadRequest,
    branchId?: string | null
  ): Observable<InventoryBatchLoadDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    return this.http
      .post<InventoryBatchLoadDto>(`${this.baseUrl}/batch-loads`, request, { params })
      .pipe(
        tap({
          next: (created) => {
            this.batchLoads.update((list) => [created, ...list]);
            this.batchLoadsTotal.update((total) => total + 1);
            this.successMessage.set(
              `Carga en lote registrada (${created.itemCount} ítems · Bs. ${created.totalAmount.toFixed(2)})`
            );
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(
              this.extractErrorDetail(err, 'Error al registrar la carga múltiple en lote')
            );
          },
        })
      );
  }

  loadBatchLoads(filters?: {
    branchId?: string | null;
    documentType?: string;
    search?: string;
    page?: number;
    size?: number;
  }): Observable<InventoryPageResponse<InventoryBatchLoadDto>> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (filters?.branchId) {
      params = params.set('branchId', filters.branchId);
    }
    if (filters?.documentType?.trim()) {
      params = params.set('documentType', filters.documentType.trim());
    }
    if (filters?.search?.trim()) {
      params = params.set('search', filters.search.trim());
    }
    if (filters?.page !== undefined) {
      params = params.set('page', String(filters.page));
    }
    if (filters?.size !== undefined) {
      params = params.set('size', String(filters.size));
    }

    return this.http
      .get<InventoryPageResponse<InventoryBatchLoadDto>>(`${this.baseUrl}/batch-loads`, { params })
      .pipe(
        tap({
          next: (res) => {
            const content = Array.isArray(res) ? res : (res?.content ?? []);
            const totalElements =
              res?.totalElements ?? res?.page?.totalElements ?? content.length;
            const totalPages = res?.totalPages ?? res?.page?.totalPages ?? 1;
            this.batchLoads.set(content);
            this.batchLoadsTotal.set(totalElements);
            this.batchLoadsTotalPages.set(totalPages);
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(
              this.extractErrorDetail(err, 'Error al cargar la bitácora de cargas en lote')
            );
          },
        })
      );
  }

  getBatchLoadById(id: string): Observable<InventoryBatchLoadDto> {
    this.errorMessage.set(null);
    return this.http.get<InventoryBatchLoadDto>(`${this.baseUrl}/batch-loads/${id}`).pipe(
      tap({
        next: (detail) => {
          this.selectedBatchLoad.set(detail);
        },
        error: (err) => {
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al consultar el detalle de la carga')
          );
        },
      })
    );
  }

  loadStock(branchId?: string | null): Observable<StockBalanceDto[]> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    return this.http.get<StockBalanceDto[]>(`${this.baseUrl}/stock`, { params }).pipe(
      tap({
        next: (items) => {
          this.stockList.set(items);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al cargar las existencias de inventario')
          );
        },
      })
    );
  }

  loadKardex(branchId?: string | null, ingredientId?: string | null): Observable<KardexMovementDto[]> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    if (ingredientId) {
      params = params.set('ingredientId', ingredientId);
    }

    return this.http.get<KardexMovementDto[]>(`${this.baseUrl}/kardex`, { params }).pipe(
      tap({
        next: (movements) => {
          this.kardexMovements.set(movements);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(
            this.extractErrorDetail(err, 'Error al cargar los movimientos del Kardex')
          );
        },
      })
    );
  }

  adjustStock(
    request: StockAdjustmentRequest,
    branchId?: string | null
  ): Observable<StockBalanceDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    return this.http
      .post<StockBalanceDto>(`${this.baseUrl}/stock/adjust`, request, { params })
      .pipe(
        tap({
          next: (updated) => {
            this.stockList.update((list) =>
              list.map((item) =>
                item.ingredientId === updated.ingredientId ? updated : item
              )
            );
            this.successMessage.set(
              `Stock de ${updated.ingredientName} actualizado a ${updated.currentQuantity} ${updated.unitOfMeasure}`
            );
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(
              this.extractErrorDetail(err, 'Error al procesar el ajuste de inventario')
            );
          },
        })
      );
  }

  registerInitialStock(
    request: InitialStockRequest,
    branchId?: string | null
  ): Observable<void> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }

    return this.http
      .post<void>(`${this.baseUrl}/stock/initial`, request, { params })
      .pipe(
        tap({
          next: () => {
            this.isLoading.set(false);
            this.successMessage.set('Stock inicial registrado exitosamente');
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(
              this.extractErrorDetail(err, 'Error al registrar el stock inicial')
            );
          },
        })
      );
  }

  clearAlerts(): void {
    this.errorMessage.set(null);
    this.successMessage.set(null);
  }

  private extractErrorDetail(err: unknown, fallback: string): string {
    const httpErr = err as {
      problemDetail?: { detail?: string };
      error?: { detail?: string; message?: string };
    } | null;
    return (
      httpErr?.problemDetail?.detail ||
      httpErr?.error?.detail ||
      httpErr?.error?.message ||
      fallback
    );
  }
}

import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import {
  BulkOnboardingCommitRequest,
  BulkOnboardingCommitResponse,
  BulkOnboardingRowRequest,
  BulkOnboardingValidateResponse,
  CountApplyRequest,
  CountPreviewRequest,
  CreateInventoryBatchLoadRequest,
  CreateInventoryCategoryRequest,
  CreateInventoryItemRequest,
  InitialStockRequest,
  InventoryBatchLoadDto,
  InventoryCategoryDto,
  InventoryCountSessionDto,
  InventoryItemDto,
  InventoryItemNature,
  InventoryItemPackagingDto,
  InventoryItemType,
  InventoryLotDto,
  InventoryLotStatus,
  InventoryPageResponse,
  KardexMovementDto,
  PendingDeductionDto,
  PendingDeductionStatus,
  SaveInventoryPackagingRequest,
  StockAdjustmentRequest,
  StockAdjustmentResponseDto,
  StockAdjustmentTypedRequest,
  StockBalanceDto,
  UpdateInventoryCategoryRequest,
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
  readonly categories = signal<InventoryCategoryDto[]>([]);
  readonly stockList = signal<StockBalanceDto[]>([]);
  readonly inventoryItems = signal<InventoryItemDto[]>([]);
  readonly lots = signal<InventoryLotDto[]>([]);
  readonly batchLoads = signal<InventoryBatchLoadDto[]>([]);
  readonly batchLoadsTotal = signal<number>(0);
  readonly batchLoadsTotalPages = signal<number>(0);
  readonly selectedBatchLoad = signal<InventoryBatchLoadDto | null>(null);
  readonly countSessions = signal<InventoryCountSessionDto[]>([]);
  readonly countSessionsTotal = signal<number>(0);
  readonly kardexMovements = signal<KardexMovementDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  // Computed KPIs
  readonly totalItemsCount = computed(() =>
    this.stockList().length > 0 ? this.stockList().length : this.inventoryItems().length
  );
  readonly lowStockCount = computed(
    () => this.stockList().filter((item) => item.isLowStock).length
  );
  readonly totalInventoryValue = computed(() =>
    this.stockList().reduce((acc, item) => acc + (item.totalValue || 0), 0)
  );
  readonly expiringSoonLotsCount = computed(
    () =>
      this.lots().filter(
        (l) => l.currentQuantity > 0 && (l.expirySemaphore === 'WARNING' || l.expirySemaphore === 'EXPIRED')
      ).length
  );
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

  // --- Categorías Jerárquicas ---

  loadCategories(activeOnly?: boolean): Observable<InventoryCategoryDto[]> {
    let params = new HttpParams();
    if (activeOnly !== undefined) {
      params = params.set('activeOnly', String(activeOnly));
    }
    return this.http.get<InventoryCategoryDto[]>(`${this.baseUrl}/categories`, { params }).pipe(
      tap({
        next: (cats) => this.categories.set(cats ?? []),
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al cargar categorías de inventario')),
      })
    );
  }

  createCategory(request: CreateInventoryCategoryRequest): Observable<InventoryCategoryDto> {
    return this.http.post<InventoryCategoryDto>(`${this.baseUrl}/categories`, request).pipe(
      tap({
        next: (created) => {
          this.categories.update((list) => [...list, created]);
          this.successMessage.set(`Categoría '${created.code} · ${created.name}' creada`);
        },
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al crear la categoría')),
      })
    );
  }

  updateCategory(id: string, request: UpdateInventoryCategoryRequest): Observable<InventoryCategoryDto> {
    return this.http.put<InventoryCategoryDto>(`${this.baseUrl}/categories/${id}`, request).pipe(
      tap({
        next: (updated) => {
          this.categories.update((list) => list.map((c) => (c.id === updated.id ? updated : c)));
          this.successMessage.set(`Categoría '${updated.name}' actualizada`);
        },
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al actualizar la categoría')),
      })
    );
  }

  getCategoryLifecycleImpact(id: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/categories/${id}/lifecycle-impact`, { params });
  }

  updateCategoryStatus(id: string, request: LifecycleStatusUpdateRequest): Observable<InventoryCategoryDto> {
    return this.http.patch<InventoryCategoryDto>(`${this.baseUrl}/categories/${id}/status`, request).pipe(
      tap({
        next: (updated) => this.categories.update((list) => list.map((c) => (c.id === updated.id ? updated : c))),
      })
    );
  }

  deleteCategory(id: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http
      .delete<void>(`${this.baseUrl}/categories/${id}`, { body: request })
      .pipe(tap(() => this.categories.update((list) => list.filter((c) => c.id !== id))));
  }

  // --- Maestro Único de Artículos ---

  loadItems(filters?: {
    branchId?: string | null;
    search?: string;
    itemType?: InventoryItemType | '';
    itemNature?: InventoryItemNature | '';
    categoryId?: string | null;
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
    if (filters?.itemNature) {
      params = params.set('itemNature', filters.itemNature);
    }
    if (filters?.categoryId) {
      params = params.set('categoryId', filters.categoryId);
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
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al cargar los artículos de inventario'));
        },
      })
    );
  }

  getItemById(id: string): Observable<InventoryItemDto> {
    return this.http.get<InventoryItemDto>(`${this.baseUrl}/items/${id}`);
  }

  getItemLifecycleImpact(itemId: string, action: LifecycleAction): Observable<LifecycleImpactDto> {
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/items/${itemId}/lifecycle-impact`, { params });
  }

  updateItemStatus(itemId: string, request: LifecycleStatusUpdateRequest): Observable<InventoryItemDto> {
    return this.http.patch<InventoryItemDto>(`${this.baseUrl}/items/${itemId}/status`, request).pipe(
      tap({
        next: (updated) => {
          this.inventoryItems.update((list) => list.map((it) => (it.id === updated.id ? updated : it)));
          this.successMessage.set(
            `Artículo '${updated.name}' ${updated.isActive ? 'reactivado' : 'pausado'} correctamente`
          );
        },
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al cambiar estado del artículo')),
      })
    );
  }

  deleteItem(itemId: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/items/${itemId}`, { body: request }).pipe(
      tap({
        next: () => {
          this.inventoryItems.update((list) => list.filter((it) => it.id !== itemId));
          this.successMessage.set('Artículo enviado a la Papelera');
        },
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al archivar el artículo')),
      })
    );
  }

  getArchivedItems(): Observable<ArchivedEntityDto[]> {
    return this.http.get<ArchivedEntityDto[]>(`${this.baseUrl}/items/archived`);
  }

  restoreItem(itemId: string): Observable<InventoryItemDto> {
    return this.http.post<InventoryItemDto>(`${this.baseUrl}/items/${itemId}/restore`, {}).pipe(
      tap({
        next: (restored) => {
          this.inventoryItems.update((list) => [restored, ...list.filter((it) => it.id !== restored.id)]);
          this.successMessage.set(`Artículo '${restored.name}' restaurado en estado pausado`);
        },
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al restaurar el artículo')),
      })
    );
  }

  createItem(request: CreateInventoryItemRequest): Observable<InventoryItemDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    return this.http.post<InventoryItemDto>(`${this.baseUrl}/items`, request).pipe(
      tap({
        next: (created) => {
          this.inventoryItems.update((list) => [created, ...list]);
          this.successMessage.set(`Artículo '${created.code} — ${created.name}' creado exitosamente`);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al crear el artículo de inventario'));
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
          this.inventoryItems.update((list) => list.map((it) => (it.id === updated.id ? updated : it)));
          this.successMessage.set(`Artículo '${updated.code} — ${updated.name}' actualizado`);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al actualizar el artículo de inventario'));
        },
      })
    );
  }

  // --- Presentaciones de Compra (Packagings) ---

  getItemPackagings(itemId: string): Observable<InventoryItemPackagingDto[]> {
    return this.http.get<InventoryItemPackagingDto[]>(`${this.baseUrl}/items/${itemId}/packagings`);
  }

  createItemPackaging(itemId: string, request: SaveInventoryPackagingRequest): Observable<InventoryItemPackagingDto> {
    return this.http.post<InventoryItemPackagingDto>(`${this.baseUrl}/items/${itemId}/packagings`, request);
  }

  updateItemPackaging(
    itemId: string,
    packagingId: string,
    request: SaveInventoryPackagingRequest
  ): Observable<InventoryItemPackagingDto> {
    return this.http.put<InventoryItemPackagingDto>(
      `${this.baseUrl}/items/${itemId}/packagings/${packagingId}`,
      request
    );
  }

  deleteItemPackaging(itemId: string, packagingId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/items/${itemId}/packagings/${packagingId}`);
  }

  // --- Lotes ---

  loadLots(filters?: {
    branchId?: string | null;
    inventoryItemId?: string | null;
    status?: InventoryLotStatus | null;
    expiringWithinDays?: number | null;
    expiredOnly?: boolean;
  }): Observable<InventoryLotDto[]> {
    let params = new HttpParams();
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.inventoryItemId) params = params.set('inventoryItemId', filters.inventoryItemId);
    if (filters?.status) params = params.set('status', filters.status);
    if (filters?.expiringWithinDays != null) {
      params = params.set('expiringWithinDays', String(filters.expiringWithinDays));
    }
    if (filters?.expiredOnly) params = params.set('expiredOnly', 'true');

    return this.http.get<InventoryLotDto[]>(`${this.baseUrl}/lots`, { params }).pipe(
      tap({ next: (lots) => this.lots.set(lots ?? []) })
    );
  }

  // --- Alta Masiva (.xlsx) ---

  downloadBulkTemplate(): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/bulk-onboarding/template`, { responseType: 'blob' });
  }

  validateBulkRows(rows: BulkOnboardingRowRequest[], branchId?: string | null): Observable<BulkOnboardingValidateResponse> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    return this.http.post<BulkOnboardingValidateResponse>(`${this.baseUrl}/bulk-onboarding/validate`, rows, { params });
  }

  validateBulkFile(file: File, branchId?: string | null): Observable<BulkOnboardingValidateResponse> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<BulkOnboardingValidateResponse>(`${this.baseUrl}/bulk-onboarding/validate`, formData, { params });
  }

  commitBulkOnboarding(request: BulkOnboardingCommitRequest): Observable<BulkOnboardingCommitResponse> {
    return this.http.post<BulkOnboardingCommitResponse>(`${this.baseUrl}/bulk-onboarding/commit`, request).pipe(
      tap({
        next: (res) =>
          this.successMessage.set(
            `Importación completada: ${res.createdItemsCount} artículos creados y ${res.stockInitializedCount} con stock inicial.`
          ),
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al confirmar la importación masiva')),
      })
    );
  }

  // --- Recepción de Compras y Lotes ---

  loadBatchLoads(filters?: {
    branchId?: string | null;
    documentType?: string;
    page?: number;
    size?: number;
  }): Observable<InventoryPageResponse<InventoryBatchLoadDto>> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams()
      .set('page', String(filters?.page ?? 0))
      .set('size', String(filters?.size ?? 10));
    if (filters?.branchId) params = params.set('branchId', filters.branchId);
    if (filters?.documentType) params = params.set('documentType', filters.documentType);

    return this.http
      .get<InventoryPageResponse<InventoryBatchLoadDto>>(`${this.baseUrl}/batch-loads`, { params })
      .pipe(
        tap({
          next: (res) => {
            this.batchLoads.set(res?.content ?? []);
            const totalElements = res?.page?.totalElements ?? res?.totalElements ?? res?.content?.length ?? 0;
            const totalPages = res?.page?.totalPages ?? res?.totalPages ?? 1;
            this.batchLoadsTotal.set(totalElements);
            this.batchLoadsTotalPages.set(totalPages);
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(this.extractErrorDetail(err, 'Error al cargar la bitácora de recepciones'));
          },
        })
      );
  }

  getBatchLoadById(id: string): Observable<InventoryBatchLoadDto> {
    return this.http.get<InventoryBatchLoadDto>(`${this.baseUrl}/batch-loads/${id}`).pipe(
      tap({ next: (detail) => this.selectedBatchLoad.set(detail) })
    );
  }

  createBatchLoad(
    request: CreateInventoryBatchLoadRequest,
    branchId?: string | null
  ): Observable<InventoryBatchLoadDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);

    return this.http
      .post<InventoryBatchLoadDto>(`${this.baseUrl}/batch-loads`, request, { params })
      .pipe(
        tap({
          next: (created) => {
            this.batchLoads.update((list) => [created, ...list]);
            this.successMessage.set(
              `Ingreso registrado (${created.itemCount} líneas · Total: Bs. ${(created.totalAmount || 0).toFixed(2)})`
            );
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(this.extractErrorDetail(err, 'Error al registrar el ingreso de stock'));
          },
        })
      );
  }

  // --- Sesiones de Conteo Físico ---

  previewCount(request: CountPreviewRequest, branchId?: string | null): Observable<InventoryCountSessionDto> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    return this.http.post<InventoryCountSessionDto>(`${this.baseUrl}/counts/preview`, request, { params });
  }

  applyCount(request: CountApplyRequest, branchId?: string | null): Observable<InventoryCountSessionDto> {
    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    return this.http.post<InventoryCountSessionDto>(`${this.baseUrl}/counts/apply`, request, { params }).pipe(
      tap({
        next: (session) =>
          this.successMessage.set(
            `Conteo ${session.sessionCode} aplicado al Kardex (${session.totalItemsCounted} líneas procesadas).`
          ),
        error: (err) =>
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al aplicar conciliación de conteo físico')),
      })
    );
  }

  loadCountSessions(
    branchId?: string | null,
    page = 0,
    size = 10
  ): Observable<InventoryPageResponse<InventoryCountSessionDto>> {
    let params = new HttpParams().set('page', String(page)).set('size', String(size));
    if (branchId) params = params.set('branchId', branchId);
    return this.http
      .get<InventoryPageResponse<InventoryCountSessionDto>>(`${this.baseUrl}/counts`, { params })
      .pipe(
        tap({
          next: (res) => {
            this.countSessions.set(res?.content ?? []);
            this.countSessionsTotal.set(res?.page?.totalElements ?? res?.totalElements ?? res?.content?.length ?? 0);
          },
        })
      );
  }

  getCountSessionById(id: string): Observable<InventoryCountSessionDto> {
    return this.http.get<InventoryCountSessionDto>(`${this.baseUrl}/counts/${id}`);
  }

  /** Ventas sin descontar. Sin `status` devuelve todas las pendientes. */
  getPendingDeductions(
    branchId: string,
    status: PendingDeductionStatus | null,
    page = 0,
    size = 10
  ): Observable<{ items: PendingDeductionDto[]; total: number }> {
    let params = new HttpParams().set('branchId', branchId).set('page', String(page)).set('size', String(size));
    if (status) params = params.set('status', status);
    return this.http
      .get<InventoryPageResponse<PendingDeductionDto>>(`${this.baseUrl}/pending-deductions`, { params })
      .pipe(map((res) => ({ items: res.content, total: res.page?.totalElements ?? res.totalElements ?? 0 })));
  }

  // --- Existencias, Kardex y Ajustes Tipificados ---

  loadStock(
    branchId?: string | null,
    filters?: { categoryId?: string | null; itemNature?: InventoryItemNature | ''; lowStockOnly?: boolean; consolidated?: boolean }
  ): Observable<StockBalanceDto[]> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (filters?.categoryId) params = params.set('categoryId', filters.categoryId);
    if (filters?.itemNature) params = params.set('itemNature', filters.itemNature);
    if (filters?.lowStockOnly) params = params.set('lowStockOnly', 'true');
    if (filters?.consolidated) params = params.set('consolidated', 'true');

    return this.http.get<StockBalanceDto[]>(`${this.baseUrl}/stock`, { params }).pipe(
      tap({
        next: (stock) => {
          this.stockList.set(stock ?? []);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al cargar las existencias de almacén'));
        },
      })
    );
  }

  loadKardex(
    branchId?: string | null,
    inventoryItemId?: string | null
  ): Observable<KardexMovementDto[]> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);
    if (inventoryItemId) params = params.set('inventoryItemId', inventoryItemId);

    return this.http.get<KardexMovementDto[]>(`${this.baseUrl}/kardex`, { params }).pipe(
      tap({
        next: (movements) => {
          this.kardexMovements.set(movements ?? []);
          this.isLoading.set(false);
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al cargar los movimientos del Kardex'));
        },
      })
    );
  }

  recordTypedAdjustment(
    request: StockAdjustmentTypedRequest,
    branchId?: string | null
  ): Observable<StockAdjustmentResponseDto> {
    this.isLoading.set(true);
    this.errorMessage.set(null);

    let params = new HttpParams();
    if (branchId) params = params.set('branchId', branchId);

    return this.http
      .post<StockAdjustmentResponseDto>(`${this.baseUrl}/adjustments`, request, { params })
      .pipe(
        tap({
          next: (res) => {
            this.successMessage.set(
              `Movimiento registrado en Kardex: ${res.itemName} (${res.quantityAdjusted} ${res.unit}). Nuevo stock: ${res.newBranchStock} ${res.unit}`
            );
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(this.extractErrorDetail(err, 'Error al registrar el movimiento en Kardex'));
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
    if (branchId) params = params.set('branchId', branchId);

    return this.http
      .post<StockBalanceDto>(`${this.baseUrl}/stock/adjust`, request, { params })
      .pipe(
        tap({
          next: (updated) => {
            this.stockList.update((list) =>
              list.map((item) => (item.inventoryItemId === updated.inventoryItemId ? updated : item))
            );
            this.successMessage.set(
              `Stock de ${updated.itemName} actualizado a ${updated.currentQuantity} ${updated.unit}`
            );
            this.isLoading.set(false);
          },
          error: (err) => {
            this.isLoading.set(false);
            this.errorMessage.set(this.extractErrorDetail(err, 'Error al procesar el ajuste de inventario'));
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
    if (branchId) params = params.set('branchId', branchId);

    return this.http.post<void>(`${this.baseUrl}/stock/initial`, request, { params }).pipe(
      tap({
        next: () => {
          this.isLoading.set(false);
          this.successMessage.set('Stock inicial registrado exitosamente');
        },
        error: (err) => {
          this.isLoading.set(false);
          this.errorMessage.set(this.extractErrorDetail(err, 'Error al registrar el stock inicial'));
        },
      })
    );
  }

  clearMessages(): void {
    this.errorMessage.set(null);
    this.successMessage.set(null);
  }

  private extractErrorDetail(err: { error?: { detail?: string; message?: string } }, fallback: string): string {
    return err?.error?.detail || err?.error?.message || fallback;
  }
}

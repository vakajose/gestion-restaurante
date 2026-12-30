import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, of, catchError } from 'rxjs';
import {
  AdjustQuotaRequest,
  BranchOverrideRequest,
  BranchServiceSessionDto,
  CategoryDto,
  CloneDailyMenuRequest,
  CloneDishRequest,
  ComboDto,
  ConfigureServiceSessionRequest,
  CreateCategoryRequest,
  CreateComboRequest,
  CreateDailyMenuRequest,
  CreateDishRequest,
  CreateModifierGroupRequest,
  DailyMenuDto,
  DishDto,
  DishPriceDto,
  DishRecipeDto,
  DishRecipeItemRequest,
  InstantiateShiftMenuRequest,
  InventoryStrategy,
  ModifierGroupDto,
  NextDishCodeResponse,
  ShiftMenuDto,
  ShiftMenuItemDto,
  SuggestedMenuResponse,
} from '../models/catalog.models';
import {
  ArchivedEntityDto,
  LifecycleAction,
  LifecycleEntityType,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
  LifecycleStatusUpdateRequest,
} from '../models/lifecycle.models';

@Injectable({
  providedIn: 'root',
})
export class CatalogService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/catalog';

  /**
   * Obtiene la lista completa de categorías del menú
   */
  getCategories(): Observable<CategoryDto[]> {
    return this.http.get<CategoryDto[]>(`${this.baseUrl}/categories`);
  }

  /**
   * Crea una nueva categoría de platos
   */
  createCategory(req: CreateCategoryRequest): Observable<CategoryDto> {
    return this.http.post<CategoryDto>(`${this.baseUrl}/categories`, req);
  }

  /**
   * Actualiza una categoría existente
   */
  updateCategory(categoryId: string, req: CreateCategoryRequest): Observable<CategoryDto> {
    return this.http.put<CategoryDto>(`${this.baseUrl}/categories/${categoryId}`, req);
  }

  /**
   * Elimina suavemente una categoría (opcionalmente reasignando o resolviendo dependencias)
   */
  deleteCategory(categoryId: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/categories/${categoryId}`,
      request ? { body: request } : undefined
    );
  }

  /**
   * Obtiene los platos con sus precios base o efectivos para la sucursal indicada
   */
  getDishes(branchId?: string, includeInactive = false): Observable<DishPriceDto[]> {
    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    if (includeInactive) {
      params = params.set('includeInactive', 'true');
    }
    return this.http.get<DishPriceDto[]>(`${this.baseUrl}/dishes`, { params });
  }

  /**
   * Registra un nuevo plato en el catálogo maestro
   */
  createDish(req: CreateDishRequest): Observable<DishDto> {
    return this.http.post<DishDto>(`${this.baseUrl}/dishes`, req);
  }

  /**
   * Obtiene el detalle de un plato maestro por ID
   */
  getDishById(dishId: string): Observable<DishDto> {
    return this.http.get<DishDto>(`${this.baseUrl}/dishes/${dishId}`);
  }

  /**
   * Actualiza un plato existente en el catálogo maestro
   */
  updateDish(dishId: string, req: CreateDishRequest): Observable<DishDto> {
    return this.http.put<DishDto>(`${this.baseUrl}/dishes/${dishId}`, req);
  }

  /**
   * Elimina suavemente un vendible/plato maestro con resolución opcional de dependencias
   */
  deleteDish(dishId: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/dishes/${dishId}`,
      request ? { body: request } : undefined
    );
  }

  /**
   * Actualiza la estrategia de descuento de inventario (ADR-0015) para un plato específico.
   */
  updateDishInventoryStrategy(
    dishId: string,
    inventoryStrategy: InventoryStrategy
  ): Observable<DishDto> {
    return this.http.patch<DishDto>(`${this.baseUrl}/dishes/${dishId}/inventory-strategy`, {
      inventoryStrategy,
    });
  }

  /**
   * Sugiere el siguiente código/SKU secuencial para una categoría dada
   */
  suggestNextDishCode(categoryId: string): Observable<NextDishCodeResponse> {
    const params = new HttpParams().set('categoryId', categoryId);
    return this.http.get<NextDishCodeResponse>(`${this.baseUrl}/dishes/next-code`, { params });
  }

  /**
   * Sube una imagen optimizada (Blob WebP) para un plato específico
   */
  uploadDishImage(dishId: string, imageBlob: Blob): Observable<DishDto> {
    const formData = new FormData();
    formData.append('file', imageBlob, `dish_${dishId}.webp`);
    return this.http.post<DishDto>(`${this.baseUrl}/dishes/${dishId}/image`, formData);
  }

  /**
   * Obtiene la receta técnica (BOM - Bill of Materials) de un plato
   */
  getDishRecipe(dishId: string): Observable<DishRecipeDto> {
    return this.http.get<DishRecipeDto>(`${this.baseUrl}/dishes/${dishId}/recipe`);
  }

  /**
   * Sobreescribe o actualiza la receta BOM completa de un plato
   */
  updateDishRecipe(dishId: string, items: DishRecipeItemRequest[]): Observable<DishRecipeDto> {
    return this.http.put<DishRecipeDto>(`${this.baseUrl}/dishes/${dishId}/recipe`, items);
  }

  /**
   * Configura o actualiza la sobreescritura de precio y disponibilidad por sucursal
   */
  setBranchOverride(dishId: string, req: BranchOverrideRequest): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/dishes/${dishId}/branch-override`, req);
  }

  /**
   * Clona un plato para crear una versión diferenciada con receta propia y trazabilidad (cloned_from_id)
   */
  cloneDish(dishId: string, req: CloneDishRequest): Observable<DishDto> {
    return this.http.post<DishDto>(`${this.baseUrl}/dishes/${dishId}/clone`, req);
  }

  /**
   * Obtiene los combos disponibles para la sucursal indicada
   */
  getCombos(branchId?: string | null, includeInactive = false): Observable<ComboDto[]> {
    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    if (includeInactive) {
      params = params.set('includeInactive', 'true');
    }
    return this.http.get<ComboDto[]>(`${this.baseUrl}/combos`, { params });
  }

  /**
   * Sugiere el siguiente código/SKU secuencial para un combo en la categoría indicada
   */
  suggestNextComboCode(categoryId: string): Observable<NextDishCodeResponse> {
    const params = new HttpParams().set('categoryId', categoryId);
    return this.http.get<NextDishCodeResponse>(`${this.baseUrl}/combos/next-code`, { params });
  }

  /**
   * Registra un nuevo combo gastronómico
   */
  createCombo(req: CreateComboRequest): Observable<ComboDto> {
    return this.http.post<ComboDto>(`${this.baseUrl}/combos`, req);
  }

  /**
   * Actualiza un combo existente
   */
  updateCombo(comboId: string, req: CreateComboRequest): Observable<ComboDto> {
    return this.http.put<ComboDto>(`${this.baseUrl}/combos/${comboId}`, req);
  }

  /**
   * Elimina suavemente un combo con resolución opcional de dependencias
   */
  deleteCombo(comboId: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/combos/${comboId}`,
      request ? { body: request } : undefined
    );
  }

  /**
   * Obtiene todos los grupos de modificadores
   */
  getModifierGroups(): Observable<ModifierGroupDto[]> {
    return this.http.get<ModifierGroupDto[]>(`${this.baseUrl}/modifier-groups`);
  }

  /**
   * Crea un nuevo grupo de modificadores con sus opciones
   */
  createModifierGroup(req: CreateModifierGroupRequest): Observable<ModifierGroupDto> {
    return this.http.post<ModifierGroupDto>(`${this.baseUrl}/modifier-groups`, req);
  }

  /**
   * Actualiza un grupo de modificadores existente
   */
  updateModifierGroup(groupId: string, req: CreateModifierGroupRequest): Observable<ModifierGroupDto> {
    return this.http.put<ModifierGroupDto>(`${this.baseUrl}/modifier-groups/${groupId}`, req);
  }

  /**
   * Elimina suavemente un grupo de modificadores con resolución opcional de dependencias
   */
  deleteModifierGroup(groupId: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/modifier-groups/${groupId}`,
      request ? { body: request } : undefined
    );
  }

  /**
   * Obtiene los grupos de modificadores asignados a un plato
   */
  getModifierGroupsForDish(dishId: string): Observable<ModifierGroupDto[]> {
    return this.http.get<ModifierGroupDto[]>(`${this.baseUrl}/dishes/${dishId}/modifier-groups`);
  }

  /**
   * Asocia grupos de modificadores a un plato (reemplazando la lista)
   */
  assignModifierGroupsToDish(dishId: string, groupIds: string[]): Observable<void> {
    return this.http.put<void>(`${this.baseUrl}/dishes/${dishId}/modifier-groups`, groupIds);
  }

  /**
   * Obtiene las plantillas o menús del día registrados
   */
  getDailyMenus(branchId?: string, templateOnly?: boolean): Observable<DailyMenuDto[]> {
    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    if (templateOnly !== undefined) {
      params = params.set('templateOnly', templateOnly.toString());
    }
    return this.http.get<DailyMenuDto[]>(`${this.baseUrl}/menus`, { params });
  }

  /**
   * Obtiene una plantilla de menú por ID
   */
  getDailyMenuById(id: string): Observable<DailyMenuDto> {
    return this.http.get<DailyMenuDto>(`${this.baseUrl}/menus/${id}`);
  }

  /**
   * Crea una nueva plantilla de Menú del Día
   */
  createDailyMenu(req: CreateDailyMenuRequest): Observable<DailyMenuDto> {
    return this.http.post<DailyMenuDto>(`${this.baseUrl}/menus`, req);
  }

  /**
   * Actualiza una plantilla de Menú del Día
   */
  updateDailyMenu(id: string, req: CreateDailyMenuRequest): Observable<DailyMenuDto> {
    return this.http.put<DailyMenuDto>(`${this.baseUrl}/menus/${id}`, req);
  }

  /**
   * Desactiva o elimina una plantilla de Menú del Día
   */
  deleteDailyMenu(id: string, request?: LifecycleExecutionRequest): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/menus/${id}`,
      request ? { body: request } : undefined
    );
  }

  /**
   * Clona una plantilla de Menú del Día
   */
  cloneDailyMenu(id: string, req?: CloneDailyMenuRequest): Observable<DailyMenuDto> {
    return this.http.post<DailyMenuDto>(`${this.baseUrl}/menus/${id}/clone`, req ?? {});
  }

  /**
   * Duplica un menú existente (copia limpia sin día por defecto)
   */
  duplicateDailyMenu(id: string, req?: CloneDailyMenuRequest): Observable<DailyMenuDto> {
    return this.http.post<DailyMenuDto>(`${this.baseUrl}/menus/${id}/duplicate`, req ?? {});
  }

  /**
   * Obtiene el menú sugerido para la fecha operativa actual de la sucursal
   */
  getSuggestedMenu(branchId?: string | null): Observable<SuggestedMenuResponse | null> {
    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    return this.http.get<SuggestedMenuResponse>(`${this.baseUrl}/menus/suggested`, { params }).pipe(
      catchError(() => of(null))
    );
  }

  /**
   * Obtiene la jornada operativa activa o configurada para la sucursal
   */
  getCurrentServiceSession(
    branchId?: string | null,
    propagateError = false
  ): Observable<BranchServiceSessionDto | null> {
    let params = new HttpParams();
    if (branchId) {
      params = params.set('branchId', branchId);
    }
    const req$ = this.http.get<BranchServiceSessionDto>(`${this.baseUrl}/service-sessions/current`, {
      params,
    });
    return propagateError ? req$ : req$.pipe(catchError(() => of(null)));
  }

  /**
   * Configura o actualiza la jornada operativa de servicio (Catálogo Completo o Lista de Ventas / Menú)
   */
  configureServiceSession(req: ConfigureServiceSessionRequest): Observable<BranchServiceSessionDto> {
    return this.http.post<BranchServiceSessionDto>(`${this.baseUrl}/service-sessions/configure`, req);
  }

  /**
   * Cierra la jornada operativa de servicio de la sucursal
   */
  closeServiceSession(sessionId: string): Observable<BranchServiceSessionDto> {
    return this.http.post<BranchServiceSessionDto>(`${this.baseUrl}/service-sessions/${sessionId}/close`, {});
  }

  /**
   * Instancia una plantilla de menú para un turno de caja específico
   */
  instantiateShiftMenu(shiftId: string, req: InstantiateShiftMenuRequest): Observable<ShiftMenuDto> {
    return this.http.post<ShiftMenuDto>(`${this.baseUrl}/shifts/${shiftId}/menu/instantiate`, req);
  }

  /**
   * Obtiene el menú activo asignado a un turno de caja con sus cupos reactivos
   */
  getShiftMenu(shiftId: string, propagateError = false): Observable<ShiftMenuDto | null> {
    const req$ = this.http.get<ShiftMenuDto>(`${this.baseUrl}/shifts/${shiftId}/menu`);
    return propagateError ? req$ : req$.pipe(catchError(() => of(null)));
  }

  /**
   * Ajusta manualmente el cupo disponible de un plato del turno (con auditoría)
   */
  adjustShiftQuota(shiftId: string, itemId: string, req: AdjustQuotaRequest): Observable<ShiftMenuItemDto> {
    return this.http.post<ShiftMenuItemDto>(`${this.baseUrl}/shifts/${shiftId}/menu-items/${itemId}/adjust-quota`, req);
  }

  /**
   * Evalúa el impacto previo (bloqueadores, dependencias estrictas/compatibles y avisos) antes de pausar o archivar
   */
  getLifecycleImpact(
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>,
    entityId: string,
    action: LifecycleAction
  ): Observable<LifecycleImpactDto> {
    const segment = this.getLifecycleResourceSegment(entityType);
    const params = new HttpParams().set('action', action);
    return this.http.get<LifecycleImpactDto>(`${this.baseUrl}/${segment}/${entityId}/lifecycle-impact`, {
      params,
    });
  }

  /**
   * Pausa o reactiva una entidad de catálogo, aplicando resolución a dependientes si corresponde
   */
  updateEntityStatus<T = unknown>(
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>,
    entityId: string,
    request: LifecycleStatusUpdateRequest
  ): Observable<T> {
    const segment = this.getLifecycleResourceSegment(entityType);
    return this.http.patch<T>(`${this.baseUrl}/${segment}/${entityId}/status`, request);
  }

  /**
   * Consulta el archivo de entidades eliminadas suavemente (Archivados)
   */
  getArchivedItems(
    type?: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'> | '',
    q?: string
  ): Observable<ArchivedEntityDto[]> {
    let params = new HttpParams();
    if (type) {
      params = params.set('type', type);
    }
    if (q?.trim()) {
      params = params.set('q', q.trim());
    }
    return this.http.get<ArchivedEntityDto[]>(`${this.baseUrl}/archived`, { params });
  }

  /**
   * Restaura una entidad archivada devolviéndola pausada (isActive = false)
   */
  restoreArchivedItem<T = unknown>(
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>,
    entityId: string
  ): Observable<T> {
    const segment = this.getLifecycleResourceSegment(entityType);
    return this.http.post<T>(`${this.baseUrl}/${segment}/${entityId}/restore`, {});
  }

  private getLifecycleResourceSegment(
    entityType: Exclude<LifecycleEntityType, 'INVENTORY_ITEM'>
  ): string {
    switch (entityType) {
      case 'DISH':
        return 'dishes';
      case 'COMBO':
        return 'combos';
      case 'CATEGORY':
        return 'categories';
      case 'MODIFIER_GROUP':
        return 'modifier-groups';
      case 'DAILY_MENU':
        return 'menus';
      default:
        throw new Error(`Tipo de entidad de catálogo no soportado: ${entityType}`);
    }
  }

  // --- Sincronización Bidireccional Inventario <-> Catálogo (TASK-1117) ---

  getUnlinkedInventory(): Observable<UnlinkedInventoryItemDto[]> {
    return this.http.get<UnlinkedInventoryItemDto[]>(`${this.baseUrl}/sync/unlinked-inventory`);
  }

  publishFromInventory(req: PublishFromInventoryRequest): Observable<SyncBatchResultDto> {
    return this.http.post<SyncBatchResultDto>(`${this.baseUrl}/sync/publish-from-inventory`, req);
  }

  getUnlinkedCatalog(): Observable<UnlinkedCatalogItemDto[]> {
    return this.http.get<UnlinkedCatalogItemDto[]>(`${this.baseUrl}/sync/unlinked-catalog`);
  }

  linkToInventory(req: LinkToInventoryRequest): Observable<SyncBatchResultDto> {
    return this.http.post<SyncBatchResultDto>(`${this.baseUrl}/sync/link-to-inventory`, req);
  }
}

export interface UnlinkedInventoryItemDto {
  inventoryItemId: string;
  code: string;
  name: string;
  unit: string;
  itemNature: string;
  baseUnitCost: number;
  currentStock: number;
}

export interface PublishFromInventoryRequest {
  branchId?: string | null;
  items: {
    inventoryItemId: string;
    categoryId?: string | null;
    salePrice: number;
  }[];
}

export interface UnlinkedCatalogItemDto {
  dishId: string;
  code: string;
  name: string;
  categoryId: string | null;
  basePrice: number;
}

export interface LinkToInventoryRequest {
  branchId?: string | null;
  items: {
    dishId: string;
    unit: string;
    initialStock: number;
    unitCost: number;
  }[];
}

export interface SyncBatchResultDto {
  created: number;
  skipped: number;
  errors: string[];
}

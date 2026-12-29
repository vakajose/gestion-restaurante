import { Injectable, inject } from '@angular/core';
import { APP_DATABASE } from './app-database.token';
import { InventoryDraftType, LocalInventoryDraftEntity } from '../db/app.database';

/**
 * Data Access Layer (DAL) para borradores locales persistentes de Inventario en IndexedDB (ADR-0003 / PB-100).
 * Aísla el almacenamiento por (tenantId, branchId, draftType) para no perder avances en cargas masivas,
 * recepciones de compra o sesiones de conteo físico.
 */
@Injectable({
  providedIn: 'root',
})
export class LocalInventoryDraftRepository {
  private readonly db = inject(APP_DATABASE);

  buildKey(tenantId: string, branchId: string, draftType: InventoryDraftType): string {
    return `${tenantId}:${branchId}:${draftType}`;
  }

  async saveDraft<T>(
    tenantId: string,
    branchId: string,
    draftType: InventoryDraftType,
    payload: T,
    rowCount: number
  ): Promise<LocalInventoryDraftEntity> {
    const entity: LocalInventoryDraftEntity = {
      id: this.buildKey(tenantId, branchId, draftType),
      tenantId,
      branchId,
      draftType,
      payloadJson: JSON.stringify(payload),
      rowCount,
      updatedAt: new Date().toISOString(),
    };
    await this.db.inventoryDrafts.put(entity);
    return entity;
  }

  async loadDraft<T>(
    tenantId: string,
    branchId: string,
    draftType: InventoryDraftType
  ): Promise<{ payload: T; rowCount: number; updatedAt: string } | null> {
    const entity = await this.db.inventoryDrafts.get(this.buildKey(tenantId, branchId, draftType));
    if (!entity || entity.tenantId !== tenantId || entity.branchId !== branchId) {
      return null;
    }
    try {
      return {
        payload: JSON.parse(entity.payloadJson) as T,
        rowCount: entity.rowCount,
        updatedAt: entity.updatedAt,
      };
    } catch {
      await this.clearDraft(tenantId, branchId, draftType);
      return null;
    }
  }

  async clearDraft(tenantId: string, branchId: string, draftType: InventoryDraftType): Promise<void> {
    await this.db.inventoryDrafts.delete(this.buildKey(tenantId, branchId, draftType));
  }
}

import { Injectable, inject } from '@angular/core';
import { APP_DATABASE } from './app-database.token';
import { AccessDecision, PendingAttendanceEntity } from '../models/gym.models';

/**
 * Data Access Layer (DAL) para la cola offline idempotente de marcaciones de asistencia
 * (Kiosco / Recepción) usando clientEventId en Dexie.js.
 */
@Injectable({
  providedIn: 'root',
})
export class LocalAttendanceRepository {
  private readonly db = inject(APP_DATABASE);

  /**
   * Encola una marcación offline evitando duplicados por clientEventId.
   */
  async enqueuePending(entry: Omit<PendingAttendanceEntity, 'localId'>): Promise<number> {
    const table = this.db?.pendingAttendanceLogs;
    if (!table) {
      return -1;
    }
    const existing = await table.where('clientEventId').equals(entry.clientEventId).first();
    if (existing?.localId != null) {
      return existing.localId;
    }
    return await table.add(entry as PendingAttendanceEntity);
  }

  /**
   * Lista las marcaciones pendientes de sincronización aisladas por tenant y opcionalmente por sucursal.
   */
  async getPending(tenantId: string, branchId?: string): Promise<PendingAttendanceEntity[]> {
    const table = this.db?.pendingAttendanceLogs;
    if (!table || !tenantId) {
      return [];
    }
    const rows = await table.where('syncStatus').equals('PENDING').toArray();
    return rows.filter((r) => r.tenantId === tenantId && (!branchId || r.branchId === branchId));
  }

  /**
   * Cuenta las marcaciones pendientes de sincronización para mostrar badge en UI.
   */
  async getPendingCount(tenantId: string, branchId?: string): Promise<number> {
    const items = await this.getPending(tenantId, branchId);
    return items.length;
  }

  /**
   * Actualiza el estado de sincronización y la decisión final del backend tras sync-offline.
   */
  async markStatus(
    localId: number,
    syncStatus: 'PENDING' | 'SYNCED' | 'FAILED',
    syncedDecision?: AccessDecision | null,
    lastError?: string | null
  ): Promise<number> {
    const table = this.db?.pendingAttendanceLogs;
    if (!table) {
      return 0;
    }
    return await table.update(localId, {
      syncStatus,
      syncedDecision: syncedDecision ?? null,
      lastError: lastError ?? null,
    });
  }

  async clearSynced(tenantId?: string): Promise<void> {
    const table = this.db?.pendingAttendanceLogs;
    if (!table) {
      return;
    }
    const rows = await table.where('syncStatus').equals('SYNCED').toArray();
    const keys = rows
      .filter((r) => !tenantId || r.tenantId === tenantId)
      .map((r) => r.localId)
      .filter((id): id is number => id != null);
    if (keys.length > 0) {
      await table.bulkDelete(keys);
    }
  }
}

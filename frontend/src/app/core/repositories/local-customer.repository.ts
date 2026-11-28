import { Injectable, inject } from '@angular/core';
import { APP_DATABASE } from './app-database.token';
import { CachedCustomerEntity, CustomerDirectoryItemDto } from '../models/gym.models';

/**
 * Data Access Layer (DAL) para la caché offline del directorio de clientes/socios
 * con aislamiento estricto por tenantId en Dexie.js.
 */
@Injectable({
  providedIn: 'root',
})
export class LocalCustomerRepository {
  private readonly db = inject(APP_DATABASE);

  /**
   * Reemplaza la caché local del directorio de clientes para el tenant indicado.
   */
  async saveDirectory(items: CustomerDirectoryItemDto[], tenantId: string): Promise<void> {
    const table = this.db?.cachedCustomers;
    if (!table || !tenantId) {
      return;
    }

    const existing = await table.where('tenantId').equals(tenantId).primaryKeys();
    if (existing.length > 0) {
      await table.bulkDelete(existing);
    }

    if (items.length === 0) {
      return;
    }

    const now = new Date().toISOString();
    const entities: CachedCustomerEntity[] = items.map((item) => ({
      ...item,
      tenantId,
      cachedAt: now,
    }));
    await table.bulkPut(entities);
  }

  /**
   * Inserta o actualiza un cliente individual en caché offline.
   */
  async upsertCustomer(item: CustomerDirectoryItemDto, tenantId: string): Promise<void> {
    const table = this.db?.cachedCustomers;
    if (!table || !tenantId) {
      return;
    }
    await table.put({
      ...item,
      tenantId,
      cachedAt: new Date().toISOString(),
    });
  }

  /**
   * Busca clientes/socios en caché offline por nombre o CI/NIT filtrados por tenant.
   */
  async searchCached(tenantId: string, query = ''): Promise<CachedCustomerEntity[]> {
    const table = this.db?.cachedCustomers;
    if (!table || !tenantId) {
      return [];
    }
    const scoped = await table.where('tenantId').equals(tenantId).toArray();
    const normalized = query.trim().toLowerCase();
    if (!normalized) {
      return scoped;
    }
    return scoped.filter(
      (c) =>
        c.fullName.toLowerCase().includes(normalized) ||
        (c.documentNumber ?? '').toLowerCase().includes(normalized)
    );
  }

  /**
   * Busca localmente por coincidencia exacta de CI/NIT para contingencia de check-in offline.
   */
  async findByDocumentNumber(tenantId: string, docNumber: string): Promise<CachedCustomerEntity | undefined> {
    const table = this.db?.cachedCustomers;
    if (!table || !tenantId || !docNumber.trim()) {
      return undefined;
    }
    const normalized = docNumber.trim().toLowerCase();
    const scoped = await table.where('tenantId').equals(tenantId).toArray();
    return scoped.find((c) => (c.documentNumber ?? '').trim().toLowerCase() === normalized);
  }

  async clear(tenantId?: string): Promise<void> {
    const table = this.db?.cachedCustomers;
    if (!table) {
      return;
    }
    if (tenantId) {
      const keys = await table.where('tenantId').equals(tenantId).primaryKeys();
      if (keys.length > 0) {
        await table.bulkDelete(keys);
      }
      return;
    }
    await table.clear();
  }
}

import { Injectable, signal } from '@angular/core';

export const MAX_POS_FAVORITES = 5;
export type FavoriteToggleResult = 'added' | 'removed' | 'limit_reached';
const STORAGE_PREFIX = 'tecton_pos_favorites';

@Injectable({
  providedIn: 'root',
})
export class PosFavoritesService {
  readonly favoriteIds = signal<string[]>([]);
  private currentKey: string | null = null;

  setContext(
    tenantId?: string | null,
    branchId?: string | null,
    userId?: string | null
  ): void {
    const cleanUser = (userId || '').trim();
    if (!cleanUser) {
      this.currentKey = null;
      this.favoriteIds.set([]);
      return;
    }

    const cleanTenant = (tenantId || 'default').trim();
    const cleanBranch = (branchId || 'default').trim();
    const nextKey = `${STORAGE_PREFIX}:${cleanTenant}:${cleanBranch}:${cleanUser}`;
    this.currentKey = nextKey;
    this.favoriteIds.set(this.readFromStorage(nextKey));
  }

  isFavorite(productId: string): boolean {
    return this.favoriteIds().includes(productId);
  }

  toggleFavorite(productId: string): FavoriteToggleResult {
    if (!productId) {
      return 'removed';
    }
    const current = this.favoriteIds();
    let updated: string[];
    let result: FavoriteToggleResult;
    if (current.includes(productId)) {
      updated = current.filter((id) => id !== productId);
      result = 'removed';
    } else if (current.length >= MAX_POS_FAVORITES) {
      return 'limit_reached';
    } else {
      updated = [...current, productId];
      result = 'added';
    }

    this.favoriteIds.set(updated);
    this.persistToStorage(updated);
    return result;
  }

  clearFavorites(): void {
    this.favoriteIds.set([]);
    this.persistToStorage([]);
  }

  private readFromStorage(key: string): string[] {
    if (typeof localStorage === 'undefined') {
      return [];
    }
    try {
      const raw = localStorage.getItem(key);
      if (!raw) {
        return [];
      }
      const parsed = JSON.parse(raw);
      if (!Array.isArray(parsed)) {
        return [];
      }
      return parsed
        .filter((id): id is string => typeof id === 'string' && id.trim().length > 0)
        .slice(0, MAX_POS_FAVORITES);
    } catch {
      return [];
    }
  }

  private persistToStorage(ids: string[]): void {
    if (!this.currentKey || typeof localStorage === 'undefined') {
      return;
    }
    try {
      localStorage.setItem(this.currentKey, JSON.stringify(ids));
    } catch {
      // Ignorar cuota de almacenamiento agotada
    }
  }
}

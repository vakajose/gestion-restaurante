import { Injectable, PLATFORM_ID, computed, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable, catchError, of, tap } from 'rxjs';
import { VerticalProfileDto } from '../models/company.models';

export const VERTICAL_PROFILE_STORAGE_KEY = 'tecton_vertical_profile';

export const DEFAULT_RESTAURANT_VERTICAL_PROFILE: VerticalProfileDto = {
  code: 'RESTAURANT',
  displayName: 'Restaurante y Gastronomía',
  description: 'Carta, menús del día, combos por categoría, recetas, modificadores y comandas.',
  enabled: true,
  comingSoon: false,
  capabilities: {
    hasRecipes: true,
    hasDailyMenus: true,
    hasModifiers: true,
    hasServiceModalities: true,
    hasKitchenComanda: true,
    hasDirectInventory: true,
    hasCustomers: true,
    hasSubscriptions: false,
    hasAccessControl: false,
  },
  labels: {
    sellableSingular: 'Plato',
    sellablePlural: 'Platos',
    catalogTitle: 'Catálogo y Carta',
    orderSlipLabel: 'Comanda',
    recipeLabel: 'Receta',
    ingredientPlural: 'Insumos',
    menuPlural: 'Menús del Día',
    branchManagementSection: 'Gestión del Restaurante',
  },
  defaultCancellationPolicy: 'KITCHEN_PREP_CHECK',
  availableTemplates: [],
};

@Injectable({
  providedIn: 'root',
})
export class VerticalProfileService {
  private readonly http = inject(HttpClient);
  private readonly platformId = inject(PLATFORM_ID);

  readonly profile = signal<VerticalProfileDto>(this.restoreFromStorage());
  readonly verticalCode = computed(() => this.profile().code);
  readonly capabilities = computed(() => this.profile().capabilities);
  readonly labels = computed(() => this.profile().labels);
  readonly defaultCancellationPolicy = computed(() => this.profile().defaultCancellationPolicy);

  loadProfile(): Observable<VerticalProfileDto> {
    const headers = new HttpHeaders({ 'X-Skip-Error-Toast': 'true' });
    return this.http.get<VerticalProfileDto>('/api/v1/company/vertical-profile', { headers }).pipe(
      tap((resolved) => {
        if (resolved && resolved.code) {
          this.profile.set(resolved);
          this.persistToStorage(resolved);
        }
      }),
      catchError(() => of(this.profile()))
    );
  }

  label(key: string, fallback: string): string {
    return this.labels()[key] || fallback;
  }

  clear(): void {
    this.profile.set(DEFAULT_RESTAURANT_VERTICAL_PROFILE);
    if (this.isBrowser()) {
      localStorage.removeItem(VERTICAL_PROFILE_STORAGE_KEY);
    }
  }

  private restoreFromStorage(): VerticalProfileDto {
    if (!this.isBrowser()) {
      return DEFAULT_RESTAURANT_VERTICAL_PROFILE;
    }
    const raw = localStorage.getItem(VERTICAL_PROFILE_STORAGE_KEY);
    if (!raw) {
      return DEFAULT_RESTAURANT_VERTICAL_PROFILE;
    }
    try {
      const parsed = JSON.parse(raw) as VerticalProfileDto;
      if (parsed && parsed.code && parsed.capabilities) {
        return parsed;
      }
    } catch {
      localStorage.removeItem(VERTICAL_PROFILE_STORAGE_KEY);
    }
    return DEFAULT_RESTAURANT_VERTICAL_PROFILE;
  }

  private persistToStorage(profile: VerticalProfileDto): void {
    if (this.isBrowser()) {
      localStorage.setItem(VERTICAL_PROFILE_STORAGE_KEY, JSON.stringify(profile));
    }
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId);
  }
}

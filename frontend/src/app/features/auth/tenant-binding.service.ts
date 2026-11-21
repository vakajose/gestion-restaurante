import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Observable } from 'rxjs';

export const BOUND_TENANT_STORAGE_KEY = 'tecton_bound_tenant';

export interface BoundTenantInfo {
  slug: string;
  commercialName: string;
  logoUrl?: string | null;
}

export interface PublicTenantMetadata {
  slug: string;
  commercialName: string;
  logoUrl?: string | null;
  active: boolean;
}

export interface BeforeInstallPromptEvent extends Event {
  readonly platforms: string[];
  readonly userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
  prompt(): Promise<void>;
}

@Injectable({
  providedIn: 'root',
})
export class TenantBindingService {
  private readonly http = inject(HttpClient, { optional: true });
  private readonly deferredInstallPrompt = signal<BeforeInstallPromptEvent | null>(null);
  readonly canInstallPwa = computed(() => !!this.deferredInstallPrompt());

  constructor() {
    if (typeof window !== 'undefined') {
      window.addEventListener('beforeinstallprompt', (event: Event) => {
        event.preventDefault();
        this.deferredInstallPrompt.set(event as BeforeInstallPromptEvent);
      });
      window.addEventListener('appinstalled', () => {
        this.deferredInstallPrompt.set(null);
      });
    }
  }

  fetchPublicTenant(slug: string): Observable<PublicTenantMetadata> {
    if (!this.http) {
      throw new Error('HttpClient no está disponible para consultar el tenant.');
    }
    const encodedSlug = encodeURIComponent(slug.trim());
    const headers = new HttpHeaders({ 'X-Skip-Error-Toast': 'true' });
    return this.http.get<PublicTenantMetadata>(`/api/v1/public/tenants/${encodedSlug}`, { headers });
  }

  getBoundTenant(): BoundTenantInfo | null {
    if (typeof localStorage === 'undefined') {
      return null;
    }
    const raw = localStorage.getItem(BOUND_TENANT_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    try {
      const parsed = JSON.parse(raw) as Partial<BoundTenantInfo>;
      if (parsed && typeof parsed.slug === 'string' && parsed.slug.trim().length > 0) {
        return {
          slug: parsed.slug.trim(),
          commercialName:
            typeof parsed.commercialName === 'string' && parsed.commercialName.trim().length > 0
              ? parsed.commercialName.trim()
              : parsed.slug.trim(),
          logoUrl: typeof parsed.logoUrl === 'string' && parsed.logoUrl.trim().length > 0 ? parsed.logoUrl.trim() : null,
        };
      }
      localStorage.removeItem(BOUND_TENANT_STORAGE_KEY);
      return null;
    } catch {
      localStorage.removeItem(BOUND_TENANT_STORAGE_KEY);
      return null;
    }
  }

  saveBoundTenant(tenant: BoundTenantInfo): BoundTenantInfo {
    const normalized: BoundTenantInfo = {
      slug: tenant.slug.trim(),
      commercialName: tenant.commercialName.trim() || tenant.slug.trim(),
      logoUrl: tenant.logoUrl && tenant.logoUrl.trim().length > 0 ? tenant.logoUrl.trim() : null,
    };
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(BOUND_TENANT_STORAGE_KEY, JSON.stringify(normalized));
    }
    return normalized;
  }

  clearBoundTenant(): void {
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(BOUND_TENANT_STORAGE_KEY);
    }
  }

  buildDirectAccessUrl(slug: string): string {
    const cleanSlug = encodeURIComponent(slug.trim());
    const origin =
      typeof window !== 'undefined' && window.location?.origin
        ? window.location.origin
        : '';
    return `${origin}/t/${cleanSlug}`;
  }

  async promptInstallPwa(): Promise<boolean> {
    const deferred = this.deferredInstallPrompt();
    if (!deferred) {
      return false;
    }
    await deferred.prompt();
    const choice = await deferred.userChoice;
    this.deferredInstallPrompt.set(null);
    return choice.outcome === 'accepted';
  }
}

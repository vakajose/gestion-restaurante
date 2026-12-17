import { Component, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import {
  AppSearchResult,
  NavigationRegistryService,
} from '../../core/services/navigation-registry.service';
import { TenantBindingService } from '../auth/tenant-binding.service';
import { IconComponent } from '../../shared/components/ui';

@Component({
  selector: 'app-apps-launcher',
  standalone: true,
  imports: [CommonModule, RouterLink, IconComponent],
  templateUrl: './apps-launcher.component.html',
})
export class AppsLauncherComponent {
  readonly authService = inject(AuthService);
  readonly navigationRegistry = inject(NavigationRegistryService);
  private readonly tenantBindingService = inject(TenantBindingService, { optional: true });

  readonly searchQuery = signal<string>('');
  readonly isCustomizeMode = signal<boolean>(false);

  readonly displayFirstName = computed<string>(() => {
    const user = this.authService.currentUser();
    const raw = user?.fullName?.trim() || user?.username?.trim() || 'Usuario';
    return raw.split(/\s+/)[0] || raw;
  });

  readonly tenantDisplayName = computed<string | null>(() => {
    const bound = this.tenantBindingService?.getBoundTenant()?.commercialName?.trim();
    if (bound && bound.length > 0) {
      return bound;
    }
    const slug = this.authService.currentUser()?.tenantSlug?.trim();
    return slug && slug.length > 0 ? slug : null;
  });

  readonly searchResults = computed<AppSearchResult[]>(() =>
    this.navigationRegistry.searchAppsAndTabs(this.searchQuery())
  );

  readonly isSearching = computed<boolean>(() => this.searchQuery().trim().length > 0);

  onSearchInput(event: Event): void {
    const target = event.target as HTMLInputElement | null;
    this.searchQuery.set(target?.value ?? '');
  }

  clearSearch(): void {
    this.searchQuery.set('');
  }

  toggleCustomizeMode(): void {
    this.isCustomizeMode.update((v) => !v);
  }

  onTogglePin(appId: string, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.navigationRegistry.togglePin(appId);
  }

  resetPins(): void {
    this.navigationRegistry.resetPinsToDefault();
  }

  cardClasses(appId: string): string {
    const pinned = this.navigationRegistry.isPinned(appId);
    const base =
      'group relative rounded-2xl border p-4 flex flex-col justify-between gap-3 hover:border-primary hover:shadow-md transition-all';
    const state = pinned
      ? 'bg-primary/[0.04] dark:bg-primary/15 border-primary/50 ring-1 ring-primary/20 shadow-xs'
      : 'bg-surface dark:bg-darkcard border-border dark:border-darkborder';
    const customize = this.isCustomizeMode() ? 'ring-2 ring-primary/25' : '';
    return `${base} ${state} ${customize}`.trim();
  }

  pinBtnClasses(appId: string): string {
    const pinned = this.navigationRegistry.isPinned(appId);
    const base =
      'w-8 h-8 rounded-xl border flex items-center justify-center transition-all cursor-pointer shrink-0';
    return pinned
      ? `${base} bg-primary text-white border-primary shadow-sm hover:bg-primary/90`
      : `${base} bg-canvas dark:bg-darkborder/40 text-bodytext border-border dark:border-darkborder hover:text-primary hover:border-primary/40`;
  }
}

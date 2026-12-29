import { DestroyRef, Injectable, computed, signal } from '@angular/core';
import {
  ModuleContextExtension,
  ModuleContextTab,
} from '../../shared/components/ui/module-context-chips/module-context-chips.component';

export type TopbarDensityTier = 'none' | 'moderate' | 'dense' | 'ultra';

export interface TopbarContextConfig {
  items: ModuleContextTab[];
  activeKey: string;
  ariaLabel: string;
  activeExtension: ModuleContextExtension | null;
  onTabChange: (key: string) => void;
  onExitExtension: () => void;
}

/**
 * Servicio reactivo para proyectar la navegación contextual de pestañas de cada
 * aplicación al centro del Topbar global (Design System v3.2).
 *
 * Si AppComponent está montado (`hasHostOutlet() === true`), las pestañas se
 * renderizan en el Topbar y el componente hijo omite su render inline; en tests
 * aislados sin AppComponent (`hasHostOutlet() === false`), las pestañas caen
 * automáticamente a render inline sin requerir mocks.
 */
@Injectable({ providedIn: 'root' })
export class TopbarContextService {
  private readonly hostCount = signal(0);
  private readonly ownerId = signal<symbol | null>(null);
  private readonly currentConfig = signal<TopbarContextConfig | null>(null);

  readonly hasHostOutlet = computed<boolean>(() => this.hostCount() > 0);
  readonly config = computed<TopbarContextConfig | null>(() => this.currentConfig());

  readonly hasContext = computed<boolean>(() => {
    const cfg = this.currentConfig();
    return !!cfg && (cfg.items.length > 0 || !!cfg.activeExtension);
  });

  readonly tabCount = computed<number>(() => {
    const cfg = this.currentConfig();
    if (!cfg) {
      return 0;
    }
    if (cfg.activeExtension) {
      return 2;
    }
    return cfg.items.length;
  });

  readonly densityTier = computed<TopbarDensityTier>(() => {
    const count = this.tabCount();
    if (count === 0) {
      return 'none';
    }
    if (count <= 3) {
      return 'moderate';
    }
    if (count <= 5) {
      return 'dense';
    }
    return 'ultra';
  });

  registerHost(destroyRef: DestroyRef): void {
    this.hostCount.update((c) => c + 1);
    destroyRef.onDestroy(() => {
      this.hostCount.update((c) => Math.max(0, c - 1));
    });
  }

  register(owner: symbol, config: TopbarContextConfig): void {
    this.ownerId.set(owner);
    this.currentConfig.set(config);
  }

  unregister(owner: symbol): void {
    if (this.ownerId() === owner) {
      this.ownerId.set(null);
      this.currentConfig.set(null);
    }
  }
}

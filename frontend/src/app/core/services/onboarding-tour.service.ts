import { Injectable, PLATFORM_ID, computed, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { GuidedSpotlightService } from './guided-spotlight.service';
import { VerticalProfileService } from './vertical-profile.service';

export const ONBOARDING_TOUR_COMPLETED_KEY = 'onboarding_tour_completed';
export const ONBOARDING_TOUR_STEPS_KEY = 'onboarding_tour_completed_steps';

export interface OnboardingGuideProgressDto {
  completedSteps: string[];
  dismissed: boolean;
  updatedAt?: string | null;
}

export interface TourMilestone {
  id: string;
  index: number;
  stepNumber: number;
  title: string;
  subtitle: string;
  description: string;
  icon: string;
  route: string;
  queryParams?: Record<string, string>;
  actionLabel: string;
  highlightTip: string;
  tourTargetSelector: string;
  fallbackSelector?: string;
}

@Injectable({
  providedIn: 'root',
})
export class OnboardingTourService {
  private readonly router = inject(Router);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly http = inject(HttpClient, { optional: true });
  private readonly authService = inject(AuthService, { optional: true });
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  private readonly spotlightService = inject(GuidedSpotlightService);

  private readonly milestonesSignal = computed<TourMilestone[]>(() => {
    const labels = this.verticalProfileService?.profile().labels ?? {};
    const orderSlipLabel = labels['orderSlipLabel'] || 'Comanda';
    const sellablePlural = labels['sellablePlural'] || 'Platos';
    const ingredientPlural = labels['ingredientPlural'] || 'Insumos';
    const isDefaultRestaurant = sellablePlural === 'Platos';

    return [
      {
        id: 'open-shift',
        index: 0,
        stepNumber: 1,
        title: 'Hito 1: Apertura de Caja en POS',
        subtitle: 'Punto de Venta (/pos)',
        description:
          'Para comenzar tu jornada operativa, abre tu primer turno de caja ingresando el monto inicial en efectivo y selecciona tus ítems en el terminal POS.',
        icon: '🔓',
        route: '/pos',
        actionLabel: 'Ir al Punto de Venta',
        highlightTip: 'Consejo: Toda venta queda asociada al turno de caja activo de tu sucursal.',
        tourTargetSelector: '[data-tour="pos-shift-action"]',
        fallbackSelector: '[data-testid="welcome-open-shift-btn"], [data-testid="pos-topbar-modality-selector"]',
      },
      {
        id: 'first-sale',
        index: 1,
        stepNumber: 2,
        title: isDefaultRestaurant
          ? 'Hito 2: Cobro de tu Primer Plato Demo'
          : `Hito 2: Cobro de tu Primer ${labels['sellableSingular'] || 'Ítem'} Demo`,
        subtitle: `Emisión de ${orderSlipLabel} Rápida (/pos)`,
        description:
          'Hemos precargado 3 elementos de demostración listos para usar. Agrégalos al carrito, elige el método de pago (Efectivo, QR o Tarjeta) y registra tu primera venta en segundos.',
        icon: '💳',
        route: '/pos',
        actionLabel: 'Probar Cobro en POS',
        highlightTip: 'Consejo: El POS funciona incluso sin internet gracias a su motor Offline-First.',
        tourTargetSelector: '[data-tour="pos-cart-pay"]',
        fallbackSelector: '[data-testid="mobile-sheet-checkout-btn"], [data-testid="pos-topbar-modality-selector"]',
      },
      {
        id: 'check-kardex',
        index: 2,
        stepNumber: 3,
        title: 'Hito 3: Validación Automática en Kardex',
        subtitle: `Inventario e ${ingredientPlural} (/inventory)`,
        description:
          `Cada vez que cobras en el POS, el Kardex descuenta automáticamente las existencias de cada ${labels['ingredientSingular']?.toLowerCase() || 'ingrediente'} o unidad de stock en tiempo real.`,
        icon: '📦',
        route: '/inventory',
        queryParams: { tab: 'kardex' },
        actionLabel: 'Ver Kardex e Inventario',
        highlightTip: 'Consejo: Revisa los movimientos de salida automática tras realizar tu venta de prueba.',
        tourTargetSelector: '[data-tour="inventory-kardex"]',
        fallbackSelector: '[data-testid="create-inventory-item-btn"]',
      },
      {
        id: 'customize-catalog',
        index: 3,
        stepNumber: 4,
        title: 'Hito 4: Subida y Gestión de tu Catálogo',
        subtitle: `Catálogo y ${sellablePlural} (/catalog)`,
        description:
          'Cuando estés listo para personalizar tu catálogo definitivo, administra tus categorías, precios y productos o elimina los ítems de prueba con un clic.',
        icon: '🍽️',
        route: '/catalog',
        actionLabel: 'Explorar Catálogo',
        highlightTip: 'Consejo: Puedes ajustar precios por sucursal y definir el costo de cada producto.',
        tourTargetSelector: '[data-tour="catalog-section"]',
        fallbackSelector: '[data-testid="create-dish-btn"]',
      },
    ];
  });

  get milestones(): TourMilestone[] {
    return this.milestonesSignal();
  }

  readonly isTourActive = signal<boolean>(false);
  readonly currentStepIndex = signal<number>(0);
  readonly isCompleted = signal<boolean>(false);
  readonly completedStepIds = signal<string[]>([]);
  readonly isSpotlightActive = this.spotlightService.isActive;

  readonly currentMilestone = computed<TourMilestone>(
    () => this.milestonesSignal()[this.currentStepIndex()] ?? this.milestonesSignal()[0]
  );

  readonly totalSteps = computed<number>(() => this.milestonesSignal().length);

  readonly progressPercentage = computed<number>(() =>
    Math.round(((this.currentStepIndex() + 1) / this.totalSteps()) * 100)
  );

  readonly checklistProgressPercentage = computed<number>(() => {
    const ids = new Set(this.completedStepIds());
    const milestoneDone = this.milestonesSignal().filter((m) => ids.has(m.id)).length;
    return Math.round((milestoneDone / this.totalSteps()) * 100);
  });

  constructor() {
    this.restoreState();
  }

  startTour(): void {
    this.currentStepIndex.set(0);
    this.isTourActive.set(true);
    this.loadRemoteProgress();
  }

  nextStep(): void {
    const nextIdx = this.currentStepIndex() + 1;
    if (nextIdx < this.milestonesSignal().length) {
      this.currentStepIndex.set(nextIdx);
    } else {
      this.completeTour();
    }
  }

  prevStep(): void {
    const prevIdx = this.currentStepIndex() - 1;
    if (prevIdx >= 0) {
      this.currentStepIndex.set(prevIdx);
    }
  }

  skipTour(): void {
    this.spotlightService.stop();
    this.isTourActive.set(false);
    this.markCompleted(true);
    this.persistRemoteProgress();
  }

  completeTour(): void {
    this.spotlightService.stop();
    this.isTourActive.set(false);
    const allIds = ['access-link', ...this.milestonesSignal().map((m) => m.id)];
    this.setCompletedSteps(allIds, false);
    this.markCompleted(true);
    this.persistRemoteProgress();
  }

  resetAndRestartTour(): void {
    this.spotlightService.stop();
    this.markCompleted(false);
    this.currentStepIndex.set(0);
    this.isTourActive.set(true);
    this.persistRemoteProgress(false);
    this.loadRemoteProgress();
  }

  navigateToCurrentMilestoneRoute(): void {
    const milestone = this.currentMilestone();
    if (milestone?.route) {
      this.router.navigate([milestone.route]);
    }
  }

  navigateToMilestone(milestone: TourMilestone): void {
    this.currentStepIndex.set(milestone.index);
    if (milestone.queryParams) {
      this.router.navigate([milestone.route], { queryParams: milestone.queryParams });
    } else {
      this.router.navigate([milestone.route]);
    }
  }

  async launchMilestoneSpotlight(milestone: TourMilestone): Promise<boolean> {
    this.currentStepIndex.set(milestone.index);
    if (milestone.queryParams) {
      await this.router.navigate([milestone.route], { queryParams: milestone.queryParams });
    } else {
      await this.router.navigate([milestone.route]);
    }

    return this.spotlightService.highlightTarget({
      selector: milestone.tourTargetSelector,
      fallbackSelector: milestone.fallbackSelector,
      title: milestone.title,
      description: milestone.description,
    });
  }

  stopSpotlight(): void {
    this.spotlightService.stop();
  }

  isStepCompleted(stepId: string): boolean {
    return this.completedStepIds().includes(stepId);
  }

  toggleStepCompleted(stepId: string): void {
    const current = new Set(this.completedStepIds());
    if (current.has(stepId)) {
      current.delete(stepId);
    } else {
      current.add(stepId);
    }
    this.setCompletedSteps(Array.from(current), true);
  }

  markStepCompleted(stepId: string): void {
    const current = new Set(this.completedStepIds());
    if (current.has(stepId)) {
      return;
    }
    current.add(stepId);
    this.setCompletedSteps(Array.from(current), true);
  }

  private isSessionAuthenticated(): boolean {
    if (!this.authService) {
      return false;
    }
    const maybeFn = this.authService.isAuthenticated as unknown;
    return typeof maybeFn === 'function' ? Boolean((maybeFn as () => unknown)()) : Boolean(maybeFn);
  }

  loadRemoteProgress(): void {
    if (!this.http || !this.isSessionAuthenticated()) {
      return;
    }
    const headers = new HttpHeaders({ 'X-Skip-Error-Toast': 'true' });
    this.http.get<OnboardingGuideProgressDto>('/api/v1/company/onboarding-guide', { headers }).subscribe({
      next: (dto) => {
        if (dto?.completedSteps && Array.isArray(dto.completedSteps)) {
          this.setCompletedSteps(dto.completedSteps, false);
        }
        if (typeof dto?.dismissed === 'boolean' && dto.dismissed && !this.isTourActive()) {
          this.markCompleted(true);
        }
      },
      error: () => {
        // Offline-first fallback: se conserva estado localStorage
      },
    });
  }

  private persistRemoteProgress(includeCompletedSteps = true): void {
    if (!this.http || !this.isSessionAuthenticated()) {
      return;
    }
    const headers = new HttpHeaders({ 'X-Skip-Error-Toast': 'true' });
    const payload = includeCompletedSteps
      ? {
          completedSteps: this.completedStepIds(),
          dismissed: this.isCompleted(),
        }
      : {
          dismissed: this.isCompleted(),
        };
    this.http
      .put<OnboardingGuideProgressDto>(
        '/api/v1/company/onboarding-guide',
        payload,
        { headers }
      )
      .subscribe({
        error: () => {
          // Offline-first: progreso se preserva localmente
        },
      });
  }

  private setCompletedSteps(steps: string[], syncRemote: boolean): void {
    const normalized = Array.from(
      new Set(steps.map((s) => s.trim()).filter((s) => s.length > 0))
    ).slice(0, 20);
    this.completedStepIds.set(normalized);
    if (this.isBrowser()) {
      localStorage.setItem(ONBOARDING_TOUR_STEPS_KEY, JSON.stringify(normalized));
    }
    if (syncRemote) {
      this.persistRemoteProgress();
    }
  }

  private restoreState(): void {
    if (!this.isBrowser()) {
      return;
    }
    const saved = localStorage.getItem(ONBOARDING_TOUR_COMPLETED_KEY);
    this.isCompleted.set(saved === 'true');

    const rawSteps = localStorage.getItem(ONBOARDING_TOUR_STEPS_KEY);
    if (rawSteps) {
      try {
        const parsed = JSON.parse(rawSteps);
        if (Array.isArray(parsed)) {
          this.completedStepIds.set(
            parsed.filter((item): item is string => typeof item === 'string')
          );
        }
      } catch {
        localStorage.removeItem(ONBOARDING_TOUR_STEPS_KEY);
      }
    }
  }

  private markCompleted(completed: boolean): void {
    this.isCompleted.set(completed);
    if (this.isBrowser()) {
      localStorage.setItem(ONBOARDING_TOUR_COMPLETED_KEY, completed ? 'true' : 'false');
    }
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId) && typeof window !== 'undefined';
  }
}

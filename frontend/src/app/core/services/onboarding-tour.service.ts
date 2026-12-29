import { Injectable, PLATFORM_ID, computed, effect, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { GuidedSpotlightService } from './guided-spotlight.service';
import { VerticalProfileService } from './vertical-profile.service';
import { RightSidebarService } from './right-sidebar.service';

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
  private readonly rightSidebarService = inject(RightSidebarService, { optional: true });

  private readonly milestonesSignal = computed<TourMilestone[]>(() => {
    const verticalCode = this.verticalProfileService?.verticalCode();
    const labels = this.verticalProfileService?.profile().labels ?? {};

    if (verticalCode === 'GYM') {
      return [
        {
          id: 'gym-services-plans',
          index: 0,
          stepNumber: 1,
          title: 'Hito 1: Servicios POS y Planes (/subscriptions/plans)',
          subtitle: 'Enlaza ítems SERVICE del catálogo con Planes de Membresía',
          description:
            'Configura tus planes por duración o sesiones en Planes (/subscriptions/plans) y enlázalos con tus productos SERVICE en Catálogo (/catalog). Cada venta asociada a un socio activará su vigencia al instante.',
          icon: '🏋️',
          route: '/subscriptions/plans',
          actionLabel: 'Ir a Planes',
          highlightTip: 'Consejo: Activa el disparador Alta de Nuevo Socio si deseas ofrecer 1 día de prueba.',
          tourTargetSelector: '[data-testid="nav-gym-plans"]',
          fallbackSelector: '[data-testid="new-plan-btn"]',
        },
        {
          id: 'gym-members-qr',
          index: 1,
          stepNumber: 2,
          title: 'Hito 2: Registro de Clientes y Pase QR (/customers)',
          subtitle: 'Directorio unificado con foto, CI y credencial digital',
          description:
            'Registra a tus socios en Clientes (/customers) con su CI y contacto de emergencia. El sistema emite automáticamente un pase QR digital descargable en PNG.',
          icon: '🪪',
          route: '/customers',
          actionLabel: 'Ir a Clientes',
          highlightTip: 'Consejo: Enlaza el socio al cobrar en POS para que su membresía quede vinculada.',
          tourTargetSelector: '[data-testid="nav-customers"]',
          fallbackSelector: '[data-testid="new-member-btn"]',
        },
        {
          id: 'gym-pos-shift',
          index: 2,
          stepNumber: 3,
          title: 'Hito 3: Turno de Caja y Cobro en POS (/pos)',
          subtitle: 'Vende membresías y suplementos desde el mostrador',
          description:
            'Abre tu turno de caja y selecciona un socio al cobrar en POS. Sus planes de duración o sesiones se activarán automáticamente al confirmar el pago.',
          icon: '💳',
          route: '/pos',
          actionLabel: 'Ir al POS',
          highlightTip: 'Consejo: Usa "Vincular Socio" en el panel derecho antes de cerrar el cobro.',
          tourTargetSelector: '[data-tour="pos-shift-action"]',
          fallbackSelector: '[data-tour="pos-cart-pay"]',
        },
        {
          id: 'gym-reception-kiosk',
          index: 3,
          stepNumber: 4,
          title: 'Hito 4: Recepción en Vivo y Kiosco (/subscriptions/reception)',
          subtitle: 'Check-in CI/QR, freeze y panel en tiempo real',
          description:
            'Valida asistencias desde Recepción o en el terminal autónomo Kiosco (/subscriptions/kiosk), supervisando ingresos al instante en la barra lateral En Vivo.',
          icon: '📲',
          route: '/subscriptions/reception',
          actionLabel: 'Ir a Recepción',
          highlightTip: 'Consejo: Si cae la red, Recepción y Kiosco encolan el check-in en Dexie offline.',
          tourTargetSelector: '[data-testid="nav-gym-reception"]',
          fallbackSelector: '[data-testid="reception-checkin-btn"]',
        },
        {
          id: 'branches-profile-wiki',
          index: 4,
          stepNumber: 5,
          title: 'Hito 5: Sucursales y Wiki de Gimnasio (/help/wiki)',
          subtitle: 'Manuales paso a paso y diagramas operativos',
          description:
            'Revisa los manuales operativos ilustrados de Planes, Socios QR, Recepción y Kiosco directamente en el Centro de Ayuda (/help/wiki).',
          icon: '📘',
          route: '/help/wiki',
          actionLabel: 'Abrir Wiki',
          highlightTip: 'Consejo: Puedes volver a abrir esta guía desde el botón superior.',
          tourTargetSelector: '[data-testid="tour-open-wiki-btn"]',
          fallbackSelector: '[data-testid="nav-help-wiki"]',
        },
      ];
    }

    const orderSlipLabel = labels['orderSlipLabel'] || 'Ticket de Venta';
    const sellablePlural = labels['sellablePlural'] || 'Productos / Servicios';
    const ingredientPlural = labels['ingredientPlural'] || 'Artículos de Inventario';

    return [
      {
        id: 'customize-catalog',
        index: 0,
        stepNumber: 1,
        title: `Hito 1: Catálogo (${sellablePlural} y Categorías)`,
        subtitle: `Categoría General y ${sellablePlural} (/catalog)`,
        description:
          `Sin categorías ni ${sellablePlural.toLowerCase()} el sistema no puede operar. Ya incluimos la categoría "General"; crea al menos una categoría adicional si deseas y registra tu primer ${labels['sellableSingular']?.toLowerCase() || 'ítem'}. Funciones avanzadas (Combos, Complementos y Reglas de Precios) están detalladas en la Wiki.`,
        icon: '🍽️',
        route: '/catalog',
        actionLabel: 'Ir al Catálogo',
        highlightTip:
          'Consejo: Empieza con 1 categoría y 1 ítem; consulta la Wiki cuando necesites Combos o Reglas.',
        tourTargetSelector: '[data-tour="catalog-section"]',
        fallbackSelector: '[data-testid="create-dish-btn"]',
      },
      {
        id: 'configure-daily-menu',
        index: 1,
        stepNumber: 2,
        title: 'Hito 2: Listas de Venta y Jornada',
        subtitle: 'Lista / Menú vs Catálogo Completo (/catalog?tab=menus)',
        description:
          'Una Lista de Ventas (o Menú) limita qué ítems y cupos se ofrecen en la jornada; si no configuras una específica, se usará Catálogo Completo con todo tu catálogo activo. Abre y consolida cada Jornada en Finanzas → Jornadas.',
        icon: '📋',
        route: '/catalog',
        queryParams: { tab: 'menus' },
        actionLabel: 'Explorar Listas / Menús',
        highlightTip:
          'Consejo: Asigna días predeterminados a tus listas o ábrelas manualmente en Finanzas → Jornadas.',
        tourTargetSelector: '[data-testid="btn-create-menu"]',
        fallbackSelector: '[data-testid="goto-finance-sessions-link"], [data-tour="catalog-section"]',
      },
      {
        id: 'open-shift',
        index: 2,
        stepNumber: 3,
        title: 'Hito 3: Apertura de Caja, Primer Cobro y Control',
        subtitle: `POS (/pos) y Control de Caja (/cash-control)`,
        description:
          `Abre tu turno ingresando el efectivo inicial y realiza tu primer cobro demo generando una ${orderSlipLabel.toLowerCase()}. En "Control de Caja" (/cash-control) supervisas el arqueo en vivo, gastos de gaveta y anulaciones.`,
        icon: '💳',
        route: '/pos',
        actionLabel: 'Ir al Punto de Venta',
        highlightTip:
          'Consejo: El POS funciona incluso sin internet gracias al motor Offline-First.',
        tourTargetSelector: '[data-tour="pos-shift-action"]',
        fallbackSelector: '[data-tour="pos-cart-pay"], [data-testid="desktop-open-shift-btn"]',
      },
      {
        id: 'check-kardex',
        index: 3,
        stepNumber: 4,
        title: `Hito 4: Inventario, ${ingredientPlural} y Kardex`,
        subtitle: `Control de Stock Opcional y Costos (/inventory)`,
        description:
          `El Kardex es opcional para empezar: puedes vender ítems sin descuento por composición, o vincular artículos de ${ingredientPlural.toLowerCase()} para descontar stock automáticamente en cada venta y controlar costos reales y mermas.`,
        icon: '📦',
        route: '/inventory',
        queryParams: { tab: 'kardex' },
        actionLabel: 'Ver Kardex e Inventario',
        highlightTip:
          'Consejo: Activa el inventario cuando quieras calcular rentabilidad neta y alertas de stock bajo.',
        tourTargetSelector: '[data-tour="inventory-kardex"]',
        fallbackSelector: '[data-testid="create-inventory-item-btn"]',
      },
      {
        id: 'branches-profile-wiki',
        index: 4,
        stepNumber: 5,
        title: 'Hito 5: Sucursales, Perfil y Wiki Operativa',
        subtitle: 'Multisucursal, Seguridad y Ayuda (/help/wiki)',
        description:
          'Desde "Sucursales" administras sedes y zonas horarias, en "Mi Perfil" cambias tu contraseña o PIN supervisor, y en la Wiki encuentras manuales completos de Combos, Reglas y Reportes.',
        icon: '📘',
        route: '/help/wiki',
        actionLabel: 'Abrir Wiki',
        highlightTip:
          'Consejo: Puedes volver a abrir esta guía en cualquier momento desde el botón de ayuda superior.',
        tourTargetSelector: '[data-testid="tour-open-wiki-btn"]',
        fallbackSelector: '[data-testid="nav-help-wiki"]',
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
    effect(() => {
      const active = this.rightSidebarService?.activeSidebar();
      if (active && active !== 'tour' && this.isTourActive()) {
        this.spotlightService.stop();
        this.isTourActive.set(false);
      }
    });
  }

  startTour(): void {
    this.currentStepIndex.set(0);
    this.rightSidebarService?.open('tour');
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
    this.rightSidebarService?.close('tour');
    this.isTourActive.set(false);
    this.markCompleted(true);
    this.persistRemoteProgress();
  }

  completeTour(): void {
    this.spotlightService.stop();
    this.rightSidebarService?.close('tour');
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
    this.rightSidebarService?.open('tour');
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

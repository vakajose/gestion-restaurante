import { Injectable, PLATFORM_ID, computed, effect, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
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
  wikiArticleId?: string;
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
          title: 'Planes y servicios de membresía',
          subtitle: 'Crea tus planes y enlázalos con tu catálogo',
          description:
            'Configura tus planes por duración o por sesiones y conéctalos con los servicios que venderás en el mostrador.',
          icon: 'fitness',
          route: '/subscriptions/plans',
          actionLabel: 'Ir a Planes',
          highlightTip: 'Puedes ofrecer 1 día de prueba al registrar un nuevo socio.',
          wikiArticleId: 'gym-planes-pos',
        },
        {
          id: 'gym-members-qr',
          index: 1,
          stepNumber: 2,
          title: 'Registro de socios y Pase QR',
          subtitle: 'Alta rápida con foto y credencial digital',
          description:
            'Registra a tu primer socio con su documento y contacto. Cada socio recibe automáticamente su Pase QR listo para descargar.',
          icon: 'qr-code',
          route: '/customers',
          actionLabel: 'Ir a Socios',
          highlightTip: 'Vincula al socio antes de cobrar para activar su plan al instante.',
          wikiArticleId: 'gym-socios-qr',
        },
        {
          id: 'gym-pos-shift',
          index: 2,
          stepNumber: 3,
          title: 'Abrir caja y hacer una venta de prueba',
          subtitle: 'Cobra membresías, suplementos o pases diarios',
          description:
            'Abre tu turno con el efectivo inicial y realiza tu primer cobro desde el Punto de Venta.',
          icon: 'pos-terminal',
          route: '/pos',
          actionLabel: 'Ir al Punto de Venta',
          highlightTip: 'Si se corta internet, tus ventas se guardan y se envían al volver la señal.',
          wikiArticleId: 'apertura-cobro-pos',
        },
        {
          id: 'gym-reception-kiosk',
          index: 3,
          stepNumber: 4,
          title: 'Recepción y Kiosco de acceso',
          subtitle: 'Valida ingresos con documento o Pase QR',
          description:
            'Prueba registrar una entrada desde Recepción o abre el modo Kiosco en pantalla completa.',
          icon: 'id-card',
          route: '/subscriptions/reception',
          actionLabel: 'Ir a Recepción',
          highlightTip: 'Consulta cada ingreso al instante desde el botón Accesos en la barra superior.',
          wikiArticleId: 'gym-recepcion-kiosco',
        },
        {
          id: 'branches-profile-wiki',
          index: 4,
          stepNumber: 5,
          title: 'Explorar el Centro de Ayuda',
          subtitle: 'Guías paso a paso y resolución de dudas',
          description:
            'Descubre manuales visuales con ejemplos cotidianos para cada puesto de trabajo.',
          icon: 'book-open',
          route: '/help/wiki',
          actionLabel: 'Abrir Centro de Ayuda',
          highlightTip: 'Desde el pie del Centro de Ayuda puedes reactivar este checklist cuando quieras.',
        },
      ];
    }

    const orderSlipLabel = labels['orderSlipLabel'] || 'comprobante de venta';
    const sellablePlural = labels['sellablePlural'] || 'Productos y servicios';

    return [
      {
        id: 'customize-catalog',
        index: 0,
        stepNumber: 1,
        title: 'Catálogo inicial',
        subtitle: `Organiza tus ${sellablePlural.toLowerCase()}`,
        description:
          'Ya incluimos la categoría General. Crea tus categorías y registra tu primer producto o servicio con su precio.',
        icon: 'tag',
        route: '/catalog',
        actionLabel: 'Ir al Catálogo',
        highlightTip: 'Empieza con pocos artículos; luego puedes agregar combos y opciones.',
        wikiArticleId: 'catalogo-menu-del-dia',
      },
      {
        id: 'configure-daily-menu',
        index: 1,
        stepNumber: 2,
        title: 'Lista de Ventas y jornada',
        subtitle: 'Define qué estará disponible hoy',
        description:
          'Crea una Lista de Ventas para elegir qué ofrecer en la jornada o trabaja con todo tu catálogo activo.',
        icon: 'clipboard-list',
        route: '/catalog',
        queryParams: { tab: 'menus' },
        actionLabel: 'Ir a Listas de Ventas',
        highlightTip: 'Asigna días predeterminados para que la lista se sugiera sola cada mañana.',
        wikiArticleId: 'catalogo-menu-del-dia',
      },
      {
        id: 'open-shift',
        index: 2,
        stepNumber: 3,
        title: 'Abrir caja y cobrar tu primera venta',
        subtitle: 'Punto de Venta y Control de Caja',
        description:
          `Abre tu turno ingresando el efectivo inicial y realiza tu primer cobro para emitir tu ${orderSlipLabel.toLowerCase()}.`,
        icon: 'pos-terminal',
        route: '/pos',
        actionLabel: 'Ir al Punto de Venta',
        highlightTip: 'Puedes seguir cobrando aunque se corte internet; todo se sincroniza al volver.',
        wikiArticleId: 'apertura-cobro-pos',
      },
      {
        id: 'check-kardex',
        index: 3,
        stepNumber: 4,
        title: 'Inventario y existencias',
        subtitle: 'Control opcional de stock y costos',
        description:
          'Registra tus existencias iniciales si deseas descontar stock automáticamente en cada venta y controlar vencimientos.',
        icon: 'box-minimalistic',
        route: '/inventory',
        actionLabel: 'Ir a Inventario',
        highlightTip: 'Puedes activarlo hoy o empezar solo vendiendo y cargarlo más adelante.',
        wikiArticleId: 'inventario-kardex-lotes',
      },
      {
        id: 'branches-profile-wiki',
        index: 4,
        stepNumber: 5,
        title: 'Explorar el Centro de Ayuda',
        subtitle: 'Guías paso a paso y resolución de dudas',
        description:
          'Revisa guías visuales para todo tu equipo: caja, arqueos, impresoras, personal y reportes.',
        icon: 'book-open',
        route: '/help/wiki',
        actionLabel: 'Abrir Centro de Ayuda',
        highlightTip: 'Desde el pie del Centro de Ayuda puedes reactivar este checklist cuando quieras.',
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

  readonly currentMilestone = computed<TourMilestone>(
    () => this.milestonesSignal()[this.currentStepIndex()] ?? this.milestonesSignal()[0]
  );

  readonly totalSteps = computed<number>(() => this.milestonesSignal().length);

  readonly progressPercentage = computed<number>(() =>
    Math.round(((this.currentStepIndex() + 1) / this.totalSteps()) * 100)
  );

  readonly completedMilestoneCount = computed<number>(() => {
    const ids = new Set(this.completedStepIds());
    return this.milestonesSignal().filter((m) => ids.has(m.id)).length;
  });

  readonly checklistProgressPercentage = computed<number>(() =>
    Math.round((this.completedMilestoneCount() / this.totalSteps()) * 100)
  );

  constructor() {
    this.restoreState();
    effect(() => {
      const active = this.rightSidebarService?.activeSidebar();
      if (active && active !== 'tour' && this.isTourActive()) {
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
    this.rightSidebarService?.close('tour');
    this.isTourActive.set(false);
    this.markCompleted(true);
    this.persistRemoteProgress();
  }

  completeTour(): void {
    this.rightSidebarService?.close('tour');
    this.isTourActive.set(false);
    const allIds = ['access-link', ...this.milestonesSignal().map((m) => m.id)];
    this.setCompletedSteps(allIds, false);
    this.markCompleted(true);
    this.persistRemoteProgress();
  }

  resetAndRestartTour(): void {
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
        // Fallback local si no hay conexión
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
          // Progreso preservado localmente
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

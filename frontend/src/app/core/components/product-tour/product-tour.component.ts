import { Component, HostListener, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { OnboardingTourService, TourMilestone } from '../../services/onboarding-tour.service';
import { AuthService } from '../../services/auth.service';
import { TenantBindingService } from '../../../features/auth/tenant-binding.service';

@Component({
  selector: 'app-product-tour',
  standalone: true,
  imports: [CommonModule],
  template: `
    @if (tourService.isTourActive()) {
      @if (tourService.isSpotlightActive()) {
        <div
          data-testid="spotlight-floating-controls"
          class="fixed bottom-4 right-4 z-[100001] pointer-events-auto flex items-center gap-2 px-4 py-2.5 rounded-full bg-surface dark:bg-dark border border-primary/40 shadow-2xl animate-auth-enter"
        >
          <span class="w-2 h-2 rounded-full bg-primary animate-pulse"></span>
          <span class="text-xs font-semibold text-link dark:text-white">Guía visual activa</span>
          <button
            type="button"
            data-testid="stop-spotlight-btn"
            (click)="stopSpotlight()"
            class="px-3 py-1 rounded-full bg-primary hover:bg-primaryemphasis text-white text-xs font-semibold cursor-pointer transition-colors"
          >
            Quitar guía visual / Solo leer
          </button>
        </div>
      }

      <aside
        data-testid="product-tour-modal"
        data-guide-panel="onboarding-guide-panel"
        role="complementary"
        aria-label="Guía Inicial del Sistema"
        [class.hidden]="tourService.isSpotlightActive()"
        class="fixed inset-y-0 right-0 z-40 w-full max-w-[340px] lg:static lg:inset-auto lg:h-screen lg:w-[320px] xl:w-[340px] lg:max-w-none lg:shrink-0 lg:shadow-none bg-surface dark:bg-dark border-l border-border dark:border-darkborder shadow-2xl flex flex-col overflow-hidden tecton-drawer-push"
      >
        <!-- Header del Side Panel -->
        <div class="px-5 py-4 bg-gradient-to-r from-primary to-secondary text-white shrink-0">
          <div class="flex items-start justify-between gap-3">
            <div>
              <span class="inline-flex items-center gap-1.5 text-[11px] uppercase font-bold tracking-wider bg-white/20 px-2.5 py-0.5 rounded-full">
                <span>🎓</span> Guía Inicial Operativa
              </span>
              <h2
                data-testid="tour-milestone-title"
                class="text-base font-bold leading-snug mt-1.5 text-white"
              >
                {{ tourService.currentMilestone().title }}
              </h2>
            </div>

            <button
              type="button"
              data-testid="tour-skip-btn"
              (click)="tourService.skipTour()"
              class="text-xs font-semibold text-white/85 hover:text-white px-2.5 py-1 rounded-md hover:bg-white/15 transition-colors cursor-pointer shrink-0"
              aria-label="Ocultar guía inicial"
            >
              Ocultar ✕
            </button>
          </div>

          <!-- Progreso del paso actual y checklist -->
          <div class="mt-3 space-y-1">
            <div class="flex items-center justify-between text-[11px] font-semibold text-white/90">
              <span>Hito {{ tourService.currentStepIndex() + 1 }} de {{ tourService.totalSteps() }}</span>
              <span>{{ tourService.checklistProgressPercentage() }}% completado</span>
            </div>
            <div class="w-full h-1.5 bg-white/25 rounded-full overflow-hidden">
              <div
                class="h-full bg-white transition-all duration-300"
                [style.width.%]="tourService.progressPercentage()"
              ></div>
            </div>
          </div>
        </div>

        <!-- Cuerpo Desplazable -->
        <div class="flex-1 overflow-y-auto p-4 sm:p-5 space-y-4">
          <!-- PASO 0: Acceso Directo /t/:slug + PWA -->
          <section
            data-testid="tour-step-zero"
            class="p-3.5 rounded-xl bg-lightprimary/70 dark:bg-primary/10 border border-primary/25 space-y-2.5"
          >
            <div class="flex items-center justify-between gap-2">
              <div class="flex items-center gap-2 min-w-0">
                <span class="text-base shrink-0">🔗</span>
                <div class="min-w-0">
                  <p class="text-xs font-bold text-link dark:text-white truncate">
                    Paso 0: Tu enlace de acceso directo
                  </p>
                  <p class="text-[11px] text-bodytext dark:text-darklink">
                    Comparte o guarda esta URL para entrar sin volver a escribir tu empresa.
                  </p>
                </div>
              </div>
              <input
                type="checkbox"
                data-testid="step-zero-checkbox"
                [checked]="tourService.isStepCompleted('access-link')"
                (change)="tourService.toggleStepCompleted('access-link')"
                aria-label="Marcar Paso 0 como completado"
                class="h-4 w-4 rounded border-border text-primary cursor-pointer shrink-0"
              />
            </div>

            <div class="flex items-center gap-2">
              <code
                data-testid="tour-direct-url"
                class="flex-1 px-2.5 py-1.5 rounded-lg bg-surface dark:bg-darksurface border border-border dark:border-darkborder text-[11px] font-mono text-link dark:text-white truncate"
              >
                {{ directAccessUrl() }}
              </code>
              <button
                type="button"
                data-testid="copy-direct-link-btn"
                (click)="copyDirectUrl()"
                class="px-3 py-1.5 rounded-lg bg-primary hover:bg-primaryemphasis text-white text-xs font-semibold cursor-pointer transition-colors shrink-0"
              >
                {{ copyStatusLabel() }}
              </button>
            </div>

            @if (tenantBinding?.canInstallPwa()) {
              <button
                type="button"
                data-testid="install-pwa-btn"
                (click)="installPwa()"
                class="w-full py-1.5 px-3 rounded-lg bg-surface dark:bg-darksurface border border-primary/40 text-xs font-semibold text-primary hover:bg-lightprimary transition-colors cursor-pointer"
              >
                📲 Instalar Acceso Directo (App)
              </button>
            } @else {
              <p class="text-[11px] text-bodytext dark:text-darklink">
                💡 Tip: Pulsa <kbd class="px-1 py-0.5 rounded bg-surface border border-border text-[10px]">Ctrl+D</kbd> o usa “Añadir a pantalla de inicio” en móvil.
              </p>
            }
          </section>

          <!-- Checklist Interactivo de Hitos (A-D) -->
          <section class="space-y-2.5">
            @for (step of tourService.milestones; track step.id) {
              <div
                class="rounded-xl border transition-all"
                [ngClass]="
                  step.index === tourService.currentStepIndex()
                    ? 'border-primary bg-surface dark:bg-darksurface shadow-sm'
                    : 'border-border dark:border-darkborder bg-canvas/50 dark:bg-dark/40'
                "
              >
                <div class="p-3 flex items-start gap-2.5">
                  <input
                    type="checkbox"
                    [attr.data-testid]="'tour-check-' + step.id"
                    [checked]="tourService.isStepCompleted(step.id)"
                    (change)="tourService.toggleStepCompleted(step.id)"
                    [attr.aria-label]="'Completar ' + step.title"
                    class="mt-1 h-4 w-4 rounded border-border text-primary cursor-pointer shrink-0"
                  />

                  <button
                    type="button"
                    (click)="goToStep(step.index)"
                    class="flex-1 text-left cursor-pointer min-w-0"
                  >
                    <div class="flex items-center gap-2">
                      <span class="text-base shrink-0">{{ step.icon }}</span>
                      <span class="text-xs font-bold text-link dark:text-white leading-snug">
                        {{ step.title }}
                      </span>
                    </div>
                    <p class="text-[11px] text-bodytext dark:text-darklink mt-0.5">
                      {{ step.subtitle }}
                    </p>
                  </button>
                </div>

                @if (step.index === tourService.currentStepIndex()) {
                  <div class="px-3 pb-3 pt-1 border-t border-border/60 dark:border-darkborder/60 space-y-2.5">
                    <p class="text-xs text-bodytext dark:text-darklink leading-relaxed">
                      {{ step.description }}
                    </p>

                    <div class="p-2.5 rounded-lg bg-lightwarning/40 dark:bg-warning/10 border border-warning/25 text-[11px] text-link dark:text-warning">
                      {{ step.highlightTip }}
                    </div>

                    @if (spotlightUnavailableMessage()) {
                      <p class="text-[11px] text-amber-700 dark:text-amber-300 font-medium">
                        {{ spotlightUnavailableMessage() }}
                      </p>
                    }

                    <div class="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        data-testid="tour-action-btn"
                        (click)="navigateToMilestone(step)"
                        class="px-3 py-1.5 rounded-lg bg-lightprimary hover:bg-primary text-primary-emphasis hover:text-white text-xs font-semibold transition-colors cursor-pointer"
                      >
                        Ir a sección
                      </button>

                      <button
                        type="button"
                        data-testid="tour-spotlight-btn"
                        (click)="launchSpotlight(step)"
                        class="px-3 py-1.5 rounded-lg bg-primary hover:bg-primaryemphasis text-white text-xs font-semibold transition-colors cursor-pointer"
                      >
                        ✨ Mostrarme en pantalla
                      </button>
                    </div>
                  </div>
                }
              </div>
            }
          </section>

          <div class="pt-1">
            <button
              type="button"
              data-testid="tour-open-wiki-btn"
              (click)="openWiki()"
              class="w-full py-2 px-3 rounded-lg border border-border dark:border-darkborder text-xs font-semibold text-link dark:text-white hover:bg-canvas dark:hover:bg-darksurface transition-colors cursor-pointer"
            >
              📘 Abrir Centro de Ayuda y Wiki Completa
            </button>
          </div>
        </div>

        <!-- Footer con Controles -->
        <div class="px-5 py-3.5 bg-canvas dark:bg-darksurface/80 border-t border-border dark:border-darkborder flex items-center justify-between gap-2 shrink-0">
          <button
            type="button"
            data-testid="tour-prev-btn"
            (click)="tourService.prevStep()"
            [disabled]="tourService.currentStepIndex() === 0"
            class="px-3.5 py-2 rounded-md border border-border dark:border-darkborder text-xs font-semibold text-link dark:text-white hover:bg-lightgray dark:hover:bg-dark disabled:opacity-40 disabled:pointer-events-none transition-colors cursor-pointer"
          >
            ← Atrás
          </button>

          <div class="flex items-center gap-2">
            @if (tourService.currentStepIndex() < tourService.totalSteps() - 1) {
              <button
                type="button"
                data-testid="tour-next-btn"
                (click)="tourService.nextStep()"
                class="btn px-4 py-2 text-xs font-semibold shadow-xs cursor-pointer"
              >
                Siguiente →
              </button>
            } @else {
              <button
                type="button"
                data-testid="tour-finish-btn"
                (click)="tourService.completeTour()"
                class="btn bg-success hover:bg-success/90 text-white px-4 py-2 text-xs font-semibold shadow-xs cursor-pointer"
              >
                ¡Entendido, Empezar! ✓
              </button>
            }
          </div>
        </div>
      </aside>
    }
  `,
})
export class ProductTourComponent {
  readonly tourService = inject(OnboardingTourService);
  readonly tenantBinding = inject(TenantBindingService, { optional: true });
  private readonly authService = inject(AuthService, { optional: true });
  private readonly router = inject(Router);

  private readonly copiedUrl = signal<boolean>(false);
  readonly spotlightUnavailableMessage = signal<string | null>(null);

  readonly resolvedSlug = computed<string>(() => {
    const userSlug = this.authService?.currentUser()?.tenantSlug;
    if (userSlug && userSlug.trim().length > 0) {
      return userSlug.trim();
    }
    const bound = this.tenantBinding?.getBoundTenant();
    return bound?.slug || 'mi-empresa';
  });

  readonly directAccessUrl = computed<string>(() => {
    const slug = this.resolvedSlug();
    if (this.tenantBinding) {
      return this.tenantBinding.buildDirectAccessUrl(slug);
    }
    return `/t/${encodeURIComponent(slug)}`;
  });

  readonly copyStatusLabel = computed<string>(() =>
    this.copiedUrl() ? '¡Copiado!' : 'Copiar'
  );

  @HostListener('window:keydown.escape')
  onEscapeKey(): void {
    if (this.tourService.isSpotlightActive()) {
      this.stopSpotlight();
      return;
    }
    if (this.tourService.isTourActive()) {
      this.tourService.skipTour();
    }
  }

  goToStep(index: number): void {
    this.spotlightUnavailableMessage.set(null);
    if (index >= 0 && index < this.tourService.totalSteps()) {
      this.tourService.currentStepIndex.set(index);
    }
  }

  navigateToMilestone(milestone: TourMilestone): void {
    this.spotlightUnavailableMessage.set(null);
    this.tourService.navigateToMilestone(milestone);
  }

  async launchSpotlight(milestone: TourMilestone): Promise<void> {
    this.spotlightUnavailableMessage.set(null);
    const shown = await this.tourService.launchMilestoneSpotlight(milestone);
    if (!shown) {
      this.spotlightUnavailableMessage.set(
        'Navega a la sección para resaltar el botón interactivo cuando cargue en pantalla.'
      );
    }
  }

  stopSpotlight(): void {
    this.tourService.stopSpotlight();
  }

  async copyDirectUrl(): Promise<void> {
    const url = this.directAccessUrl();
    if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
      try {
        await navigator.clipboard.writeText(url);
      } catch {
        // Permiso de portapapeles omitido en entorno headless
      }
    }
    this.copiedUrl.set(true);
    this.tourService.markStepCompleted('access-link');
  }

  async installPwa(): Promise<void> {
    if (!this.tenantBinding) {
      return;
    }
    const accepted = await this.tenantBinding.promptInstallPwa();
    if (accepted) {
      this.tourService.markStepCompleted('access-link');
    }
  }

  openWiki(): void {
    this.tourService.stopSpotlight();
    this.router.navigate(['/help/wiki']);
  }
}

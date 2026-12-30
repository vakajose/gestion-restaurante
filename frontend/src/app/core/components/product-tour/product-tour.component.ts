import { Component, HostListener, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { OnboardingTourService, TourMilestone } from '../../services/onboarding-tour.service';
import { AuthService } from '../../services/auth.service';
import { TenantBindingService } from '../../../features/auth/tenant-binding.service';
import { IconComponent, SolarIconName } from '../../../shared/components/ui/icon/icon.component';

@Component({
  selector: 'app-product-tour',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    @if (tourService.isTourActive()) {
      <aside
        data-testid="product-tour-modal"
        data-guide-panel="onboarding-guide-panel"
        role="complementary"
        aria-label="Checklist de Primer Día"
        class="fixed inset-y-0 right-0 z-40 w-full max-w-[340px] lg:static lg:inset-auto lg:h-screen lg:w-[320px] xl:w-[340px] lg:max-w-none lg:shrink-0 lg:shadow-none bg-surface dark:bg-dark border-l border-border dark:border-darkborder shadow-2xl flex flex-col overflow-hidden tecton-drawer-push"
      >
        <!-- Header minimalista (sin spotlight ni etiquetas Nivel 0) -->
        <div class="px-5 py-4 bg-surface dark:bg-darksurface border-b border-border dark:border-darkborder shrink-0 space-y-2.5">
          <div class="flex items-start justify-between gap-2">
            <div class="space-y-1 min-w-0">
              <span class="inline-flex items-center gap-1.5 text-[11px] font-bold px-2.5 py-0.5 rounded-full bg-lightsuccess text-success-emphasis">
                Primer ingreso
              </span>
              <h2 class="text-base font-bold text-link dark:text-white leading-snug">
                Checklist de Primer Día
              </h2>
              <p
                data-testid="tour-milestone-title"
                class="text-xs font-medium text-bodytext dark:text-darklink truncate"
              >
                {{ tourService.currentMilestone().title }}
              </p>
            </div>

            <button
              type="button"
              data-testid="tour-skip-btn"
              (click)="tourService.skipTour()"
              class="text-xs font-semibold text-bodytext hover:text-link dark:text-darklink dark:hover:text-white px-2.5 py-1 rounded-lg hover:bg-surface-muted transition-colors cursor-pointer shrink-0"
              aria-label="Ocultar checklist"
            >
              Ocultar ✕
            </button>
          </div>

          <div class="space-y-1">
            <div class="flex items-center justify-between text-[11px] font-semibold text-bodytext dark:text-darklink">
              <span>{{ tourService.completedMilestoneCount() }} de {{ tourService.totalSteps() }} completadas</span>
              <span>{{ tourService.checklistProgressPercentage() }}%</span>
            </div>
            <div class="w-full h-1.5 bg-surface-muted dark:bg-dark rounded-full overflow-hidden">
              <div
                class="h-full bg-success transition-all duration-300"
                [style.width.%]="tourService.checklistProgressPercentage()"
              ></div>
            </div>
          </div>
        </div>

        <!-- Cuerpo desplazable interno (scroll relativo al componente) -->
        <div class="flex-1 min-h-0 overflow-y-auto p-4 space-y-3">
          <!-- Enlace directo e instalar app -->
          <section
            data-testid="tour-step-zero"
            class="p-3.5 rounded-xl bg-lightprimary/65 dark:bg-primary/10 border border-primary/25 space-y-2.5"
          >
            <div class="flex items-start justify-between gap-2">
              <div class="flex items-start gap-2 min-w-0">
                <app-icon name="link" size="xs" class="text-primary mt-0.5"></app-icon>
                <div class="min-w-0">
                  <p class="text-xs font-bold text-link dark:text-white">
                    Tu enlace directo
                  </p>
                  <p class="text-[11px] text-bodytext dark:text-darklink leading-snug">
                    Guárdalo para entrar más rápido en este mostrador.
                  </p>
                </div>
              </div>
              <input
                type="checkbox"
                data-testid="step-zero-checkbox"
                [checked]="tourService.isStepCompleted('access-link')"
                (change)="tourService.toggleStepCompleted('access-link')"
                aria-label="Marcar enlace directo como completado"
                class="h-4 w-4 rounded border-border text-primary cursor-pointer shrink-0 mt-0.5"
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
                class="px-3 py-1.5 rounded-lg bg-primary hover:bg-primary-emphasis text-white text-xs font-semibold cursor-pointer transition-colors shrink-0"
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
                Instalar app en este equipo
              </button>
            }
          </section>

          <!-- Checklist limpio de 5 metas -->
          <section class="space-y-2">
            @for (step of tourService.milestones; track step.id) {
              @let isCurrent = step.index === tourService.currentStepIndex();
              @let isDone = tourService.isStepCompleted(step.id);
              <div
                class="rounded-xl border transition-all"
                [ngClass]="
                  isCurrent
                    ? 'border-primary bg-surface dark:bg-darksurface shadow-xs'
                    : 'border-border dark:border-darkborder bg-surface-muted/40 dark:bg-dark/40'
                "
              >
                <div class="p-3 flex items-start gap-2.5">
                  <input
                    type="checkbox"
                    [attr.data-testid]="'tour-check-' + step.id"
                    [checked]="isDone"
                    (change)="tourService.toggleStepCompleted(step.id)"
                    [attr.aria-label]="'Completar ' + step.title"
                    class="mt-0.5 h-4 w-4 rounded border-border text-primary cursor-pointer shrink-0"
                  />

                  <button
                    type="button"
                    (click)="goToStep(step.index)"
                    class="flex-1 text-left cursor-pointer min-w-0"
                  >
                    <div class="flex items-center gap-2">
                      <app-icon
                        [name]="asSolarIcon(step.icon)"
                        size="xs"
                        class="text-primary"
                      ></app-icon>
                      <span
                        class="text-xs font-bold leading-snug"
                        [ngClass]="isDone ? 'text-bodytext line-through' : 'text-link dark:text-white'"
                      >
                        {{ step.title }}
                      </span>
                    </div>
                    <p class="text-[11px] text-bodytext dark:text-darklink mt-0.5">
                      {{ step.subtitle }}
                    </p>
                  </button>
                </div>

                @if (isCurrent) {
                  <div class="px-3 pb-3 pt-2 border-t border-border/60 dark:border-darkborder/60 space-y-2.5">
                    <p class="text-xs text-bodytext dark:text-darklink leading-relaxed">
                      {{ step.description }}
                    </p>

                    <div class="flex flex-wrap items-center gap-2">
                      <button
                        type="button"
                        data-testid="tour-action-btn"
                        (click)="navigateToMilestone(step)"
                        class="px-3 py-1.5 rounded-lg bg-primary hover:bg-primary-emphasis text-white text-xs font-semibold transition-colors cursor-pointer"
                      >
                        {{ step.actionLabel }}
                      </button>

                      @if (step.wikiArticleId) {
                        <button
                          type="button"
                          (click)="openWiki()"
                          class="px-3 py-1.5 rounded-lg bg-surface-muted hover:bg-lightprimary text-link hover:text-primary text-xs font-semibold transition-colors cursor-pointer"
                        >
                          Ver guía básica
                        </button>
                      }
                    </div>
                  </div>
                }
              </div>
            }
          </section>

          <p class="text-[11px] text-bodytext dark:text-darklink leading-relaxed px-1 pt-1">
            Al completar estas metas, el botón de guía desaparecerá de la esquina. Podrás reactivarlo cuando quieras desde el Centro de Ayuda.
          </p>
        </div>

        <!-- Footer compacto -->
        <div class="px-4 py-3 bg-surface-muted/70 dark:bg-darksurface/80 border-t border-border dark:border-darkborder flex items-center justify-between gap-2 shrink-0">
          <button
            type="button"
            data-testid="tour-prev-btn"
            (click)="tourService.prevStep()"
            [disabled]="tourService.currentStepIndex() === 0"
            class="px-3 py-1.5 rounded-lg border border-border dark:border-darkborder text-xs font-semibold text-link dark:text-white hover:bg-surface disabled:opacity-40 disabled:pointer-events-none transition-colors cursor-pointer"
          >
            ← Atrás
          </button>

          <div class="flex items-center gap-2">
            @if (tourService.currentStepIndex() < tourService.totalSteps() - 1) {
              <button
                type="button"
                data-testid="tour-next-btn"
                (click)="tourService.nextStep()"
                class="btn px-4 py-1.5 text-xs font-semibold shadow-xs cursor-pointer"
              >
                Siguiente →
              </button>
            } @else {
              <button
                type="button"
                data-testid="tour-finish-btn"
                (click)="tourService.completeTour()"
                class="px-4 py-1.5 rounded-lg bg-success hover:bg-success-hover text-white text-xs font-semibold shadow-xs cursor-pointer"
              >
                Listo, finalizar ✓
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

  asSolarIcon(name: string): SolarIconName {
    return (name as SolarIconName) || 'check-circle';
  }

  @HostListener('window:keydown.escape')
  onEscapeKey(): void {
    if (this.tourService.isTourActive()) {
      this.tourService.skipTour();
    }
  }

  goToStep(index: number): void {
    if (index >= 0 && index < this.tourService.totalSteps()) {
      this.tourService.currentStepIndex.set(index);
    }
  }

  navigateToMilestone(milestone: TourMilestone): void {
    this.tourService.navigateToMilestone(milestone);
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
    this.router.navigate(['/help/wiki']);
  }
}

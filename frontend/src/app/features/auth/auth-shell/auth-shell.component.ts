import { Component, computed, inject, input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { PlatformBrandingService } from '../../../core/services/platform-branding.service';
import { ThemeService } from '../../../core/services/theme.service';
import { IconComponent } from '../../../shared/components/ui';

export interface AuthShellStepItem {
  number: number;
  title: string;
  subtitle: string;
}

@Component({
  selector: 'app-auth-shell',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <div class="min-h-screen w-full flex flex-col lg:flex-row bg-[var(--bg-surface)] text-bodytext dark:text-darklink transition-colors duration-300 relative overflow-x-hidden">
      <!-- Botón flotante de cambio de tema (Claro / Oscuro) -->
      <div class="fixed top-4 right-4 sm:top-6 sm:right-6 z-30">
        <button
          type="button"
          data-testid="theme-toggle-btn"
          (click)="toggleTheme()"
          class="px-3.5 py-2 rounded-full bg-[var(--bg-surface)]/90 backdrop-blur-md border border-border shadow-sm text-link dark:text-white hover:border-primary/50 transition-all flex items-center gap-2 text-xs font-medium cursor-pointer focus:outline-none focus:ring-2 focus:ring-primary/20"
          aria-label="Cambiar tema de la aplicación"
        >
          <app-icon [name]="themeService.isDarkMode() ? 'sun' : 'moon'" size="sm"></app-icon>
          <span class="hidden sm:inline">{{ themeService.isDarkMode() ? 'Modo Claro' : 'Modo Oscuro' }}</span>
        </button>
      </div>

      <!-- Panel Izquierdo: Imagen Atmosférica + Degradado Izquierda -> Derecha + Marca / Invitación -->
      <section
        aria-label="Presentación de la plataforma"
        class="relative w-full lg:w-[46%] xl:w-[48%] shrink-0 flex flex-col justify-between p-6 sm:p-10 lg:p-12 xl:p-14 overflow-hidden min-h-[230px] lg:min-h-screen"
      >
        <!-- Imagen de fondo de alta calidad -->
        <div
          class="absolute inset-0 bg-cover bg-center scale-[1.01] transition-transform duration-700"
          style="background-image: url('/assets/auth-hero-bg.jpg');"
          aria-hidden="true"
        ></div>

        <!-- Scrim de legibilidad sobre la mitad izquierda -->
        <div
          class="absolute inset-0 bg-gradient-to-br from-slate-950/88 via-slate-900/72 to-slate-900/45"
          aria-hidden="true"
        ></div>

        <!-- Degradado horizontal suave Izquierda -> Derecha hacia el color plano del panel formulario -->
        <div
          class="hidden lg:block absolute inset-y-0 right-0 w-36 pointer-events-none"
          style="background: linear-gradient(90deg, rgba(15, 23, 42, 0) 0%, var(--bg-surface) 100%);"
          aria-hidden="true"
        ></div>

        <!-- Degradado inferior en móvil/tablet hacia el formulario -->
        <div
          class="lg:hidden absolute inset-x-0 bottom-0 h-16 pointer-events-none"
          style="background: linear-gradient(180deg, rgba(15, 23, 42, 0) 0%, var(--bg-surface) 100%);"
          aria-hidden="true"
        ></div>

        <!-- Marca superior izquierda (Tecton / Branding dinámico) -->
        <div class="relative z-10 flex items-center gap-3">
          <div class="w-10 h-10 rounded-xl bg-primary flex items-center justify-center text-white font-bold text-lg shadow-lg shadow-primary/30">
            {{ brandInitial() }}
          </div>
          <span
            data-testid="auth-platform-brand"
            class="text-white font-bold text-xl tracking-tight"
          >
            {{ brandName() }}
          </span>
        </div>

        <!-- Mensaje principal de invitación y pasos (si aplica) -->
        <div class="relative z-10 my-6 lg:my-auto max-w-md space-y-5">
          @if (eyebrow()) {
            <span class="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/12 backdrop-blur-md border border-white/20 text-xs font-semibold tracking-wide text-white/95 uppercase">
              {{ eyebrow() }}
            </span>
          }

          <h1 class="text-2xl sm:text-3xl lg:text-4xl font-bold text-white leading-tight tracking-tight">
            {{ heroTitle() }}
          </h1>

          @if (heroSubtitle()) {
            <p class="text-sm sm:text-base text-slate-200/90 leading-relaxed">
              {{ heroSubtitle() }}
            </p>
          }

          @if (steps().length > 0) {
            <div class="hidden sm:grid grid-cols-3 gap-3 pt-4" aria-label="Progreso de registro">
              @for (step of steps(); track step.number) {
                <div
                  class="rounded-xl p-3.5 border backdrop-blur-md transition-all duration-300"
                  [class.bg-white]="currentStep() === step.number"
                  [class.text-slate-900]="currentStep() === step.number"
                  [class.border-white]="currentStep() === step.number"
                  [class.shadow-lg]="currentStep() === step.number"
                  [class.bg-white/10]="currentStep() !== step.number"
                  [class.text-white]="currentStep() !== step.number"
                  [class.border-white/20]="currentStep() !== step.number"
                >
                  <div class="flex items-center gap-2 mb-1.5">
                    <span
                      class="w-6 h-6 rounded-full text-xs font-bold flex items-center justify-center transition-colors"
                      [class.bg-primary]="currentStep() >= step.number"
                      [class.text-white]="currentStep() >= step.number"
                      [class.bg-white/20]="currentStep() < step.number"
                      [class.text-white/90]="currentStep() < step.number"
                    >
                      {{ currentStep() > step.number ? '✓' : step.number }}
                    </span>
                    <span class="text-[11px] font-semibold uppercase tracking-wider opacity-75">
                      Paso {{ step.number }}
                    </span>
                  </div>
                  <p class="text-xs font-bold leading-snug">{{ step.title }}</p>
                  <p class="text-[11px] opacity-75 mt-0.5 line-clamp-2">{{ step.subtitle }}</p>
                </div>
              }
            </div>
          }
        </div>

        <!-- Pie discreto en desktop -->
        <div class="relative z-10 hidden lg:flex items-center justify-between text-xs text-slate-300/75">
          <span>Gestión operativa unificada y offline-first</span>
        </div>
      </section>

      <!-- Panel Derecho: Superficie Plana del Tema con el Formulario -->
      <main class="flex-1 flex items-center justify-center px-5 py-8 sm:px-10 lg:px-14 xl:px-20 bg-[var(--bg-surface)]">
        <div class="w-full max-w-[520px] animate-auth-enter">
          <ng-content></ng-content>
        </div>
      </main>
    </div>
  `,
})
export class AuthShellComponent {
  private readonly brandingService = inject(PlatformBrandingService);
  readonly themeService = inject(ThemeService);

  readonly eyebrow = input<string>('');
  readonly heroTitle = input.required<string>();
  readonly heroSubtitle = input<string>('');
  readonly steps = input<AuthShellStepItem[]>([]);
  readonly currentStep = input<number>(1);

  readonly brandName = this.brandingService.brandName;
  readonly brandInitial = computed<string>(() => {
    const name = this.brandName().trim();
    return name.length > 0 ? name.charAt(0).toUpperCase() : 'T';
  });

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }
}

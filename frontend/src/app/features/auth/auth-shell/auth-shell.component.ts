import { Component, computed, inject, input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { PlatformBrandingService } from '../../../core/services/platform-branding.service';
import { AppVersionService } from '../../../core/services/app-version.service';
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
    <div class="min-h-screen w-full flex flex-col lg:flex-row bg-canvas text-bodytext dark:text-darklink transition-colors duration-300 relative overflow-x-hidden">
      <!-- Botón flotante de cambio de tema (Claro / Oscuro) -->
      <div class="fixed top-4 right-4 sm:top-6 sm:right-6 z-30">
        <button
          type="button"
          data-testid="theme-toggle-btn"
          (click)="toggleTheme()"
          class="px-3.5 py-2 rounded-full bg-surface/95 backdrop-blur-md border border-border shadow-sm text-link dark:text-white hover:border-primary/50 transition-all flex items-center gap-2 text-xs font-medium cursor-pointer focus:outline-none focus:ring-2 focus:ring-primary/20"
          aria-label="Cambiar tema de la aplicación"
        >
          <app-icon [name]="themeService.isDarkMode() ? 'sun' : 'moon'" size="sm"></app-icon>
          <span class="hidden sm:inline">{{ themeService.isDarkMode() ? 'Modo Claro' : 'Modo Oscuro' }}</span>
        </button>
      </div>

      <!-- Panel Izquierdo: Fondo Volcánico Geológico + Scrim Alto Contraste + Stepper Stitch -->
      <section
        aria-label="Presentación de la plataforma"
        class="relative w-full lg:w-[42%] lg:min-w-[440px] shrink-0 flex flex-col justify-between p-6 sm:p-8 lg:p-10 overflow-hidden min-h-[240px] lg:min-h-screen select-none"
      >
        <!-- Imagen geológica volcánica de fondo -->
        <div
          class="absolute inset-0 bg-cover bg-center scale-[1.01] transition-transform duration-700"
          style="background-image: url('/assets/auth-hero-bg.jpg?v=2');"
          aria-hidden="true"
        ></div>

        <!-- Scrim de legibilidad directa sobre la fotografía (sin tarjeta glassmorphism) -->
        <div
          class="absolute inset-0 bg-gradient-to-t from-[#0A0F18]/92 via-[#0A0F18]/55 to-[#0A0F18]/35"
          aria-hidden="true"
        ></div>

        <!-- Degradado horizontal suave Izquierda -> Derecha hacia var(--bg-canvas) -->
        <div
          class="hidden lg:block absolute inset-y-0 right-0 w-24 pointer-events-none"
          style="background: linear-gradient(to right, transparent, var(--bg-canvas));"
          aria-hidden="true"
        ></div>

        <!-- Degradado vertical suave en móvil/tablet hacia var(--bg-canvas) -->
        <div
          class="lg:hidden absolute inset-x-0 bottom-0 h-16 pointer-events-none"
          style="background: linear-gradient(to bottom, transparent, var(--bg-canvas));"
          aria-hidden="true"
        ></div>

        <!-- Título minimalista de plataforma (sin círculo inicial) -->
        <div class="relative z-10 flex items-center pr-10">
          <span
            data-testid="auth-platform-brand"
            class="text-white font-bold text-2xl sm:text-[26px] tracking-tight"
          >
            {{ brandName() }}
          </span>
        </div>

        <!-- Mensaje principal y stepper en posición inferior (diseño Stitch) -->
        <div class="relative z-10 flex flex-col gap-5 mt-8 lg:mt-auto mb-2 lg:mb-4 pr-2 lg:pr-12 max-w-lg">
          <div class="flex flex-col gap-3">
            @if (eyebrow()) {
              <span class="self-start inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/12 backdrop-blur-md border border-white/20 text-[11px] font-semibold tracking-wider text-white uppercase">
                <span class="w-1.5 h-1.5 rounded-full bg-accent shrink-0" aria-hidden="true"></span>
                <span>{{ eyebrow() }}</span>
              </span>
            }

            <h1 class="text-2xl sm:text-3xl font-bold text-white leading-tight tracking-tight drop-shadow-sm">
              {{ heroTitle() }}
            </h1>

            @if (heroSubtitle()) {
              <p class="text-sm text-white/80 leading-relaxed drop-shadow-sm">
                {{ heroSubtitle() }}
              </p>
            }
          </div>

          @if (steps().length > 0) {
            <div class="hidden sm:grid grid-cols-3 gap-2.5" aria-label="Progreso de registro">
              @for (step of steps(); track step.number) {
                <div
                  class="rounded-lg p-3 border transition-all duration-300"
                  [class.bg-white]="currentStep() === step.number"
                  [class.text-slate-900]="currentStep() === step.number"
                  [class.border-white]="currentStep() === step.number"
                  [class.shadow-md]="currentStep() === step.number"
                  [class.bg-[#0B111A]/65]="currentStep() !== step.number"
                  [class.backdrop-blur-md]="currentStep() !== step.number"
                  [class.text-white]="currentStep() !== step.number"
                  [class.border-white/15]="currentStep() !== step.number"
                >
                  <div class="flex items-center gap-1.5 mb-1">
                    <span
                      class="w-5 h-5 rounded-full text-[11px] font-bold flex items-center justify-center transition-colors shrink-0"
                      [class.bg-primary]="currentStep() >= step.number"
                      [class.text-white]="currentStep() >= step.number"
                      [class.bg-white/20]="currentStep() < step.number"
                      [class.text-white]="currentStep() < step.number"
                    >
                      {{ currentStep() > step.number || (completedAllSteps() && step.number === steps().length) ? '✓' : step.number }}
                    </span>
                    <span class="text-[11px] font-semibold uppercase tracking-wide opacity-75">
                      Paso {{ step.number }}
                    </span>
                  </div>
                  <p class="text-[13px] font-semibold leading-tight">{{ step.title }}</p>
                  <p class="text-[11px] opacity-70 truncate mt-0.5">{{ step.subtitle }}</p>
                </div>
              }
            </div>
          }
        </div>
      </section>

      <!-- Panel Derecho: Superficie Canvas del Tema con el Formulario (sin footer) -->
      <main class="flex-1 relative flex items-center justify-center px-5 py-8 sm:px-10 lg:px-14 xl:px-20 bg-canvas overflow-hidden">
        <!-- Slot opcional para marca de agua SVG en la pantalla de confirmación -->
        <ng-content select="[authShellBackground]"></ng-content>

        <div class="relative z-10 w-full max-w-[560px] animate-auth-enter">
          <ng-content></ng-content>
        </div>

        @if (versionLabel()) {
          <span
            data-testid="auth-app-version"
            class="absolute bottom-3 right-4 text-[10px] font-mono text-bodytext/60 dark:text-darklink/60 select-none"
          >
            {{ versionLabel() }}
          </span>
        }
      </main>
    </div>
  `,
})
export class AuthShellComponent {
  private readonly brandingService = inject(PlatformBrandingService);
  private readonly appVersionService = inject(AppVersionService, { optional: true });
  readonly themeService = inject(ThemeService);

  readonly eyebrow = input<string>('');
  readonly heroTitle = input.required<string>();
  readonly heroSubtitle = input<string>('');
  readonly steps = input<AuthShellStepItem[]>([]);
  readonly currentStep = input<number>(1);
  readonly completedAllSteps = input<boolean>(false);

  readonly brandName = this.brandingService.brandName;
  readonly versionLabel = computed(() => this.appVersionService?.label() ?? '');

  constructor() {
    this.appVersionService?.ensureLoaded();
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }
}

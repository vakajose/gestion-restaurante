import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, debounceTime, distinctUntilChanged, filter, of, switchMap } from 'rxjs';
import { OnboardingService } from '../../core/services/onboarding.service';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { OnboardingTourService } from '../../core/services/onboarding-tour.service';
import { ThemeFamily, ThemeService } from '../../core/services/theme.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import {
  BusinessTemplate,
  CheckAvailabilityResultDto,
  OnboardingRequest,
  OnboardingResultDto,
  VerticalProfileDto,
  VerticalTemplateOptionDto,
} from '../../core/models/company.models';
import { ProblemDetail } from '../../core/models/auth.models';
import { TenantBindingService } from '../auth/tenant-binding.service';
import { AuthShellComponent, AuthShellStepItem } from '../auth/auth-shell/auth-shell.component';
import { IconComponent } from '../../shared/components/ui';

const FALLBACK_VERTICALS: VerticalProfileDto[] = [
  {
    code: 'RESTAURANT',
    displayName: 'Restaurante y Gastronomía',
    description: 'Carta, menús del día, combos por categoría, recetas, modificadores y comandas.',
    enabled: true,
    comingSoon: false,
    capabilities: {
      hasRecipes: true,
      hasDailyMenus: true,
      hasModifiers: true,
      hasServiceModalities: true,
      hasKitchenComanda: true,
      hasDirectInventory: true,
    },
    labels: {
      sellableSingular: 'Plato',
      sellablePlural: 'Platos',
      catalogTitle: 'Catálogo y Carta',
      orderSlipLabel: 'Comanda',
      recipeLabel: 'Receta',
      ingredientPlural: 'Insumos',
      menuPlural: 'Menús del Día',
    },
    defaultCancellationPolicy: 'KITCHEN_PREP_CHECK',
    availableTemplates: [
      {
        code: 'FAST_FOOD',
        title: 'Comida Rápida / Pizzería',
        subtitle: 'Flujo ágil en mostrador, emisión rápida de comanda y control por porción.',
        sampleItems: ['Hamburguesa Clásica', 'Pizza Personal', 'Refresco 500ml', 'Menú Express del Día'],
        emptyTemplate: false,
      },
      {
        code: 'TRADITIONAL',
        title: 'Restaurante a la Carta',
        subtitle: 'Atención tradicional en salón, platos fuertes, recetas detalladas y menú ejecutivo.',
        sampleItems: ['Sopa de Maní', 'Bife Chorizo a la Carta', 'Postre de la Casa', 'Menú Ejecutivo del Día'],
        emptyTemplate: false,
      },
      {
        code: 'CAFE',
        title: 'Cafetería / Bar',
        subtitle: 'Cobro rápido en barra, bebidas calientes/frías, pastelería y snacks.',
        sampleItems: ['Café Especial Espresso', 'Sándwich Gourmet', 'Jugo Artesanal', 'Carta de Temporada'],
        emptyTemplate: false,
      },
      {
        code: 'EMPTY',
        title: 'Empezar en Blanco (Vacía)',
        subtitle: 'Sin catálogo ni menús de ejemplo: construye tu propia estructura desde cero.',
        sampleItems: [],
        emptyTemplate: true,
      },
    ],
  },
  {
    code: 'RETAIL',
    displayName: 'Tienda / Retail',
    description: 'Venta directa de productos por SKU, códigos de barras, packs y control directo de stock.',
    enabled: false,
    comingSoon: true,
    capabilities: {
      hasRecipes: false,
      hasDailyMenus: false,
      hasModifiers: false,
      hasServiceModalities: false,
      hasKitchenComanda: false,
      hasDirectInventory: true,
    },
    labels: {},
    defaultCancellationPolicy: 'RESTOCK_OR_DAMAGE',
    availableTemplates: [],
  },
  {
    code: 'GYM',
    displayName: 'Gimnasio / Fitness',
    description: 'Planes, membresías, control de acceso QR/CI, recepción en vivo y barra de suplementos.',
    enabled: true,
    comingSoon: false,
    capabilities: {
      hasRecipes: false,
      hasDailyMenus: false,
      hasModifiers: false,
      hasServiceModalities: false,
      hasKitchenComanda: false,
      hasDirectInventory: true,
      hasCustomers: true,
      hasSubscriptions: true,
      hasAccessControl: true,
    },
    labels: {
      sellableSingular: 'Plan / Producto',
      sellablePlural: 'Planes y Productos',
      catalogTitle: 'Planes y Tienda',
      orderSlipLabel: 'Comprobante',
      recipeLabel: 'Composición',
      ingredientPlural: 'Suplementos',
      menuPlural: 'Planes Vigentes',
    },
    defaultCancellationPolicy: 'NO_PHYSICAL_IMPACT',
    availableTemplates: [
      {
        code: 'GYM_STANDARD',
        title: 'Gimnasio / Club Fitness',
        subtitle: 'Planes de membresía (mensual/sesiones), directorio de socios QR/CI, recepción y barra de suplementos.',
        sampleItems: ['Mensualidad Full (Servicio)', 'Pase Diario (Servicio)', 'Agua Mineral 500ml', 'Plan Mensual Full'],
        emptyTemplate: false,
      },
      {
        code: 'EMPTY',
        title: 'Empezar en Blanco (Vacía)',
        subtitle: 'Sin planes ni catálogo inicial: construye tu estructura de socios y membresías desde cero.',
        sampleItems: [],
        emptyTemplate: true,
      },
    ],
  },
];

@Component({
  selector: 'app-onboarding',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, AuthShellComponent, IconComponent],
  templateUrl: './onboarding.component.html',
})
export class OnboardingComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly onboardingService = inject(OnboardingService);
  private readonly authService = inject(AuthService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly tourService = inject(OnboardingTourService);
  private readonly tenantBindingService = inject(TenantBindingService);
  private readonly verticalProfileService = inject(VerticalProfileService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly themeService = inject(ThemeService);

  readonly shellSteps: AuthShellStepItem[] = [
    { number: 1, title: 'Tu Cuenta', subtitle: 'Empresa y acceso' },
    { number: 2, title: 'Tu Rubro', subtitle: 'Tipo de negocio' },
    { number: 3, title: 'Plantilla', subtitle: 'Estructura y tema' },
  ];

  readonly paletteOptions: readonly {
    family: ThemeFamily;
    label: string;
    canvas: string;
    surface: string;
    border: string;
    primary: string;
    accent: string;
  }[] = [
    {
      family: 'tecton',
      label: 'Tecton',
      canvas: '#EEF2F7',
      surface: '#FFFFFF',
      border: '#D5DEE9',
      primary: '#5D87FF',
      accent: '#EA580C',
    },
    {
      family: 'forest',
      label: 'Forest',
      canvas: '#F4EAD5',
      surface: '#FCF8EE',
      border: '#D9CBAE',
      primary: '#1E3B2F',
      accent: '#B9382C',
    },
    {
      family: 'ocean',
      label: 'Océano',
      canvas: '#EDF4F7',
      surface: '#FFFFFF',
      border: '#CBDCE4',
      primary: '#0E7490',
      accent: '#EA580C',
    },
    {
      family: 'wine',
      label: 'Burdeos',
      canvas: '#F6F0F2',
      surface: '#FFFFFF',
      border: '#E0CFD4',
      primary: '#881337',
      accent: '#D97706',
    },
  ];

  readonly currentStep = signal<1 | 2 | 3>(1);
  readonly isEditingSlug = signal<boolean>(false);
  readonly slugManuallyEdited = signal<boolean>(false);
  readonly isCheckingSlug = signal<boolean>(false);
  readonly slugAvailable = signal<boolean | null>(null);
  readonly suggestedSlug = signal<string | null>(null);
  readonly showSlugTooltip = signal<boolean>(false);
  readonly showPassword = signal<boolean>(false);
  readonly showConfirmPassword = signal<boolean>(false);

  // Confirmación inline de contraseña (Paso 1) y resumen final inline (Paso 3)
  readonly isConfirmingPasswordInline = signal<boolean>(false);
  readonly passwordMismatchError = signal<boolean>(false);

  // Catálogo de rubros y plantillas
  readonly verticalOptions = signal<VerticalProfileDto[]>(FALLBACK_VERTICALS);
  readonly selectedVerticalCode = signal<string>('RESTAURANT');
  readonly selectedTemplate = signal<BusinessTemplate>('FAST_FOOD');

  // Confirmación inline de resumen (Paso 3 -> Provisión sin paso 4)
  readonly isConfirmingSummaryInline = signal<boolean>(false);

  // Estados de provisión y bienvenida
  readonly isSubmitting = signal<boolean>(false);
  readonly provisioningStage = signal<'idle' | 'loading' | 'welcome'>('idle');
  readonly errorMessage = signal<string | null>(null);
  readonly completedOnboarding = signal<OnboardingResultDto | null>(null);
  readonly completedCompanyName = signal<string>('');
  readonly completedUsername = signal<string>('');

  private welcomeRedirectTimer: ReturnType<typeof setTimeout> | null = null;

  readonly step1Form = this.fb.group({
    legalName: ['', [Validators.required, Validators.minLength(2)]],
    slug: ['', [Validators.required, Validators.minLength(2), Validators.pattern(/^[a-z0-9-]+$/)]],
    username: ['admin', [Validators.required, Validators.minLength(3)]],
    password: ['', [Validators.required, Validators.minLength(6)]],
  });

  readonly confirmPasswordControl = this.fb.control('', [Validators.required]);

  readonly selectedVerticalProfile = computed<VerticalProfileDto>(
    () =>
      this.verticalOptions().find((v) => v.code === this.selectedVerticalCode()) ??
      this.verticalOptions()[0]
  );

  readonly availableTemplates = computed<VerticalTemplateOptionDto[]>(() => {
    const profile = this.selectedVerticalProfile();
    if (profile?.availableTemplates && profile.availableTemplates.length > 0) {
      return profile.availableTemplates;
    }
    return FALLBACK_VERTICALS[0].availableTemplates;
  });

  readonly selectedTemplateInfo = computed<VerticalTemplateOptionDto>(
    () =>
      this.availableTemplates().find((t) => t.code === this.selectedTemplate()) ??
      this.availableTemplates()[0]
  );

  ngOnInit(): void {
    this.destroyRef.onDestroy(() => {
      if (this.welcomeRedirectTimer) {
        clearTimeout(this.welcomeRedirectTimer);
      }
    });

    this.step1Form.controls.password.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.passwordMismatchError.set(false);
      });

    this.onboardingService
      .listPublicVerticals()
      .pipe(
        catchError(() => of(FALLBACK_VERTICALS)),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((verticals) => {
        if (verticals && verticals.length > 0) {
          this.verticalOptions.set(verticals);
        }
      });

    // Inferencia reactiva de slug a partir del nombre de la empresa
    this.step1Form.controls.legalName.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((legalNameVal) => {
        if (!this.slugManuallyEdited()) {
          const generated = this.slugify(legalNameVal ?? '');
          this.step1Form.controls.slug.setValue(generated, { emitEvent: true });
        }
      });

    // Validación asíncrona de disponibilidad de slug
    this.step1Form.controls.slug.valueChanges
      .pipe(
        debounceTime(300),
        distinctUntilChanged(),
        filter((val): val is string => !!val && val.trim().length >= 2),
        switchMap((slugVal) => {
          this.isCheckingSlug.set(true);
          return this.onboardingService.checkSlugAvailability(slugVal.trim()).pipe(
            catchError(() =>
              of<CheckAvailabilityResultDto>({
                available: true,
                suggestedSlug: null,
                suggestedAlternative: null,
              })
            )
          );
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((result) => {
        this.isCheckingSlug.set(false);
        const isAvail = result.slugAvailable ?? result.available;
        this.slugAvailable.set(isAvail);
        this.suggestedSlug.set(
          !isAvail ? (result.suggestedSlug || result.suggestedAlternative || null) : null
        );
      });
  }

  slugify(text: string): string {
    return text
      .toLowerCase()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/[^a-z0-9\s-]/g, '')
      .trim()
      .replace(/\s+/g, '-')
      .replace(/-+/g, '-');
  }

  toggleSlugEdit(): void {
    this.isEditingSlug.update((editing) => !editing);
  }

  onSlugInput(): void {
    this.slugManuallyEdited.set(true);
    const current = this.step1Form.controls.slug.value ?? '';
    const sanitized = this.slugify(current);
    if (sanitized !== current) {
      this.step1Form.controls.slug.setValue(sanitized);
    }
    this.triggerImmediateSlugCheck(sanitized);
  }

  triggerImmediateSlugCheck(slugVal: string): void {
    const clean = slugVal.trim();
    if (clean.length < 2) {
      this.slugAvailable.set(null);
      this.suggestedSlug.set(null);
      return;
    }
    this.isCheckingSlug.set(true);
    this.onboardingService
      .checkSlugAvailability(clean)
      .pipe(
        catchError(() =>
          of<CheckAvailabilityResultDto>({
            available: true,
            suggestedSlug: null,
            suggestedAlternative: null,
          })
        ),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((res) => {
        this.isCheckingSlug.set(false);
        const isAvail = res.slugAvailable ?? res.available;
        this.slugAvailable.set(isAvail);
        this.suggestedSlug.set(
          !isAvail ? (res.suggestedSlug || res.suggestedAlternative || null) : null
        );
      });
  }

  applySuggestedSlug(): void {
    const suggested = this.suggestedSlug();
    if (suggested) {
      this.slugManuallyEdited.set(true);
      this.step1Form.controls.slug.setValue(suggested);
      this.slugAvailable.set(true);
      this.suggestedSlug.set(null);
    }
  }

  toggleSlugTooltip(): void {
    this.showSlugTooltip.update((v) => !v);
  }

  togglePasswordVisibility(): void {
    this.showPassword.update((v) => !v);
  }

  toggleConfirmPasswordVisibility(): void {
    this.showConfirmPassword.update((v) => !v);
  }

  // Paso 1 -> Confirmación inline de contraseña -> Paso 2
  requestStep1Advance(): void {
    if (this.step1Form.invalid || this.slugAvailable() === false) {
      this.step1Form.markAllAsTouched();
      return;
    }
    this.errorMessage.set(null);

    if (!this.isConfirmingPasswordInline()) {
      this.passwordMismatchError.set(false);
      this.confirmPasswordControl.reset('');
      this.showConfirmPassword.set(false);
      this.isConfirmingPasswordInline.set(true);
      return;
    }

    this.confirmPasswordAndAdvance();
  }

  cancelInlinePasswordConfirm(): void {
    this.isConfirmingPasswordInline.set(false);
    this.passwordMismatchError.set(false);
    this.confirmPasswordControl.reset('');
  }

  confirmPasswordAndAdvance(): void {
    const password = this.step1Form.controls.password.value ?? '';
    const confirm = this.confirmPasswordControl.value ?? '';
    if (!confirm || password !== confirm) {
      this.confirmPasswordControl.markAsTouched();
      this.passwordMismatchError.set(true);
      return;
    }
    this.passwordMismatchError.set(false);
    this.isConfirmingPasswordInline.set(false);
    this.currentStep.set(2);
  }

  selectVertical(vertical: VerticalProfileDto): void {
    if (!vertical.enabled || vertical.comingSoon) {
      return;
    }
    this.selectedVerticalCode.set(vertical.code);
    const defaultTpl = vertical.availableTemplates?.[0]?.code;
    if (defaultTpl) {
      this.selectedTemplate.set(defaultTpl as BusinessTemplate);
    }
  }

  selectTemplate(templateCode: string): void {
    this.selectedTemplate.set(templateCode as BusinessTemplate);
  }

  nextStep(): void {
    const current = this.currentStep();
    if (current === 1) {
      this.requestStep1Advance();
    } else if (current === 2) {
      if (!this.selectedVerticalProfile().enabled) {
        return;
      }
      this.errorMessage.set(null);
      this.currentStep.set(3);
    }
  }

  prevStep(): void {
    const current = this.currentStep();
    if (current === 2) {
      this.isConfirmingSummaryInline.set(false);
      this.currentStep.set(1);
    } else if (current === 3) {
      if (this.isConfirmingSummaryInline()) {
        this.isConfirmingSummaryInline.set(false);
      } else {
        this.currentStep.set(2);
      }
    }
  }

  openSummaryInline(): void {
    if (this.step1Form.invalid) {
      this.currentStep.set(1);
      this.step1Form.markAllAsTouched();
      return;
    }
    this.errorMessage.set(null);
    this.isConfirmingSummaryInline.set(true);
  }

  closeSummaryInline(): void {
    this.isConfirmingSummaryInline.set(false);
  }

  confirmAndSubmitOnboarding(): void {
    if (this.isSubmitting() || this.step1Form.invalid) {
      return;
    }

    this.isSubmitting.set(true);
    this.isConfirmingSummaryInline.set(false);
    this.provisioningStage.set('loading');
    this.errorMessage.set(null);

    const s1 = this.step1Form.getRawValue();
    const template = this.selectedTemplate();
    const browserTimezone = this.resolveBrowserTimezone();

    const payload: OnboardingRequest = {
      company: {
        legalName: (s1.legalName ?? '').trim(),
        slug: (s1.slug ?? '').trim(),
      },
      branch: {
        timezone: browserTimezone,
        currency: 'BOB',
      },
      businessVertical: this.selectedVerticalCode(),
      businessTemplate: template,
      includeDemoCatalog: template !== 'EMPTY',
      adminUser: {
        username: (s1.username ?? '').trim(),
        password: s1.password ?? '',
      },
      defaultTheme: this.themeService.activeThemeId(),
    };

    this.onboardingService.registerOnboarding(payload).subscribe({
      next: (result) => {
        const commercialName = payload.company.legalName;
        this.tenantBindingService.saveBoundTenant({
          slug: result.slug,
          commercialName,
          logoUrl: null,
        });
        this.authService.establishSessionFromOnboarding(result);

        const showWelcome = (): void => {
          this.isSubmitting.set(false);
          this.completedOnboarding.set(result);
          this.completedCompanyName.set(commercialName);
          this.completedUsername.set(result.user?.username || payload.adminUser.username);
          this.provisioningStage.set('welcome');
          this.welcomeRedirectTimer = setTimeout(() => {
            this.enterApplication();
          }, 1100);
        };

        this.verticalProfileService.loadProfile().subscribe({
          next: () => {
            this.branchContextService.loadBranches(result.branchId).subscribe({
              next: showWelcome,
              error: showWelcome,
            });
          },
          error: () => {
            this.branchContextService.loadBranches(result.branchId).subscribe({
              next: showWelcome,
              error: showWelcome,
            });
          },
        });
      },
      error: (err: unknown) => {
        this.isSubmitting.set(false);
        this.provisioningStage.set('idle');
        if (err instanceof HttpErrorResponse) {
          if (err.error && typeof err.error === 'object') {
            const problem = err.error as ProblemDetail;
            this.errorMessage.set(
              problem.detail ||
                problem.title ||
                'No se pudo completar el registro de la empresa. Verifique los datos.'
            );
          } else {
            this.errorMessage.set('Error en el servidor al procesar el alta de la empresa.');
          }
        } else {
          this.errorMessage.set('Ocurrió un error inesperado al crear la empresa.');
        }
      },
    });
  }

  enterApplication(): void {
    if (this.welcomeRedirectTimer) {
      clearTimeout(this.welcomeRedirectTimer);
      this.welcomeRedirectTimer = null;
    }
    this.tourService.startTour();
    this.router.navigate(['/pos']);
  }

  selectThemeFamily(family: ThemeFamily): void {
    this.themeService.setThemeFamily(family);
  }

  setThemeMode(dark: boolean): void {
    this.themeService.setTheme(dark);
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }

  clearError(): void {
    this.errorMessage.set(null);
  }

  private resolveBrowserTimezone(): string {
    try {
      const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
      return tz && tz.trim().length > 0 ? tz : 'America/La_Paz';
    } catch {
      return 'America/La_Paz';
    }
  }
}

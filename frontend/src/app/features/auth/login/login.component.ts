import { Component, DestroyRef, OnInit, computed, inject, isDevMode, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, of } from 'rxjs';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NavigationRegistryService } from '../../../core/services/navigation-registry.service';
import { ThemeService } from '../../../core/services/theme.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import { resolveMediaUrl } from '../../../core/config/runtime-env';
import { ProblemDetail } from '../../../core/models/auth.models';
import { BoundTenantInfo, TenantBindingService } from '../tenant-binding.service';
import { AuthShellComponent } from '../auth-shell/auth-shell.component';
import { IconComponent } from '../../../shared/components/ui';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, AuthShellComponent, IconComponent],
  templateUrl: './login.component.html',
})
export class LoginComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly tenantBindingService = inject(TenantBindingService);
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  private readonly navigationRegistry = inject(NavigationRegistryService, { optional: true });
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly themeService = inject(ThemeService);

  readonly showDemoShortcuts = signal<boolean>(isDevMode());
  readonly isLoading = signal<boolean>(false);
  readonly isResolvingTenant = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly showPassword = signal<boolean>(false);
  readonly boundTenant = signal<BoundTenantInfo | null>(null);
  readonly logoLoadFailed = signal<boolean>(false);

  readonly resolvedLogoUrl = computed(() => {
    if (this.logoLoadFailed()) {
      return null;
    }
    return resolveMediaUrl(this.boundTenant()?.logoUrl ?? null);
  });

  readonly loginForm = this.fb.group({
    tenantIdentifier: [this.showDemoShortcuts() ? 'demo-restaurant' : '', [Validators.required, Validators.minLength(2)]],
    login: ['', [Validators.required, Validators.minLength(3)]],
    password: ['', [Validators.required, Validators.minLength(4)]],
  });

  ngOnInit(): void {
    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const querySlug = (params.get('empresa') || params.get('tenant') || '').trim();
        if (querySlug.length > 0) {
          this.resolveTenantFromQueryParam(querySlug);
          return;
        }

        const storedTenant = this.tenantBindingService.getBoundTenant();
        if (storedTenant) {
          this.applyBoundTenant(storedTenant);
        }
      });
  }

  private resolveTenantFromQueryParam(slug: string): void {
    this.isResolvingTenant.set(true);
    this.errorMessage.set(null);

    this.tenantBindingService
      .fetchPublicTenant(slug)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (meta) => {
          this.isResolvingTenant.set(false);
          if (!meta || !meta.active) {
            this.boundTenant.set(null);
            this.loginForm.patchValue({ tenantIdentifier: '' });
            this.errorMessage.set('La empresa solicitada no existe o está inactiva. Ingresa el identificador manualmente.');
            return;
          }
          const bound = this.tenantBindingService.saveBoundTenant({
            slug: meta.slug,
            commercialName: meta.commercialName,
            logoUrl: meta.logoUrl ?? null,
          });
          this.applyBoundTenant(bound);
        },
        error: () => {
          this.isResolvingTenant.set(false);
          this.boundTenant.set(null);
          this.loginForm.patchValue({ tenantIdentifier: '' });
          this.errorMessage.set('No se encontró la empresa indicada en el enlace. Ingresa el identificador manualmente.');
        },
      });
  }

  private applyBoundTenant(tenant: BoundTenantInfo): void {
    this.boundTenant.set(tenant);
    this.logoLoadFailed.set(false);
    this.loginForm.patchValue({ tenantIdentifier: tenant.slug });
  }

  changeTenant(): void {
    this.tenantBindingService.clearBoundTenant();
    this.boundTenant.set(null);
    this.logoLoadFailed.set(false);
    this.errorMessage.set(null);
    this.loginForm.controls.tenantIdentifier.setValue('');
    this.loginForm.controls.tenantIdentifier.markAsUntouched();

    const hasQuerySlug =
      this.route.snapshot.queryParamMap.has('empresa') ||
      this.route.snapshot.queryParamMap.has('tenant');
    if (hasQuerySlug) {
      this.router.navigate([], {
        relativeTo: this.route,
        queryParams: { empresa: null, tenant: null },
        queryParamsHandling: 'merge',
        replaceUrl: true,
      });
    }
  }

  onLogoError(): void {
    this.logoLoadFailed.set(true);
  }

  onSubmit(): void {
    if (this.loginForm.invalid || this.isLoading()) {
      this.loginForm.markAllAsTouched();
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const formValue = this.loginForm.getRawValue();
    const tenantIdentifierValue = (formValue.tenantIdentifier ?? '').trim();
    const loginValue = (formValue.login ?? '').trim();
    const passwordValue = formValue.password ?? '';

    this.authService.login(loginValue, passwordValue, tenantIdentifierValue).subscribe({
      next: (response) => {
        if (!this.boundTenant()) {
          const resolvedSlug = (response.user.tenantSlug || tenantIdentifierValue).trim();
          if (resolvedSlug.length > 0) {
            this.tenantBindingService.saveBoundTenant({
              slug: resolvedSlug,
              commercialName: resolvedSlug,
              logoUrl: null,
            });
          }
        }
        forkJoin({
          branches: this.branchContextService.loadBranches().pipe(catchError(() => of([]))),
          profile: this.verticalProfileService
            ? this.verticalProfileService.loadProfile().pipe(catchError(() => of(null)))
            : of(null),
        }).subscribe({
          next: () => {
            this.isLoading.set(false);
            this.navigatePostLogin(response.user.mustChangePassword);
          },
          error: () => {
            this.isLoading.set(false);
            this.navigatePostLogin(response.user.mustChangePassword);
          },
        });
      },
      error: (error: unknown) => {
        this.isLoading.set(false);
        if (error instanceof HttpErrorResponse) {
          if (error.error && typeof error.error === 'object') {
            const problem = error.error as ProblemDetail;
            this.errorMessage.set(
              problem.detail || problem.title || 'Credenciales inválidas. Por favor verifique sus datos.'
            );
          } else if (error.status === 401) {
            this.errorMessage.set('Empresa, usuario o contraseña incorrectos.');
          } else if (error.status === 0) {
            this.errorMessage.set('No se pudo conectar con el servidor backend.');
          } else {
            this.errorMessage.set('Error en el servidor al intentar iniciar sesión.');
          }
        } else {
          this.errorMessage.set('Ocurrió un error inesperado al iniciar sesión.');
        }
      },
    });
  }

  private navigatePostLogin(mustChangePassword?: boolean): void {
    if (mustChangePassword) {
      this.router.navigate(['/profile']);
      return;
    }
    const targetRoute = this.navigationRegistry?.resolvePostLoginRoute() ?? '/apps';
    this.router.navigate([targetRoute]);
  }

  fillDemoAdmin(): void {
    this.loginForm.patchValue({
      tenantIdentifier: 'demo-restaurant',
      login: 'admin',
      password: 'admin123',
    });
    this.errorMessage.set(null);
  }

  fillDemoCashier(): void {
    this.loginForm.patchValue({
      tenantIdentifier: 'demo-restaurant',
      login: 'cajero1',
      password: 'cajero123',
    });
    this.errorMessage.set(null);
  }

  fillBurgerStationAdmin(): void {
    this.loginForm.patchValue({
      tenantIdentifier: 'burger-station',
      login: 'admin_burger',
      password: 'burger123',
    });
    this.errorMessage.set(null);
  }

  fillBurgerStationCashier(): void {
    this.loginForm.patchValue({
      tenantIdentifier: 'burger-station',
      login: 'cajero_burger',
      password: 'burger123',
    });
    this.errorMessage.set(null);
  }

  fillBellaItaliaAdmin(): void {
    this.loginForm.patchValue({
      tenantIdentifier: 'bella-italia',
      login: 'admin_italia',
      password: 'italia123',
    });
    this.errorMessage.set(null);
  }

  fillBellaItaliaCashier(): void {
    this.loginForm.patchValue({
      tenantIdentifier: 'bella-italia',
      login: 'cajero_italia',
      password: 'italia123',
    });
    this.errorMessage.set(null);
  }

  togglePasswordVisibility(): void {
    this.showPassword.update((val) => !val);
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }

  clearError(): void {
    this.errorMessage.set(null);
  }
}

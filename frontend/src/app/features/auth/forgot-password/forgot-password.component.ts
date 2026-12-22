import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../../core/services/auth.service';
import { ProblemDetail } from '../../../core/models/auth.models';
import { AuthShellComponent } from '../auth-shell/auth-shell.component';
import { BoundTenantInfo, TenantBindingService } from '../tenant-binding.service';
import { IconComponent } from '../../../shared/components/ui';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, AuthShellComponent, IconComponent],
  templateUrl: './forgot-password.component.html',
})
export class ForgotPasswordComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly tenantBindingService = inject(TenantBindingService);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);

  readonly isLoading = signal<boolean>(false);
  readonly submitted = signal<boolean>(false);
  readonly submittedMessage = signal<string>('');
  readonly errorMessage = signal<string | null>(null);
  readonly boundTenant = signal<BoundTenantInfo | null>(null);

  readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email, Validators.maxLength(120)]],
    tenantIdentifier: ['', [Validators.maxLength(60)]],
  });

  ngOnInit(): void {
    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const querySlug = (params.get('empresa') || params.get('tenant') || '').trim();
        if (querySlug.length > 0) {
          this.form.patchValue({ tenantIdentifier: querySlug });
          const stored = this.tenantBindingService.getBoundTenant();
          if (stored && stored.slug.toLowerCase() === querySlug.toLowerCase()) {
            this.boundTenant.set(stored);
          } else {
            this.boundTenant.set({ slug: querySlug, commercialName: querySlug });
          }
          return;
        }

        const storedTenant = this.tenantBindingService.getBoundTenant();
        if (storedTenant) {
          this.boundTenant.set(storedTenant);
          this.form.patchValue({ tenantIdentifier: storedTenant.slug });
        } else {
          this.boundTenant.set(null);
        }
      });
  }

  onSubmit(): void {
    if (this.form.invalid || this.isLoading()) {
      this.form.markAllAsTouched();
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const { email, tenantIdentifier } = this.form.getRawValue();
    this.authService.requestPasswordReset(email ?? '', tenantIdentifier ?? '').subscribe({
      next: (response) => {
        this.isLoading.set(false);
        this.submitted.set(true);
        this.submittedMessage.set(
          response.message ||
            'Si el correo ingresado está asociado a una cuenta activa, recibirás instrucciones para restablecer tu contraseña.'
        );
      },
      error: (error: unknown) => {
        this.isLoading.set(false);
        if (error instanceof HttpErrorResponse) {
          const problem = error.error as ProblemDetail | null;
          if (problem && typeof problem === 'object' && problem.detail) {
            this.errorMessage.set(problem.detail);
            return;
          }
          if (error.status === 429) {
            this.errorMessage.set('Has realizado demasiadas solicitudes. Intenta nuevamente en unos minutos.');
            return;
          }
          if (error.status === 0) {
            this.errorMessage.set('No se pudo conectar con el servidor. Verifica tu conexión.');
            return;
          }
        }
        this.errorMessage.set('No pudimos procesar tu solicitud en este momento. Intenta nuevamente.');
      },
    });
  }

  resetView(): void {
    this.submitted.set(false);
    this.submittedMessage.set('');
    this.errorMessage.set(null);
  }
}

import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../../core/services/auth.service';
import { ProblemDetail } from '../../../core/models/auth.models';
import { AuthShellComponent } from '../auth-shell/auth-shell.component';
import { IconComponent } from '../../../shared/components/ui';

function passwordMatchValidator(group: AbstractControl): ValidationErrors | null {
  const password = group.get('newPassword')?.value;
  const confirm = group.get('confirmPassword')?.value;
  if (!password || !confirm) {
    return null;
  }
  return password === confirm ? null : { passwordMismatch: true };
}

@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, AuthShellComponent, IconComponent],
  templateUrl: './reset-password.component.html',
})
export class ResetPasswordComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);

  readonly token = signal<string>('');
  readonly isLoading = signal<boolean>(false);
  readonly completed = signal<boolean>(false);
  readonly successMessage = signal<string>('');
  readonly tenantSlug = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly showPassword = signal<boolean>(false);
  readonly showConfirmPassword = signal<boolean>(false);

  readonly form = this.fb.group(
    {
      newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]],
      confirmPassword: ['', [Validators.required]],
    },
    { validators: passwordMatchValidator }
  );

  ngOnInit(): void {
    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const raw = (params.get('token') ?? '').trim();
        this.token.set(raw);
      });
  }

  onSubmit(): void {
    const activeToken = this.token();
    if (!activeToken || this.form.invalid || this.isLoading()) {
      this.form.markAllAsTouched();
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const newPassword = this.form.controls.newPassword.value ?? '';
    this.authService.confirmPasswordReset(activeToken, newPassword).subscribe({
      next: (response) => {
        this.isLoading.set(false);
        this.completed.set(true);
        this.successMessage.set(
          response.message || 'Tu contraseña ha sido actualizada exitosamente.'
        );
        this.tenantSlug.set(response.tenantSlug ?? null);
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
            this.errorMessage.set('Has realizado demasiados intentos. Espera un momento e intenta otra vez.');
            return;
          }
          if (error.status === 0) {
            this.errorMessage.set('No se pudo conectar con el servidor.');
            return;
          }
        }
        this.errorMessage.set('El enlace es inválido o ha expirado. Solicita uno nuevo.');
      },
    });
  }

  togglePasswordVisibility(): void {
    this.showPassword.update((val) => !val);
  }

  toggleConfirmPasswordVisibility(): void {
    this.showConfirmPassword.update((val) => !val);
  }
}

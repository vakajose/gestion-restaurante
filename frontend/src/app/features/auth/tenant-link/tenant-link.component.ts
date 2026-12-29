import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TenantBindingService } from '../tenant-binding.service';

@Component({
  selector: 'app-tenant-link',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="min-h-screen flex items-center justify-center bg-lightprimary dark:bg-dark text-bodytext dark:text-darklink p-4">
      <div class="card max-w-md w-full bg-white dark:bg-darkcard shadow-md rounded-md p-8 border border-border dark:border-darkborder text-center space-y-4">
        @if (isLoading()) {
          <div class="w-12 h-12 rounded-full border-4 border-primary/20 border-t-primary animate-spin mx-auto" aria-hidden="true"></div>
          <h1 class="text-lg font-bold text-link dark:text-white">Conectando con tu restaurante...</h1>
          <p class="text-xs text-bodytext dark:text-darklink">
            Preparando el acceso directo para este dispositivo.
          </p>
        } @else if (errorMessage()) {
          <div class="w-12 h-12 rounded-full bg-lighterror text-error flex items-center justify-center text-xl mx-auto" aria-hidden="true">
            ⚠️
          </div>
          <h1 class="text-lg font-bold text-link dark:text-white" data-testid="tenant-link-error-title">
            Enlace de empresa no disponible
          </h1>
          <p class="text-xs text-bodytext dark:text-darklink" data-testid="tenant-link-error-msg">
            {{ errorMessage() }}
          </p>
          <a
            routerLink="/login"
            data-testid="tenant-link-manual-login-btn"
            class="btn w-full py-2.5 inline-flex items-center justify-center font-semibold text-sm"
          >
            Ir al inicio de sesión manual
          </a>
        }
      </div>
    </div>
  `,
})
export class TenantLinkComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly tenantBindingService = inject(TenantBindingService);
  private readonly destroyRef = inject(DestroyRef);

  readonly isLoading = signal<boolean>(true);
  readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.route.paramMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const slug = (params.get('slug') ?? '').trim();
        if (!slug) {
          this.isLoading.set(false);
          this.errorMessage.set('No se proporcionó un identificador de restaurante válido.');
          return;
        }

        this.isLoading.set(true);
        this.errorMessage.set(null);

        this.tenantBindingService
          .fetchPublicTenant(slug)
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: (meta) => {
              if (!meta || !meta.active) {
                this.isLoading.set(false);
                this.errorMessage.set('El restaurante solicitado no existe o se encuentra inactivo.');
                return;
              }
              this.tenantBindingService.saveBoundTenant({
                slug: meta.slug,
                commercialName: meta.commercialName,
                logoUrl: meta.logoUrl ?? null,
              });
              this.router.navigate(['/login'], { replaceUrl: true });
            },
            error: () => {
              this.isLoading.set(false);
              this.errorMessage.set(
                'No pudimos encontrar el restaurante en este enlace o el negocio está inactivo.'
              );
            },
          });
      });
  }
}

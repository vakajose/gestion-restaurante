import { Component, computed, inject, input, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { TenantBindingService } from '../tenant-binding.service';
import { buildQrSvgString, generateQrCode } from '../qr-code.util';

@Component({
  selector: 'app-tenant-access-card',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div
      data-testid="tenant-access-card"
      class="card bg-white dark:bg-darkcard p-5 sm:p-6 rounded-md shadow-md dark:shadow-dark-md border border-border dark:border-darkborder space-y-5"
    >
      <div class="flex items-start justify-between gap-3 border-b border-border dark:border-darkborder pb-3">
        <div>
          <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-lightsuccess text-success mb-1.5">
            <span>🔗</span>
            <span>Acceso Transparente Activado</span>
          </span>
          <h2 class="text-base sm:text-lg font-bold text-link dark:text-white">
            Enlace Directo para {{ commercialName() }}
          </h2>
          <p class="text-xs text-bodytext dark:text-darklink mt-0.5">
            Comparte este enlace o código QR con tu equipo para entrar directo sin recordar el identificador de empresa.
          </p>
        </div>
      </div>

      <!-- 1. URL de acceso directo + botón Copiar -->
      <div class="space-y-1.5">
        <p class="block text-[11px] font-semibold uppercase tracking-wider text-link dark:text-darklink">
          URL de acceso directo
        </p>
        <div class="flex flex-col sm:flex-row items-stretch sm:items-center gap-2">
          <div
            data-testid="direct-access-url"
            class="flex-1 px-3 py-2 rounded-md bg-lightgray dark:bg-dark border border-border dark:border-darkborder font-mono text-xs text-link dark:text-white break-all select-all"
          >
            {{ directAccessUrl() }}
          </div>
          <button
            type="button"
            data-testid="copy-direct-url-btn"
            (click)="copyDirectUrl()"
            class="px-4 py-2 rounded-md bg-primary hover:bg-primaryemphasis text-white text-xs font-semibold transition-colors shrink-0 cursor-pointer"
          >
            {{ copied() ? '✓ URL Copiada' : '📋 Copiar URL' }}
          </button>
        </div>
        @if (copied()) {
          <p data-testid="copy-url-feedback" class="text-[11px] font-semibold text-success">
            Enlace copiado al portapapeles. Compártelo por WhatsApp o guárdalo en tus dispositivos.
          </p>
        }
      </div>

      <!-- 2. Código QR SVG + 3. Slug de respaldo -->
      <div class="grid grid-cols-1 sm:grid-cols-12 gap-4 items-center p-4 rounded-md bg-lightgray/60 dark:bg-dark border border-border dark:border-darkborder">
        <div class="sm:col-span-5 flex flex-col items-center gap-2">
          <div class="p-2.5 bg-white rounded-md border border-border shadow-xs inline-block">
            <svg
              data-testid="tenant-qr-svg"
              xmlns="http://www.w3.org/2000/svg"
              [attr.viewBox]="qrData().viewBox"
              class="w-36 h-36"
              shape-rendering="crispEdges"
              role="img"
              [attr.aria-label]="'Código QR de acceso directo para ' + commercialName()"
            >
              <rect width="100%" height="100%" fill="#ffffff" />
              <path [attr.d]="qrData().pathData" fill="#111827" />
            </svg>
          </div>
          <button
            type="button"
            data-testid="download-qr-btn"
            (click)="downloadQrSvg()"
            class="text-xs font-semibold text-primary hover:underline cursor-pointer"
          >
            ⬇️ Descargar QR (SVG)
          </button>
        </div>

        <div class="sm:col-span-7 space-y-3 text-xs">
          <div>
            <p class="font-bold text-link dark:text-white">Escanea desde el celular o tablet</p>
            <p class="text-bodytext dark:text-darklink mt-0.5">
              Cualquier cajero u operador que escanee este QR vinculará su dispositivo automáticamente a <strong>{{ commercialName() }}</strong>.
            </p>
          </div>

          <div class="p-2.5 rounded bg-white dark:bg-darkcard border border-border dark:border-darkborder">
            <span class="block text-[10px] font-semibold uppercase tracking-wider text-bodytext dark:text-darklink">
              Identificador de respaldo (Slug)
            </span>
            <code data-testid="backup-slug-value" class="text-xs font-mono font-bold text-primary">
              {{ slug() }}
            </code>
            <p class="text-[11px] text-bodytext dark:text-darklink mt-0.5">
              Úsalo solo si necesitas iniciar sesión manualmente en un equipo nuevo.
            </p>
          </div>
        </div>
      </div>

      <!-- 4. Guía de Marcador / Favorito y Agregar a pantalla de inicio -->
      <div
        data-testid="install-bookmark-guide"
        class="p-3.5 rounded-md bg-lightprimary/50 dark:bg-dark border border-primary/20 space-y-2 text-xs"
      >
        <p class="font-bold text-link dark:text-white flex items-center gap-1.5">
          <span>⭐</span>
          <span>Recomendación para acceso instantáneo cada día</span>
        </p>
        <ul class="space-y-1 text-bodytext dark:text-darklink list-disc list-inside">
          <li>
            <strong>En computadora:</strong> Guarda el acceso como <strong>Marcador / Favorito</strong> presionando <kbd class="px-1.5 py-0.5 rounded bg-white dark:bg-darkcard border border-border text-[10px] font-mono">Ctrl+D</kbd> (o <kbd class="px-1.5 py-0.5 rounded bg-white dark:bg-darkcard border border-border text-[10px] font-mono">⌘+D</kbd> en Mac).
          </li>
          <li>
            <strong>En celular o tablet:</strong> Abre el menú del navegador y elige <strong>Agregar a pantalla de inicio</strong> para usarlo como app.
          </li>
        </ul>

        @if (tenantBindingService.canInstallPwa()) {
          <div class="pt-1">
            <button
              type="button"
              data-testid="pwa-install-btn"
              (click)="installPwa()"
              class="px-3.5 py-2 rounded-md bg-primary hover:bg-primaryemphasis text-white text-xs font-semibold transition-colors cursor-pointer"
            >
              📲 Agregar a pantalla de inicio ahora
            </button>
          </div>
        }
      </div>

      <ng-content></ng-content>
    </div>
  `,
})
export class TenantAccessCardComponent {
  readonly tenantBindingService = inject(TenantBindingService);

  readonly slug = input.required<string>();
  readonly commercialName = input.required<string>();
  readonly logoUrl = input<string | null>(null);

  readonly copied = signal<boolean>(false);

  readonly directAccessUrl = computed(() =>
    this.tenantBindingService.buildDirectAccessUrl(this.slug())
  );

  readonly qrData = computed(() => generateQrCode(this.directAccessUrl()));

  async copyDirectUrl(): Promise<void> {
    const url = this.directAccessUrl();
    try {
      if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(url);
      } else if (typeof document !== 'undefined') {
        const textarea = document.createElement('textarea');
        textarea.value = url;
        textarea.style.position = 'fixed';
        textarea.style.opacity = '0';
        document.body.appendChild(textarea);
        textarea.select();
        document.execCommand('copy');
        document.body.removeChild(textarea);
      }
      this.copied.set(true);
      setTimeout(() => this.copied.set(false), 2500);
    } catch {
      this.copied.set(false);
    }
  }

  downloadQrSvg(): void {
    if (typeof document === 'undefined' || typeof URL === 'undefined') {
      return;
    }
    const svg = buildQrSvgString(this.directAccessUrl());
    const blob = new Blob([svg], { type: 'image/svg+xml;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `qr-acceso-${this.slug().trim() || 'restaurante'}.svg`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  }

  async installPwa(): Promise<void> {
    await this.tenantBindingService.promptInstallPwa();
  }
}

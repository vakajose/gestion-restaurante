import { Component, OnDestroy, computed, effect, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RightSidebarService } from '../../../../core/services/right-sidebar.service';
import { LiveAttendanceSseService } from '../../../../core/services/live-attendance-sse.service';
import { AccessControlService } from '../../../../core/services/access-control.service';
import { BranchContextService } from '../../../../core/services/branch-context.service';
import { resolveMediaUrl } from '../../../../core/config/runtime-env';
import { IconComponent } from '../icon/icon.component';

/**
 * Barra lateral derecha 100vh de Ingresos en Vivo (SSE en tiempo real + feed inicial).
 * Mutuamente excluyente con ProductTourComponent mediante RightSidebarService.
 */
@Component({
  selector: 'app-live-attendance-sidebar',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    @if (rightSidebarService.isLiveAttendanceOpen()) {
      <aside
        data-testid="live-attendance-sidebar"
        role="complementary"
        aria-label="Ingresos en Vivo"
        class="fixed inset-y-0 right-0 z-40 w-full max-w-[340px] lg:static lg:inset-auto lg:h-screen lg:w-[320px] xl:w-[340px] lg:max-w-none lg:shrink-0 lg:shadow-none bg-surface dark:bg-dark border-l border-border dark:border-darkborder shadow-2xl flex flex-col overflow-hidden tecton-drawer-push"
      >
        <header class="px-5 py-4 bg-gradient-to-r from-primary to-secondary text-white shrink-0">
          <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
              <span class="inline-flex items-center gap-1.5 text-[11px] uppercase font-bold tracking-wider bg-white/20 px-2.5 py-0.5 rounded-full">
                <span
                  class="w-2 h-2 rounded-full"
                  [class.bg-emerald-300]="sseService.connectionState() === 'connected'"
                  [class.animate-pulse]="sseService.connectionState() === 'connected'"
                  [class.bg-amber-300]="sseService.connectionState() === 'connecting' || sseService.connectionState() === 'reconnecting'"
                  [class.bg-rose-300]="sseService.connectionState() === 'error' || sseService.connectionState() === 'idle'"
                ></span>
                {{ statusLabel() }}
              </span>
              <h2 class="text-base font-bold leading-snug mt-1.5 text-white">
                Ingresos en Vivo
              </h2>
              <p class="text-[12px] text-white/85 mt-0.5">
                {{ branchContextService.activeBranch()?.name || 'Sucursal activa' }} · Hoy:
                <strong data-testid="live-attendance-today-count">{{ todayCount() }}</strong>
              </p>
            </div>

            <div class="flex items-center gap-1 shrink-0">
              <button
                type="button"
                data-testid="live-attendance-refresh-btn"
                (click)="refreshSnapshot()"
                class="p-1.5 rounded-md text-white/85 hover:text-white hover:bg-white/15 transition-colors cursor-pointer"
                title="Recargar últimos ingresos"
                aria-label="Recargar últimos ingresos"
              >
                <app-icon name="refresh" size="sm"></app-icon>
              </button>
              <button
                type="button"
                data-testid="live-attendance-close-btn"
                (click)="rightSidebarService.close('live-attendance')"
                class="p-1.5 rounded-md text-white/85 hover:text-white hover:bg-white/15 transition-colors cursor-pointer"
                title="Cerrar panel"
                aria-label="Cerrar ingresos en vivo"
              >
                <app-icon name="close" size="sm"></app-icon>
              </button>
            </div>
          </div>
        </header>

        <div class="flex-1 overflow-y-auto p-4 space-y-2.5">
          @if (sseService.events().length === 0) {
            <div class="rounded-md border border-dashed border-border p-6 text-center text-xs text-bodytext">
              <app-icon name="qr-code" size="lg" class="mx-auto mb-2 opacity-60"></app-icon>
              <p class="font-semibold text-link mb-1">Esperando marcaciones</p>
              <p>Los check-ins por CI o QR en Recepción o Kiosco aparecerán aquí al instante.</p>
            </div>
          }

          @for (item of sseService.events(); track item.logId || item.checkedInAt + '-' + (item.customerName || '')) {
            <article
              data-testid="live-attendance-item"
              class="rounded-md border border-border bg-surface-muted/60 p-3 flex items-start gap-3 transition-colors"
            >
              @if (resolvePhoto(item.customerPhotoUrl); as photo) {
                <img
                  [src]="photo"
                  [alt]="item.customerName || 'Socio'"
                  class="w-10 h-10 rounded-full object-cover border border-border shrink-0"
                />
              } @else {
                <div class="w-10 h-10 rounded-full bg-lightprimary text-primary font-bold text-xs flex items-center justify-center shrink-0">
                  {{ initials(item.customerName) }}
                </div>
              }

              <div class="min-w-0 flex-1">
                <div class="flex items-center justify-between gap-2">
                  <p class="text-xs font-bold text-link truncate">
                    {{ item.customerName || 'Socio sin identificar' }}
                  </p>
                  <span
                    class="px-1.5 py-0.5 rounded text-[10px] font-bold shrink-0"
                    [class.bg-lightsuccess]="item.decision === 'GRANTED'"
                    [class.text-success]="item.decision === 'GRANTED'"
                    [class.bg-lightwarning]="item.decision === 'GRANTED_GRACE' || item.decision === 'OFFLINE_OPTIMISTIC'"
                    [class.text-warning]="item.decision === 'GRANTED_GRACE' || item.decision === 'OFFLINE_OPTIMISTIC'"
                    [class.bg-lighterror]="item.decision === 'DENIED'"
                    [class.text-error]="item.decision === 'DENIED'"
                  >
                    {{ decisionLabel(item.decision) }}
                  </span>
                </div>

                @if (item.planName) {
                  <p class="text-[11px] text-link/80 truncate mt-0.5">{{ item.planName }}</p>
                }
                @if (item.decision === 'DENIED' && item.denialReason) {
                  <p class="text-[11px] text-error truncate mt-0.5">{{ item.denialReason }}</p>
                }
                <div class="flex items-center justify-between text-[10px] text-bodytext mt-1">
                  <span>{{ item.credentialType }}</span>
                  <span>{{ formatTime(item.checkedInAt) }}</span>
                </div>
              </div>
            </article>
          }
        </div>
      </aside>
    }
  `,
})
export class LiveAttendanceSidebarComponent implements OnDestroy {
  readonly rightSidebarService = inject(RightSidebarService);
  readonly sseService = inject(LiveAttendanceSseService);
  private readonly accessService = inject(AccessControlService);
  readonly branchContextService = inject(BranchContextService);

  readonly todayCount = signal<number>(0);

  readonly statusLabel = computed<string>(() => {
    switch (this.sseService.connectionState()) {
      case 'connected':
        return 'En vivo';
      case 'connecting':
        return 'Conectando';
      case 'reconnecting':
        return 'Reconectando';
      case 'error':
        return 'Desconectado';
      default:
        return 'Inactivo';
    }
  });

  constructor() {
    effect(() => {
      const open = this.rightSidebarService.isLiveAttendanceOpen();
      const branchId = this.branchContextService.activeBranchId();
      if (open) {
        this.refreshSnapshot();
        this.sseService.connect(branchId);
      } else {
        this.sseService.disconnect();
      }
    });
  }

  refreshSnapshot(): void {
    const branchId = this.branchContextService.activeBranchId() || undefined;
    this.accessService.listLogs({ branchId, page: 0, size: 15 }).subscribe({
      next: (res) => {
        if (this.sseService.events().length === 0) {
          this.sseService.seedFromLogs(res.content ?? []);
        }
      },
    });
    this.accessService.getTodayGrantedCount(branchId).subscribe({
      next: (res) => this.todayCount.set(res.count ?? 0),
    });
  }

  ngOnDestroy(): void {
    this.sseService.disconnect();
  }

  resolvePhoto(url?: string | null): string | null {
    return resolveMediaUrl(url);
  }

  initials(name?: string | null): string {
    const safe = (name || 'S').trim();
    const parts = safe.split(/\s+/).filter(Boolean);
    if (parts.length >= 2) {
      return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return safe.slice(0, 2).toUpperCase();
  }

  decisionLabel(decision: string): string {
    switch (decision) {
      case 'GRANTED':
        return 'PERMITIDO';
      case 'GRANTED_GRACE':
        return 'GRACIA';
      case 'OFFLINE_OPTIMISTIC':
        return 'OFFLINE';
      default:
        return 'DENEGADO';
    }
  }

  formatTime(iso: string): string {
    try {
      return new Intl.DateTimeFormat('es-BO', {
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
      }).format(new Date(iso));
    } catch {
      return iso;
    }
  }
}

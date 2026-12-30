import {
  Component,
  ElementRef,
  HostListener,
  OnDestroy,
  OnInit,
  ViewChild,
  computed,
  inject,
  signal,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import jsQR from 'jsqr';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import { AccessControlService } from '../../../core/services/access-control.service';
import { CustomerService } from '../../../core/services/customer.service';
import { ConfigurationService } from '../../../core/services/configuration.service';
import {
  AccessAudioConfig,
  AccessAudioService,
  DEFAULT_ACCESS_AUDIO_CONFIG,
  parseAccessAudioConfig,
} from '../../../core/services/access-audio.service';
import {
  KioskInputConfig,
  KioskInputEvent,
  KioskInputStrategy,
  parseKioskInputConfig,
} from './input-strategies/kiosk-input-strategy';
import { StandardFocusStrategy } from './input-strategies/standard-focus.strategy';
import { createKioskInputStrategy } from './input-strategies/kiosk-input-strategy.factory';
import { resolveMediaUrl } from '../../../core/config/runtime-env';
import { ActivePlanExpiryDto, CheckInCredentialType, CheckInResultDto } from '../../../core/models/gym.models';
import { IconComponent } from '../../../shared/components/ui';

interface BarcodeDetectorLike {
  detect(source: HTMLCanvasElement | HTMLVideoElement): Promise<{ rawValue?: string }[]>;
}

const KEYPAD_KEYS = ['1', '2', '3', '4', '5', '6', '7', '8', '9', 'C', '0', '←'];
const KIOSK_UI_PREFS_STORAGE_ID = 'tecton_kiosk_ui_prefs_v1';

interface KioskUiPrefs {
  showQrPanel: boolean;
  showCiPanel: boolean;
  zoomPercent: number;
}

@Component({
  selector: 'app-gym-kiosk',
  standalone: true,
  imports: [CommonModule, IconComponent],
  template: `
    <div
      data-testid="gym-kiosk-screen"
      class="min-h-screen bg-canvas text-link flex flex-col justify-between p-4 sm:p-6 select-none"
    >
      <!-- Top minimal bar (fullscreenShell: sin sidebar/topbar global) -->
      <header class="max-w-7xl mx-auto w-full flex items-center justify-between gap-4 pb-4 border-b border-border">
        <div class="flex items-center gap-3 min-w-0">
          <div class="w-10 h-10 rounded-lg bg-primary text-white flex items-center justify-center shadow-xs shrink-0">
            <app-icon name="qr-code" size="md"></app-icon>
          </div>
          <div class="min-w-0">
            <h1 class="text-lg font-bold text-link truncate">Control de Acceso · Kiosco</h1>
            <p class="text-xs text-bodytext truncate">
              {{ branchContextService.activeBranch()?.name || 'Sucursal activa' }}
            </p>
          </div>
        </div>

        <div class="flex items-center gap-2 shrink-0">
          <div
            data-testid="kiosk-input-status-pill"
            class="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full border border-border bg-surface text-[11px] font-semibold text-bodytext"
            [title]="inputStrategy().statusDetail()"
          >
            <span
              class="w-2 h-2 rounded-full"
              [class.bg-success]="inputStrategy().state() === 'CONNECTED' || inputStrategy().state() === 'READY'"
              [class.bg-warning]="inputStrategy().state() === 'CONNECTING'"
              [class.bg-error]="inputStrategy().state() === 'ERROR' || inputStrategy().state() === 'UNSUPPORTED' || inputStrategy().state() === 'DISCONNECTED'"
            ></span>
            <span>{{ inputStrategy().label }}</span>
          </div>

          @if (inputStrategy().kind !== 'STANDARD_FOCUS' && inputStrategy().state() !== 'CONNECTED') {
            <button
              type="button"
              data-testid="kiosk-input-connect-btn"
              (click)="connectInputStrategy()"
              class="px-2.5 py-1.5 rounded-lg border border-primary/40 bg-lightprimary/40 text-primary text-xs font-semibold hover:bg-lightprimary cursor-pointer"
            >
              Conectar lector
            </button>
          }

          @if (accessService.pendingSyncCount() > 0) {
            <button
              type="button"
              data-testid="kiosk-sync-offline-btn"
              (click)="syncOfflineQueue()"
              class="px-3 py-1.5 rounded-full bg-lightwarning border border-warning/40 text-warning text-xs font-bold cursor-pointer"
            >
              {{ accessService.pendingSyncCount() }} offline · Sincronizar
            </button>
          }

          <button
            type="button"
            data-testid="kiosk-sound-toggle-btn"
            (click)="soundEnabled.set(!soundEnabled())"
            class="p-2 rounded-lg border border-border bg-surface text-bodytext hover:text-link cursor-pointer"
            [title]="soundEnabled() ? 'Silenciar audio y voz' : 'Activar audio y voz'"
            [attr.aria-label]="soundEnabled() ? 'Silenciar audio y voz' : 'Activar audio y voz'"
          >
            <app-icon [name]="soundEnabled() ? 'volume-up' : 'volume-off'" size="sm"></app-icon>
          </button>
        </div>
      </header>

      <!-- Cuerpo principal: Escáner QR + Teclado Numérico CI o Pantalla de Resultado -->
      <main
        data-testid="kiosk-zoom-stage"
        [attr.data-zoom]="zoomPercent()"
        [style.zoom]="zoomPercent() / 100"
        class="max-w-7xl mx-auto w-full flex-1 flex items-center justify-center py-6"
      >
        @if (activeResult(); as res) {
          <section
            data-testid="kiosk-result-card"
            class="w-full max-w-2xl rounded-2xl border-2 p-8 sm:p-10 text-center space-y-6 shadow-xl bg-surface animate-auth-enter"
            [class.border-success]="res.decision === 'GRANTED'"
            [class.border-warning]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
            [class.border-error]="res.decision === 'DENIED'"
          >
            <div class="flex justify-center">
              @if (resolvePhoto(res.customerPhotoUrl); as photo) {
                <img
                  [src]="photo"
                  [alt]="res.customerName || 'Socio'"
                  class="w-24 h-24 rounded-full object-cover border-4"
                  [class.border-success]="res.decision === 'GRANTED'"
                  [class.border-warning]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
                  [class.border-error]="res.decision === 'DENIED'"
                />
              } @else {
                <div
                  class="w-24 h-24 rounded-full flex items-center justify-center text-white"
                  [class.bg-success]="res.decision === 'GRANTED'"
                  [class.bg-warning]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
                  [class.bg-error]="res.decision === 'DENIED'"
                >
                  <app-icon
                    [name]="res.decision === 'DENIED' ? 'close-circle' : 'check-circle'"
                    size="xl"
                  ></app-icon>
                </div>
              }
            </div>

            <div class="space-y-1">
              <span
                data-testid="kiosk-result-decision"
                class="inline-block px-3 py-1 rounded-full text-xs font-extrabold uppercase tracking-wider"
                [class.bg-lightsuccess]="res.decision === 'GRANTED'"
                [class.text-success]="res.decision === 'GRANTED'"
                [class.bg-lightwarning]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
                [class.text-warning]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
                [class.bg-lighterror]="res.decision === 'DENIED'"
                [class.text-error]="res.decision === 'DENIED'"
              >
                {{ decisionHeadline(res.decision) }}
              </span>
              <h2 class="text-2xl font-bold text-link mt-2">
                {{ res.customerName || 'Socio' }}
              </h2>
              <p class="text-sm text-bodytext">{{ res.message }}</p>
            </div>

            @if (displayPlans(res).length > 0) {
              <div class="rounded-xl bg-surface-muted border border-border divide-y divide-border text-left text-xs overflow-hidden">
                @for (plan of displayPlans(res); track plan.subscriptionId) {
                  <div
                    data-testid="kiosk-plan-expiry-row"
                    class="px-4 py-3 flex items-center justify-between gap-3"
                  >
                    <div class="min-w-0">
                      <strong class="text-link text-sm block truncate">{{ plan.planName }}</strong>
                      <span
                        class="block mt-0.5 font-medium"
                        [class.text-error]="plan.expired || res.decision === 'DENIED'"
                        [class.text-bodytext]="!plan.expired && res.decision !== 'DENIED'"
                      >
                        {{ plan.expired || res.decision === 'DENIED' ? 'Venció el ' : 'Vence el ' }}{{ formatCalendarDate(plan.endDate) }}
                      </span>
                    </div>
                    <div class="text-right shrink-0">
                      <span class="text-bodytext block">
                        {{ plan.expired || res.decision === 'DENIED' ? 'Estado' : 'Saldo' }}
                      </span>
                      <strong
                        class="text-sm"
                        [class.text-error]="plan.expired || res.decision === 'DENIED'"
                        [class.text-primary]="!plan.expired && res.decision !== 'DENIED'"
                      >
                        {{ formatPlanBalance(plan, res.decision) }}
                      </strong>
                    </div>
                  </div>
                }
              </div>
            } @else if (res.planName) {
              <div class="p-4 rounded-xl bg-surface-muted border border-border grid grid-cols-2 gap-3 text-left text-xs">
                <div>
                  <span class="text-bodytext block">Plan Vigente</span>
                  <strong class="text-link text-sm">{{ res.planName }}</strong>
                </div>
                <div class="text-right">
                  <span class="text-bodytext block">Saldo</span>
                  <strong class="text-primary text-sm">
                    {{ res.remainingSessions !== null && res.remainingSessions !== undefined ? (res.remainingSessions + ' sesiones') : (res.daysRemaining + ' días') }}
                  </strong>
                </div>
              </div>
            }

            <div class="space-y-2 pt-2">
              <div class="w-full h-1.5 rounded-full bg-surface-muted overflow-hidden">
                <div
                  class="h-full bg-primary transition-all duration-1000"
                  [style.width.%]="countdownPercent()"
                ></div>
              </div>
              <div class="flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-bodytext">
                <span>Reiniciando pantalla en {{ secondsRemaining() }}s</span>
                <button
                  type="button"
                  data-testid="kiosk-reset-now-btn"
                  (click)="resetResult()"
                  class="w-full sm:w-auto min-h-[52px] px-8 py-3 rounded-xl bg-primary hover:bg-primaryemphasis text-white text-base font-bold transition-colors cursor-pointer shadow-sm"
                >
                  Siguiente socio (Enter)
                </button>
              </div>
            </div>
          </section>
        }
        <div
          class="w-full"
          [class.grid]="true"
          [class.grid-cols-1]="true"
          [class.lg:grid-cols-2]="showQrPanel() && showCiPanel()"
          [class.gap-6]="true"
          [class.xl:gap-8]="true"
          [class.max-w-3xl]="!(showQrPanel() && showCiPanel())"
          [class.mx-auto]="!(showQrPanel() && showCiPanel())"
          [class.hidden]="activeResult() !== null"
        >
          @if (showQrPanel()) {
            <!-- Panel Izquierdo: Escáner QR Cámara -->
            <section
              data-testid="kiosk-qr-panel"
              class="tecton-card p-6 sm:p-8 flex flex-col justify-between space-y-5"
            >
              <div class="flex items-start justify-between gap-3">
                <div>
                  <h2 class="text-lg sm:text-xl font-bold text-link">Escaneo de Pase QR</h2>
                  <p class="text-xs sm:text-sm text-bodytext">Acerca tu credencial QR a la cámara o lector</p>
                </div>
                <div class="flex items-center gap-2 shrink-0">
                  <span
                    class="px-3 py-1 rounded-full text-xs font-semibold"
                    [class.bg-lightsuccess]="cameraActive()"
                    [class.text-success]="cameraActive()"
                    [class.bg-surface-muted]="!cameraActive()"
                    [class.text-bodytext]="!cameraActive()"
                  >
                    {{ cameraActive() ? 'Cámara activa' : 'En espera' }}
                  </span>
                  <button
                    type="button"
                    data-testid="kiosk-hide-qr-btn"
                    [disabled]="!showCiPanel()"
                    (click)="toggleQrPanel(false)"
                    [title]="showCiPanel() ? 'Ocultar tarjeta de cámara y QR' : 'Al menos un panel de ingreso debe permanecer visible'"
                    class="px-2.5 py-1 rounded-lg border border-border bg-surface text-xs font-medium text-bodytext hover:text-link hover:border-primary/40 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer transition-colors"
                  >
                    Ocultar
                  </button>
                </div>
              </div>

              <div class="relative aspect-[4/3] w-full rounded-xl overflow-hidden bg-slate-950 border border-border flex items-center justify-center">
                <video
                  #videoEl
                  playsinline
                  muted
                  class="w-full h-full object-cover"
                  [class.hidden]="!cameraActive()"
                ></video>
                <canvas #canvasEl class="hidden"></canvas>

                @if (!cameraActive()) {
                  <div class="text-center p-6 sm:p-8 space-y-4 text-white/80">
                    <app-icon name="camera" size="xl" class="mx-auto opacity-75"></app-icon>
                    <p class="text-xs sm:text-sm max-w-sm mx-auto">
                      {{ cameraError() || 'Activa la cámara para leer códigos QR continuamente (BarcodeDetector / jsQR).' }}
                    </p>
                    <button
                      type="button"
                      data-testid="kiosk-start-camera-btn"
                      (click)="startCamera()"
                      class="px-5 py-2.5 rounded-xl bg-primary hover:bg-primaryemphasis text-white text-sm font-semibold cursor-pointer shadow-sm"
                    >
                      Iniciar Cámara QR
                    </button>
                  </div>
                } @else {
                  <div class="pointer-events-none absolute inset-8 border-2 border-primary/70 rounded-xl"></div>
                  <button
                    type="button"
                    (click)="stopCamera()"
                    class="absolute bottom-3 right-3 px-3 py-1.5 rounded-lg bg-slate-900/75 text-white text-xs font-semibold cursor-pointer"
                  >
                    Pausar cámara
                  </button>
                }
              </div>

              <div class="flex items-center gap-2.5 pt-1">
                <input
                  type="text"
                  data-testid="kiosk-qr-manual-input"
                  [value]="manualQrValue()"
                  (input)="manualQrValue.set($any($event.target).value)"
                  (keyup.enter)="submitQr(manualQrValue())"
                  placeholder="Pegar / escanear código QR USB (GYM-QR-...)"
                  class="flex-1 px-3.5 py-2.5 text-sm rounded-[8px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                />
                <button
                  type="button"
                  data-testid="kiosk-qr-submit-btn"
                  [disabled]="!manualQrValue().trim() || isSubmitting()"
                  (click)="submitQr(manualQrValue())"
                  class="px-4 py-2.5 rounded-[8px] bg-surface-muted border border-border text-sm font-semibold text-link hover:border-primary disabled:opacity-50 cursor-pointer"
                >
                  Validar QR
                </button>
              </div>
            </section>
          }

          @if (showCiPanel()) {
            <!-- Panel Derecho: Teclado Numérico CI -->
            <section
              data-testid="kiosk-ci-panel"
              class="tecton-card p-6 sm:p-8 flex flex-col justify-between space-y-5"
            >
              <div class="flex items-start justify-between gap-3">
                <div>
                  <h2 class="text-lg sm:text-xl font-bold text-link">Ingreso por CI / Documento</h2>
                  <p class="text-xs sm:text-sm text-bodytext">Digita tu número de documento y presiona Ingresar</p>
                </div>
                <button
                  type="button"
                  data-testid="kiosk-hide-ci-btn"
                  [disabled]="!showQrPanel()"
                  (click)="toggleCiPanel(false)"
                  [title]="showQrPanel() ? 'Ocultar tarjeta de ingreso por CI' : 'Al menos un panel de ingreso debe permanecer visible'"
                  class="px-2.5 py-1 rounded-lg border border-border bg-surface text-xs font-medium text-bodytext hover:text-link hover:border-primary/40 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer transition-colors shrink-0"
                >
                  Ocultar
                </button>
              </div>

              <div class="p-5 rounded-xl bg-surface-muted border border-border text-center">
                <span class="text-xs uppercase tracking-wider text-bodytext block mb-1.5">
                  Número de Carnet (CI)
                </span>
                <div
                  data-testid="kiosk-ci-display"
                  class="text-4xl sm:text-5xl font-mono font-bold tracking-widest text-link min-h-[3.25rem]"
                >
                  {{ ciInput() || '— — — —' }}
                </div>
              </div>

              <div class="grid grid-cols-3 gap-3">
                @for (key of keypadKeys; track key) {
                  <button
                    type="button"
                    [attr.data-testid]="'kiosk-key-' + key"
                    (click)="pressKeypad(key)"
                    class="h-16 sm:h-20 rounded-2xl border border-border bg-surface hover:bg-surface-muted active:scale-[0.98] text-2xl sm:text-3xl font-bold text-link transition-all cursor-pointer shadow-xs"
                  >
                    {{ key }}
                  </button>
                }
              </div>

              <button
                type="button"
                data-testid="kiosk-submit-ci-btn"
                [disabled]="!ciInput().trim() || isSubmitting()"
                (click)="submitCi()"
                class="w-full py-4 sm:py-5 rounded-2xl bg-primary hover:bg-primaryemphasis disabled:opacity-50 text-white text-lg sm:text-xl font-bold transition-colors cursor-pointer shadow-sm"
              >
                {{ isSubmitting() ? 'Verificando Acceso...' : 'Validar e Ingresar' }}
              </button>
            </section>
          }
        </div>
      </main>

      <!-- Footer discreto con toggles locales, zoom y botón obligatorio de Salir de Sesión -->
      <footer class="max-w-7xl mx-auto w-full pt-4 border-t border-border flex flex-wrap items-center justify-between gap-3 text-xs text-bodytext">
        <span>Modo Terminal Kiosco · Control Automático de Acceso</span>

        <div class="flex flex-wrap items-center gap-2">
          <div class="inline-flex items-center gap-1 rounded-lg border border-border bg-surface/80 px-1.5 py-1">
            <button
              type="button"
              data-testid="kiosk-toggle-qr-btn"
              [disabled]="showQrPanel() && !showCiPanel()"
              (click)="toggleQrPanel()"
              class="px-2 py-0.5 rounded text-[11px] font-medium transition-colors cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
              [class.bg-primary/15]="showQrPanel()"
              [class.text-primary]="showQrPanel()"
              [class.text-bodytext]="!showQrPanel()"
              [title]="showQrPanel() ? 'Ocultar cámara y QR' : 'Mostrar cámara y QR'"
            >
              {{ showQrPanel() ? 'QR Visible' : '+ Mostrar QR' }}
            </button>
            <button
              type="button"
              data-testid="kiosk-toggle-ci-btn"
              [disabled]="showCiPanel() && !showQrPanel()"
              (click)="toggleCiPanel()"
              class="px-2 py-0.5 rounded text-[11px] font-medium transition-colors cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
              [class.bg-primary/15]="showCiPanel()"
              [class.text-primary]="showCiPanel()"
              [class.text-bodytext]="!showCiPanel()"
              [title]="showCiPanel() ? 'Ocultar ingreso por CI' : 'Mostrar ingreso por CI'"
            >
              {{ showCiPanel() ? 'CI Visible' : '+ Mostrar CI' }}
            </button>
          </div>

          <div
            class="inline-flex items-center rounded-lg border border-border bg-surface/80 overflow-hidden"
            aria-label="Zoom de pantalla kiosco"
          >
            <button
              type="button"
              data-testid="kiosk-zoom-out-btn"
              [disabled]="zoomPercent() <= minZoom"
              (click)="zoomOut()"
              title="Reducir escala"
              class="px-2.5 py-1 font-bold text-bodytext hover:text-link hover:bg-surface-muted disabled:opacity-40 cursor-pointer"
            >
              −
            </button>
            <button
              type="button"
              data-testid="kiosk-zoom-reset-btn"
              (click)="resetZoom()"
              title="Restablecer zoom al 100%"
              class="px-2 py-1 text-[11px] font-semibold text-link border-x border-border hover:bg-surface-muted cursor-pointer min-w-[3rem]"
            >
              {{ zoomPercent() }}%
            </button>
            <button
              type="button"
              data-testid="kiosk-zoom-in-btn"
              [disabled]="zoomPercent() >= maxZoom"
              (click)="zoomIn()"
              title="Aumentar escala"
              class="px-2.5 py-1 font-bold text-bodytext hover:text-link hover:bg-surface-muted disabled:opacity-40 cursor-pointer"
            >
              +
            </button>
          </div>

          <button
            type="button"
            data-testid="kiosk-logout-btn"
            (click)="logoutKiosk()"
            class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md border border-border hover:border-error hover:text-error text-xs font-medium text-bodytext transition-colors cursor-pointer"
          >
            <app-icon name="logout-2" size="xs"></app-icon>
            <span>Salir de sesión</span>
          </button>
        </div>
      </footer>
    </div>
  `,
})
export class KioskComponent implements OnInit, OnDestroy {
  @ViewChild('videoEl') private videoRef?: ElementRef<HTMLVideoElement>;
  @ViewChild('canvasEl') private canvasRef?: ElementRef<HTMLCanvasElement>;

  private readonly authService = inject(AuthService);
  readonly branchContextService = inject(BranchContextService);
  private readonly verticalProfileService = inject(VerticalProfileService);
  readonly accessService = inject(AccessControlService);
  private readonly accessAudioService = inject(AccessAudioService);
  private readonly customerService = inject(CustomerService);
  private readonly configurationService = inject(ConfigurationService);

  readonly keypadKeys = KEYPAD_KEYS;
  readonly ciInput = signal<string>('');
  readonly manualQrValue = signal<string>('');
  readonly isSubmitting = signal<boolean>(false);
  readonly soundEnabled = signal<boolean>(true);
  readonly audioConfig = signal<AccessAudioConfig>(DEFAULT_ACCESS_AUDIO_CONFIG);
  readonly inputStrategy = signal<KioskInputStrategy>(new StandardFocusStrategy());
  readonly autoResetSeconds = signal<number>(5);
  readonly secondsRemaining = signal<number>(5);
  readonly activeResult = signal<CheckInResultDto | null>(null);

  readonly cameraActive = signal<boolean>(false);
  readonly cameraError = signal<string | null>(null);
  readonly showQrPanel = signal<boolean>(true);
  readonly showCiPanel = signal<boolean>(true);
  readonly zoomPercent = signal<number>(100);
  readonly minZoom = 80;
  readonly maxZoom = 150;
  private readonly zoomStep = 10;

  readonly countdownPercent = computed<number>(() => {
    const total = Math.max(1, this.autoResetSeconds());
    return Math.round((this.secondsRemaining() / total) * 100);
  });

  private mediaStream: MediaStream | null = null;
  private scanFrameId: number | null = null;
  private resetIntervalId: ReturnType<typeof setInterval> | null = null;
  private ciInactivityTimerId: ReturnType<typeof setTimeout> | null = null;
  private lastScannedQr = '';
  private lastScannedAt = 0;

  ngOnInit(): void {
    this.loadUiPrefs();
    this.authService.enableKioskKeepAlive();
    void this.accessService.refreshPendingCount();
    this.customerService.loadDirectory().subscribe({ error: () => undefined });
    this.inputStrategy().start((ev) => void this.handleExternalInputEvent(ev));
    const branchId = this.branchContextService.activeBranchId() || null;
    this.configurationService.loadRuntimeParameters('BRANCH', 'GYM', branchId).subscribe({
      next: (params) => {
        this.audioConfig.set(parseAccessAudioConfig(params));
        this.activateInputStrategy(parseKioskInputConfig(params));
        const param = (params ?? []).find((p) => p.key === 'gym.kiosk_auto_reset_seconds');
        const val = Number(param?.effectiveValue || param?.defaultValue || 5);
        if (Number.isFinite(val) && val >= 2) {
          this.autoResetSeconds.set(val);
        }
      },
      error: () => undefined,
    });
  }

  ngOnDestroy(): void {
    this.authService.disableKioskKeepAlive();
    this.inputStrategy().stop();
    this.stopCamera();
    this.clearResetTimer();
    this.clearCiInactivityTimer();
  }

  async connectInputStrategy(): Promise<void> {
    await this.inputStrategy().requestUserConnect?.();
  }

  toggleQrPanel(nextState?: boolean): void {
    const target = nextState ?? !this.showQrPanel();
    if (!target && !this.showCiPanel()) {
      return;
    }
    this.showQrPanel.set(target);
    if (!target) {
      this.stopCamera();
    }
    this.saveUiPrefs();
  }

  toggleCiPanel(nextState?: boolean): void {
    const target = nextState ?? !this.showCiPanel();
    if (!target && !this.showQrPanel()) {
      return;
    }
    this.showCiPanel.set(target);
    this.saveUiPrefs();
  }

  zoomIn(): void {
    const next = Math.min(this.maxZoom, this.zoomPercent() + this.zoomStep);
    if (next !== this.zoomPercent()) {
      this.zoomPercent.set(next);
      this.saveUiPrefs();
    }
  }

  zoomOut(): void {
    const next = Math.max(this.minZoom, this.zoomPercent() - this.zoomStep);
    if (next !== this.zoomPercent()) {
      this.zoomPercent.set(next);
      this.saveUiPrefs();
    }
  }

  resetZoom(): void {
    this.zoomPercent.set(100);
    this.saveUiPrefs();
  }

  private loadUiPrefs(): void {
    try {
      const raw = localStorage.getItem(KIOSK_UI_PREFS_STORAGE_ID);
      if (!raw) {
        return;
      }
      const parsed = JSON.parse(raw) as Partial<KioskUiPrefs>;
      let qr = parsed.showQrPanel !== false;
      const ci = parsed.showCiPanel !== false;
      if (!qr && !ci) {
        qr = true;
      }
      this.showQrPanel.set(qr);
      this.showCiPanel.set(ci);
      if (typeof parsed.zoomPercent === 'number' && Number.isFinite(parsed.zoomPercent)) {
        const clamped = Math.min(this.maxZoom, Math.max(this.minZoom, Math.round(parsed.zoomPercent)));
        this.zoomPercent.set(clamped);
      }
    } catch {
      // Ignorar si localStorage no está disponible o corrupto
    }
  }

  private saveUiPrefs(): void {
    try {
      const payload: KioskUiPrefs = {
        showQrPanel: this.showQrPanel(),
        showCiPanel: this.showCiPanel(),
        zoomPercent: this.zoomPercent(),
      };
      localStorage.setItem(KIOSK_UI_PREFS_STORAGE_ID, JSON.stringify(payload));
    } catch {
      // Ignorar fallos de almacenamiento privado
    }
  }

  @HostListener('window:keydown', ['$event'])
  onWindowKeyDown(event: KeyboardEvent): void {
    if (event.repeat) {
      return;
    }
    const target = event.target as HTMLElement | null;

    if (this.activeResult() !== null) {
      if (event.key === 'Enter' || event.key === 'Escape') {
        if (target?.closest?.('[data-testid="kiosk-logout-btn"]')) {
          return;
        }
        event.preventDefault();
        this.resetResult();
      }
      return;
    }

    if (event.key === 'Enter') {
      if (target?.closest?.('input, textarea, select, button, a')) {
        return;
      }
      if (this.ciInput().trim().length > 0) {
        event.preventDefault();
        void this.submitCi();
      }
    }
  }

  async handleExternalInputEvent(event: KioskInputEvent): Promise<void> {
    const action = event.action ?? 'SUBMIT';
    if (action === 'KEY_ENTER') {
      if (this.activeResult() !== null) {
        this.resetResult();
      }
      return;
    }
    if (action === 'KEY_BACKSPACE') {
      if (this.activeResult() !== null) {
        return;
      }
      this.ciInput.update((v) => v.slice(0, -1));
      this.scheduleCiInactivityClear();
      return;
    }
    if (action === 'KEY_CLEAR') {
      if (this.activeResult() !== null) {
        this.resetResult();
      }
      this.ciInput.set('');
      this.clearCiInactivityTimer();
      return;
    }
    if (action === 'KEY_DIGIT') {
      const digit = event.credentialValue?.trim() ?? '';
      if (/^[0-9]$/.test(digit)) {
        if (this.activeResult() !== null) {
          this.resetResult();
        }
        if (this.ciInput().length < 20) {
          this.ciInput.update((v) => v + digit);
          this.scheduleCiInactivityClear();
        }
      }
      return;
    }

    const clean = event.credentialValue?.trim() ?? '';
    this.clearCiInactivityTimer();
    this.ciInput.set('');
    if (!clean) {
      return;
    }
    if (event.credentialType === 'CI' && !/^\d+$/.test(clean)) {
      console.info('[KioskBridge] Lectura ignorada en frontend (no es CI numérico ni QR):', clean);
      return;
    }
    if (this.activeResult() !== null) {
      this.resetResult();
    }
    console.info('[KioskBridge] Lectura recibida:', event.source, event.credentialType, clean, event.deviceId ?? '');
    await this.executeCheckIn(event.credentialType, clean);
  }

  private activateInputStrategy(config: KioskInputConfig): void {
    const current = this.inputStrategy();
    if (current.kind === config.strategy && current.kind === 'STANDARD_FOCUS') {
      return;
    }
    console.info('[KioskBridge] Estrategia activa:', config.strategy, config.bridgeWsUrl);
    current.stop();
    const next = createKioskInputStrategy(config);
    this.inputStrategy.set(next);
    next.start((ev) => void this.handleExternalInputEvent(ev));
  }

  pressKeypad(key: string): void {
    if (key === 'C') {
      this.ciInput.set('');
      return;
    }
    if (key === '←') {
      this.ciInput.update((v) => v.slice(0, -1));
      return;
    }
    if (this.ciInput().length < 20) {
      this.ciInput.update((v) => v + key);
    }
  }

  async submitCi(): Promise<void> {
    const ci = this.ciInput().trim();
    if (!ci) return;
    await this.executeCheckIn('CI', ci);
    this.ciInput.set('');
  }

  async submitQr(qr: string): Promise<void> {
    const trimmed = qr.trim();
    if (!trimmed) return;
    await this.executeCheckIn('QR_CAMERA', trimmed);
    this.manualQrValue.set('');
  }

  async startCamera(): Promise<void> {
    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.getUserMedia) {
      this.cameraError.set('Cámara no disponible en este navegador o contexto.');
      return;
    }
    try {
      this.cameraError.set(null);
      this.mediaStream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
      });
      this.cameraActive.set(true);
      setTimeout(() => {
        const video = this.videoRef?.nativeElement;
        if (video && this.mediaStream) {
          video.srcObject = this.mediaStream;
          void video.play();
          this.scheduleQrScanLoop();
        }
      }, 0);
    } catch {
      this.cameraError.set('No se pudo acceder a la cámara. Usa lector USB o ingresa CI.');
      this.cameraActive.set(false);
    }
  }

  stopCamera(): void {
    if (this.scanFrameId !== null && typeof cancelAnimationFrame === 'function') {
      cancelAnimationFrame(this.scanFrameId);
      this.scanFrameId = null;
    }
    if (this.mediaStream) {
      this.mediaStream.getTracks().forEach((t) => t.stop());
      this.mediaStream = null;
    }
    this.cameraActive.set(false);
  }

  async syncOfflineQueue(): Promise<void> {
    await this.accessService.syncPendingAttendance();
  }

  resetResult(): void {
    this.clearResetTimer();
    this.activeResult.set(null);
    if (this.cameraActive()) {
      const video = this.videoRef?.nativeElement;
      if (video && this.mediaStream) {
        if (video.srcObject !== this.mediaStream) {
          video.srcObject = this.mediaStream;
        }
        void video.play?.();
      }
    }
  }

  private scheduleCiInactivityClear(): void {
    this.clearCiInactivityTimer();
    this.ciInactivityTimerId = setTimeout(() => {
      this.ciInput.set('');
      this.ciInactivityTimerId = null;
    }, 8000);
  }

  private clearCiInactivityTimer(): void {
    if (this.ciInactivityTimerId !== null) {
      clearTimeout(this.ciInactivityTimerId);
      this.ciInactivityTimerId = null;
    }
  }

  logoutKiosk(): void {
    this.authService.disableKioskKeepAlive();
    this.inputStrategy().stop();
    this.stopCamera();
    this.clearResetTimer();
    this.branchContextService.clear();
    this.verticalProfileService.clear();
    this.authService.logout(true);
  }

  resolvePhoto(url?: string | null): string | null {
    return resolveMediaUrl(url);
  }

  displayPlans(res: CheckInResultDto): ActivePlanExpiryDto[] {
    return (res.activePlans ?? []).slice(0, 2);
  }

  formatCalendarDate(isoDate?: string | null): string {
    if (!isoDate) return '—';
    const datePart = isoDate.slice(0, 10);
    const parts = datePart.split('-');
    if (parts.length !== 3) return isoDate;
    return `${parts[2]}/${parts[1]}/${parts[0]}`;
  }

  formatPlanBalance(plan: ActivePlanExpiryDto, decision: string): string {
    if (plan.expired || decision === 'DENIED') {
      return `${Math.max(0, plan.daysRemaining)} días`;
    }
    if (plan.remainingSessions !== null && plan.remainingSessions !== undefined) {
      return plan.remainingSessions === 1 ? '1 sesión' : `${plan.remainingSessions} sesiones`;
    }
    return plan.daysRemaining === 1 ? '1 día' : `${plan.daysRemaining} días`;
  }

  decisionHeadline(decision: string): string {
    switch (decision) {
      case 'GRANTED':
        return 'Acceso Permitido';
      case 'GRANTED_GRACE':
        return 'Acceso en Período de Gracia';
      case 'OFFLINE_OPTIMISTIC':
        return 'Acceso Contingencia Offline';
      default:
        return 'Acceso Denegado';
    }
  }

  private async executeCheckIn(type: CheckInCredentialType, value: string): Promise<void> {
    if (this.isSubmitting()) return;
    this.isSubmitting.set(true);
    try {
      const result = await this.accessService.checkInWithOfflineFallback(type, value);
      this.activeResult.set(result);
      this.accessAudioService.announce(result, this.audioConfig(), { muted: !this.soundEnabled() });
      this.startAutoResetCountdown();
    } finally {
      this.isSubmitting.set(false);
    }
  }

  private scheduleQrScanLoop(): void {
    const video = this.videoRef?.nativeElement;
    const canvas = this.canvasRef?.nativeElement;
    if (!video || !canvas || !this.cameraActive()) {
      return;
    }

    const scanStep = async (): Promise<void> => {
      if (!this.cameraActive() || !video || !canvas) return;
      if (video.readyState >= 2 && video.videoWidth > 0 && video.videoHeight > 0 && !this.activeResult()) {
        canvas.width = video.videoWidth;
        canvas.height = video.videoHeight;
        const ctx = canvas.getContext('2d');
        if (ctx) {
          ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
          const decoded = await this.decodeCanvasQr(canvas, ctx);
          if (decoded) {
            const now = Date.now();
            if (decoded !== this.lastScannedQr || now - this.lastScannedAt > 3000) {
              this.lastScannedQr = decoded;
              this.lastScannedAt = now;
              void this.executeCheckIn('QR_CAMERA', decoded);
            }
          }
        }
      }
      this.scanFrameId = requestAnimationFrame(() => void scanStep());
    };

    this.scanFrameId = requestAnimationFrame(() => void scanStep());
  }

  private async decodeCanvasQr(
    canvas: HTMLCanvasElement,
    ctx: CanvasRenderingContext2D
  ): Promise<string | null> {
    const DetectorCtor = (globalThis as { BarcodeDetector?: new (opts: { formats: string[] }) => BarcodeDetectorLike })
      .BarcodeDetector;
    if (DetectorCtor) {
      try {
        const detector = new DetectorCtor({ formats: ['qr_code'] });
        const codes = await detector.detect(canvas);
        if (codes?.[0]?.rawValue) {
          return codes[0].rawValue;
        }
      } catch {
        // Continuar con fallback jsQR
      }
    }
    const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);
    const code = jsQR(imageData.data, imageData.width, imageData.height);
    return code?.data ?? null;
  }

  private startAutoResetCountdown(): void {
    this.clearResetTimer();
    const total = this.autoResetSeconds();
    this.secondsRemaining.set(total);
    this.resetIntervalId = setInterval(() => {
      const next = this.secondsRemaining() - 1;
      if (next <= 0) {
        this.resetResult();
      } else {
        this.secondsRemaining.set(next);
      }
    }, 1000);
  }

  private clearResetTimer(): void {
    if (this.resetIntervalId !== null) {
      clearInterval(this.resetIntervalId);
      this.resetIntervalId = null;
    }
  }
}

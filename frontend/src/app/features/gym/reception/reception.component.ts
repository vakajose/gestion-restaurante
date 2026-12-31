import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule, formatDate } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { AccessControlService } from '../../../core/services/access-control.service';
import { CustomerService } from '../../../core/services/customer.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { ConfigurationService } from '../../../core/services/configuration.service';
import { AuthService } from '../../../core/services/auth.service';
import { CatalogService } from '../../../core/services/catalog.service';
import { FinanceService } from '../../../core/services/finance.service';
import { HeldCartPayload, PosHeldCartsService } from '../../../core/services/pos-held-carts.service';
import { AttributionService } from '../../../core/services/attribution.service';
import { VisitReview } from '../../../core/models/attribution.models';
import { AdjustVisitDrawerComponent } from './components/adjust-visit-drawer.component';
import { ContractSchedulesDrawerComponent } from './components/contract-schedules-drawer.component';
import { ComboDto, DishPriceDto } from '../../../core/models/catalog.models';
import { ShiftAuthorizationDto } from '../../../core/models/finance.models';
import {
  AccessAudioConfig,
  AccessAudioService,
  DEFAULT_ACCESS_AUDIO_CONFIG,
  parseAccessAudioConfig,
} from '../../../core/services/access-audio.service';
import {
  AttendanceLogDto,
  CheckInCredentialType,
  CheckInResultDto,
  CustomerDirectoryItemDto,
  CustomerSubscriptionDto,
  SubscriptionPlanDto,
  SubscriptionStatus,
  SubscriptionSummaryKpisDto,
} from '../../../core/models/gym.models';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  IconComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  StepSectionComponent,
  TablePaginationComponent,
} from '../../../shared/components/ui';

@Component({
  selector: 'app-gym-reception',
  standalone: true,
  imports: [
    AdjustVisitDrawerComponent,
    ContractSchedulesDrawerComponent,
    CommonModule,
    FormsModule,
    PageWrapperComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    IconComponent,
    SearchableSelectComponent,
    StepSectionComponent,
    TablePaginationComponent,
  ],
  template: `
    <app-page-wrapper
      title="Recepción y Control de Suscripciones"
      subtitle="Check-in rápido en mostrador, seguimiento de vigencias, freeze/unfreeze, asignación manual y conciliación offline."
    >
      <div pageActions class="flex items-center gap-2">
        @if (accessService.pendingSyncCount() > 0) {
          <app-button
            variant="accent"
            size="sm"
            data-testid="sync-offline-attendance-btn"
            (btnClick)="syncOfflineQueue()"
          >
            Sincronizar {{ accessService.pendingSyncCount() }} offline
          </app-button>
        }
        <app-button
          variant="primary"
          size="md"
          data-testid="open-manual-sub-btn"
          (btnClick)="openManualDrawer()"
        >
          <app-icon name="plus" size="sm" class="mr-1"></app-icon>
          Asignar Plan Manual
        </app-button>
      </div>

      <!-- KPIs superiores -->
      <section class="grid grid-cols-2 sm:grid-cols-5 gap-3 mb-5" data-testid="reception-kpis">
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Activas</span>
          <strong class="text-2xl font-bold text-success">{{ kpis().activeCount }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Programadas</span>
          <strong class="text-2xl font-bold text-info">{{ kpis().scheduledCount }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Congeladas</span>
          <strong class="text-2xl font-bold text-warning">{{ kpis().frozenCount }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Por Vencer</span>
          <strong class="text-2xl font-bold text-primary">{{ kpis().expiringSoonCount }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Vencidas</span>
          <strong class="text-2xl font-bold text-error">{{ kpis().expiredCount }}</strong>
        </div>
      </section>

      <!-- Check-in rápido de recepción -->
      <section class="tecton-card p-4 mb-5 space-y-3">
        <div class="flex flex-col sm:flex-row sm:items-center gap-3">
          <div class="sm:w-44">
            <select
              [ngModel]="checkInType()"
              (ngModelChange)="checkInType.set($event)"
              class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link"
              aria-label="Tipo de credencial"
            >
              <option value="CI">CI / Documento</option>
              <option value="QR_CAMERA">Código QR</option>
              <option value="MANUAL">Manual (ID / CI)</option>
            </select>
          </div>
          <div class="flex-1">
            <input
              type="text"
              data-testid="reception-checkin-input"
              [ngModel]="checkInValue()"
              (ngModelChange)="checkInValue.set($event)"
              (keyup.enter)="performCheckIn()"
              placeholder="Ingresa CI o escanea código QR (GYM-QR-...)"
              class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
            />
          </div>
          <app-button
            variant="primary"
            size="md"
            data-testid="reception-checkin-btn"
            [disabled]="isCheckingIn() || !checkInValue().trim()"
            (btnClick)="performCheckIn()"
          >
            {{ isCheckingIn() ? 'Validando...' : 'Registrar Ingreso' }}
          </app-button>
          <button
            type="button"
            data-testid="reception-audio-toggle-btn"
            (click)="receptionAudioEnabled.set(!receptionAudioEnabled())"
            class="p-2 rounded-[7px] border border-border bg-surface text-bodytext hover:text-link transition-colors cursor-pointer shrink-0"
            [class.border-primary]="receptionAudioEnabled()"
            [class.text-primary]="receptionAudioEnabled()"
            [title]="receptionAudioEnabled() ? 'Audio de recepción activo (clic para silenciar)' : 'Audio de recepción silenciado (clic para activar)'"
            [attr.aria-label]="receptionAudioEnabled() ? 'Silenciar audio en recepción' : 'Activar audio en recepción'"
          >
            <app-icon [name]="receptionAudioEnabled() ? 'volume-up' : 'volume-off'" size="sm"></app-icon>
          </button>
        </div>

        @if (lastCheckInResult(); as res) {
          <div
            data-testid="reception-checkin-result"
            class="p-3 rounded-lg border flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs"
            [class.bg-lightsuccess]="res.decision === 'GRANTED'"
            [class.border-success/40]="res.decision === 'GRANTED'"
            [class.bg-lightwarning]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
            [class.border-warning/40]="res.decision === 'GRANTED_GRACE' || res.decision === 'OFFLINE_OPTIMISTIC'"
            [class.bg-lighterror]="res.decision === 'DENIED'"
            [class.border-error/40]="res.decision === 'DENIED'"
          >
            <div>
              <p class="font-bold text-link text-sm">
                {{ res.decisionLabel || res.decision }} · {{ res.customerName || 'Socio' }}
              </p>
              <p class="text-bodytext">{{ res.message }}</p>
            </div>
            @if (res.planName) {
              <div class="text-right shrink-0">
                <span class="font-semibold text-link block">{{ res.planName }}</span>
                <span class="text-bodytext">
                  {{ res.remainingSessions !== null && res.remainingSessions !== undefined ? (res.remainingSessions + ' ses. restantes') : (res.daysRemaining + ' días restantes') }}
                </span>
              </div>
            }
          </div>
        }
      </section>

      <!-- Tabla de Suscripciones + Bitácora diaria -->
      <div class="grid grid-cols-1 xl:grid-cols-3 gap-5 items-start">
        <section class="xl:col-span-2 tecton-card overflow-hidden">
          <div class="p-4 border-b border-border bg-surface flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <h3 class="text-sm font-bold text-link shrink-0">Suscripciones de Socios</h3>
            <div class="flex flex-wrap items-center gap-2 flex-1 sm:justify-end">
              <div class="relative flex-1 sm:max-w-[220px]">
                <app-icon
                  name="magnifer"
                  size="xs"
                  class="text-bodytext absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none"
                ></app-icon>
                <input
                  type="search"
                  data-testid="reception-subs-search"
                  [ngModel]="subsSearch()"
                  (ngModelChange)="subsSearch.set($event); subsPage.set(0)"
                  placeholder="Buscar socio o plan..."
                  class="w-full pl-8 pr-2.5 py-1.5 text-xs rounded-md border border-border bg-surface-muted/50 text-link focus:bg-surface focus:border-primary focus:outline-none"
                />
              </div>
              <select
                data-testid="subscriptions-status-filter"
                [ngModel]="statusFilter()"
                (ngModelChange)="statusFilter.set($event); subsPage.set(0); loadSubscriptions()"
                class="px-2.5 py-1.5 text-xs rounded-md border border-border bg-surface text-link"
              >
                <option value="">Todos los estados</option>
                <option value="ACTIVE">ACTIVE</option>
                <option value="SCHEDULED">SCHEDULED</option>
                <option value="FROZEN">FROZEN</option>
                <option value="EXPIRED">EXPIRED</option>
                <option value="CANCELLED">CANCELLED</option>
              </select>
              <label class="inline-flex items-center gap-1.5 text-xs text-link cursor-pointer">
                <input
                  type="checkbox"
                  [ngModel]="expiringSoonOnly()"
                  (ngModelChange)="expiringSoonOnly.set(!!$event); subsPage.set(0); loadSubscriptions()"
                />
                <span>Por vencer</span>
              </label>
            </div>
          </div>

          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-xs" data-testid="reception-subscriptions-table">
              <thead>
                <tr class="border-b border-border bg-surface-muted/60 text-[11px] uppercase tracking-wider text-bodytext">
                  <th class="px-4 py-3 font-semibold">Socio</th>
                  <th class="px-4 py-3 font-semibold">Plan</th>
                  <th class="px-4 py-3 font-semibold">Vigencia</th>
                  <th class="px-4 py-3 font-semibold">Estado</th>
                  <th class="px-4 py-3 font-semibold text-right">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-border/80">
                @for (sub of paginatedSubscriptions(); track sub.id) {
                  <tr class="hover:bg-surface-muted/60 transition-colors">
                    <td class="px-4 py-3.5">
                      <p class="font-bold text-link">{{ sub.customerName }}</p>
                      <p class="text-[11px] text-bodytext">{{ sub.customerDocumentNumber || 'Sin CI' }}</p>
                    </td>
                    <td class="px-4 py-3.5">
                      <p class="font-semibold text-link">{{ sub.planName }}</p>
                      <p class="text-[11px] text-bodytext">
                        Usos: {{ sub.usedCount }}
                        @if (sub.remainingSessions !== null && sub.remainingSessions !== undefined) {
                          · Restan {{ sub.remainingSessions }}
                        }
                      </p>
                    </td>
                    <td class="px-4 py-3.5 text-bodytext font-mono text-[11px]">
                      {{ sub.startDate }} → {{ sub.endDate }}
                    </td>
                    <td class="px-4 py-3.5">
                      <app-badge [color]="statusBadge(sub.status)" [dot]="true">{{ sub.status }}</app-badge>
                    </td>
                    <td class="px-4 py-3.5 text-right">
                      <div class="inline-flex flex-wrap justify-end gap-1">
                        @if (sub.usedCount === 0 && (sub.status === 'ACTIVE' || sub.status === 'SCHEDULED')) {
                          <button
                            type="button"
                            (click)="promptReschedule(sub)"
                            class="px-2 py-1 rounded border border-border bg-surface hover:border-primary text-[11px] font-semibold cursor-pointer"
                          >
                            Inicio
                          </button>
                        }
                        @if (sub.status === 'ACTIVE') {
                          <button
                            type="button"
                            [attr.data-testid]="'freeze-sub-btn-' + sub.id"
                            (click)="openFreezeDrawer(sub)"
                            class="px-2 py-1 rounded border border-border bg-surface hover:border-warning text-[11px] font-semibold cursor-pointer"
                          >
                            Freeze
                          </button>
                        }
                        @if (sub.status === 'FROZEN') {
                          <button
                            type="button"
                            [attr.data-testid]="'unfreeze-sub-btn-' + sub.id"
                            (click)="unfreeze(sub)"
                            class="px-2 py-1 rounded bg-lightwarning text-warning text-[11px] font-semibold cursor-pointer"
                          >
                            Reanudar
                          </button>
                        }
                        @if (sub.status !== 'CANCELLED' && sub.status !== 'EXPIRED') {
                          <button
                            type="button"
                            [attr.data-testid]="'schedules-sub-btn-' + sub.id"
                            (click)="scheduleTarget.set(sub)"
                            class="px-2 py-1 rounded border border-border bg-surface hover:border-primary text-[11px] font-semibold cursor-pointer"
                          >
                            Horarios
                          </button>
                          <button
                            type="button"
                            (click)="cancelSubscription(sub)"
                            class="px-2 py-1 rounded border border-border bg-surface text-error hover:bg-lighterror text-[11px] font-semibold cursor-pointer"
                          >
                            Anular
                          </button>
                        }
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="5" class="px-4 py-10 text-center text-bodytext">
                      Sin suscripciones registradas para los filtros actuales.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <app-table-pagination
            testId="reception-subs-pagination"
            itemLabel="suscripciones"
            [page]="subsPage()"
            [pageSize]="subsPageSize()"
            [totalItems]="filteredSubscriptions().length"
            [pageSizeOptions]="[10, 20, 50]"
            (pageChange)="subsPage.set($event)"
            (pageSizeChange)="subsPageSize.set($event); subsPage.set(0)"
          ></app-table-pagination>
        </section>

        <!-- Bitácora del día paginada (sin scrollbar interno) -->
        <section class="tecton-card overflow-hidden">
          <div class="p-4 border-b border-border bg-surface flex items-center justify-between">
            <h3 class="text-sm font-bold text-link">Bitácora de Ingresos</h3>
            <button
              type="button"
              (click)="loadLogs()"
              class="text-xs font-semibold text-primary hover:underline cursor-pointer inline-flex items-center gap-1"
            >
              <app-icon name="refresh" size="xs"></app-icon>
              <span>Refrescar</span>
            </button>
          </div>
          <div class="divide-y divide-border/80" data-testid="reception-attendance-logs">
            @for (log of logs(); track log.id) {
              <div>
              <div class="px-4 py-3 flex items-start justify-between gap-2 text-xs hover:bg-surface-muted/40 transition-colors">
                <div class="min-w-0 space-y-1">
                  <p class="font-bold text-link truncate">{{ log.customerName || 'Desconocido' }}</p>
                  @if (log.planName || log.denialReasonLabel || log.denialReason) {
                    <p class="text-[11px] text-bodytext truncate">
                      {{ log.planName || log.denialReasonLabel || log.denialReason }}
                    </p>
                  }
                  <div class="flex flex-wrap items-center gap-x-2.5 gap-y-0.5 text-[11px] text-bodytext/85">
                    <span class="font-mono" title="Fecha y hora de ingreso">
                      {{ log.checkedInAt | date:'dd/MM/yyyy HH:mm':branchTimezone() }}
                    </span>
                    <span class="px-1.5 py-0.5 rounded bg-surface-muted border border-border/60 font-medium text-link">
                      {{ log.credentialTypeLabel || log.credentialType }}
                    </span>
                    @if (log.credentialValueMasked) {
                      <span class="font-mono text-link/80">
                        CI/Cred: {{ log.credentialValueMasked }}
                      </span>
                    }
                  </div>
                </div>
                <app-badge [color]="log.decision === 'DENIED' ? 'error' : log.decision === 'GRANTED' ? 'success' : 'warning'" [dot]="true">
                  {{ log.decisionLabel || log.decision }}
                </app-badge>
              </div>
              @if (visits().get(log.id); as visit) {
                <div class="px-4 pb-3 flex flex-wrap items-center gap-1.5 text-[11px]" [attr.data-testid]="'visit-disciplines-' + log.id">
                  @if (visit.source === null) {
                    <span class="px-1.5 py-0.5 rounded bg-lightwarning text-warning font-semibold">Pendiente de revisión</span>
                  } @else {
                    @for (name of disciplineNames(visit); track name) {
                      <span class="px-1.5 py-0.5 rounded bg-lightprimary text-primary font-semibold">{{ name }}</span>
                    }
                    @if (visit.source === 'OPERATOR_OVERRIDE') {
                      <span class="text-bodytext">Ajustado por operador</span>
                    }
                  }
                  @if (visit.adjustable) {
                    <button type="button" [attr.data-testid]="'adjust-visit-btn-' + log.id"
                      (click)="adjustingVisit.set({ visit: visit, memberName: log.customerName || 'Socio' })"
                      class="ml-auto font-semibold text-primary hover:underline cursor-pointer">
                      Ajustar
                    </button>
                  }
                </div>
              }
              </div>
            } @empty {
              <div class="p-8 text-center text-xs text-bodytext">Sin ingresos registrados aún.</div>
            }
          </div>

          <app-table-pagination
            testId="reception-logs-pagination"
            itemLabel="ingresos"
            [page]="logsPage()"
            [pageSize]="logsPageSize()"
            [totalItems]="logsTotal()"
            [pageSizeOptions]="[8, 15, 25]"
            (pageChange)="onLogsPageChange($event)"
            (pageSizeChange)="onLogsPageSizeChange($event)"
          ></app-table-pagination>
        </section>
      </div>

      <app-contract-schedules-drawer
        pageDrawer
        [contract]="scheduleTarget()"
        [branchId]="activeBranchId()"
        [canManage]="canManageSubscriptions()"
        (closed)="scheduleTarget.set(null)"
      />

      <app-adjust-visit-drawer
        pageDrawer
        [visit]="adjustingVisit()?.visit ?? null"
        [memberName]="adjustingVisit()?.memberName ?? ''"
        [timezone]="branchTimezone()"
        (saved)="adjustingVisit.set(null); loadVisits()"
        (closed)="adjustingVisit.set(null)"
      />

      <!-- Drawer: Asignación de Plan / Venta POS / Autorización con Steppers Colapsables -->
      <app-drawer
        pageDrawer
        data-testid="manual-sub-drawer"
        [isOpen]="manualDrawerOpen()"
        title="Asignar Suscripción a Socio"
        subtitle="Cobra el plan en Punto de Venta o gestiona cortesías/acuerdos con control de autorización."
        [hasFooter]="true"
        width="md"
        (closed)="manualDrawerOpen.set(false)"
      >
        <div class="space-y-3">
          <app-step-section
            testId="reception-step-1"
            [stepNumber]="1"
            title="Socio, Plan y Fecha de Inicio"
            subtitle="Selecciona al socio, el plan y la fecha desde la cual corre la vigencia."
            [summary]="manualStep1Summary()"
            [expanded]="activeManualStep() === 1"
            [completed]="!!manualCustomerId() && !!manualPlanId()"
            (headerClick)="activeManualStep.set(1)"
          >
            <div class="space-y-3.5">
              <div>
                <span class="text-xs font-semibold text-link block mb-1">Socio</span>
                <app-searchable-select
                  [options]="customerSelectOptions()"
                  [value]="manualCustomerId()"
                  (valueChange)="manualCustomerId.set($event)"
                  ariaLabel="Socio"
                  testId="manual-sub-customer-select"
                  placeholder="Buscar socio por nombre o CI..."
                ></app-searchable-select>
              </div>

              <div>
                <span class="text-xs font-semibold text-link block mb-1">Plan</span>
                <app-searchable-select
                  [options]="planSelectOptions()"
                  [value]="manualPlanId()"
                  (valueChange)="onManualPlanChange($event)"
                  ariaLabel="Plan"
                  testId="manual-sub-plan-select"
                  placeholder="Buscar plan activo..."
                ></app-searchable-select>
              </div>

              <div class="space-y-2">
                <div class="flex flex-wrap items-center justify-between gap-2">
                  <label for="manual-start-date" class="text-xs font-semibold text-link">
                    Fecha de inicio (opcional)
                  </label>
                  <div class="flex items-center gap-1.5">
                    <button
                      type="button"
                      data-testid="manual-sub-date-today-btn"
                      (click)="setManualDateToday()"
                      class="px-2 py-0.5 rounded border border-border bg-surface text-[11px] font-semibold text-link hover:border-primary cursor-pointer"
                    >
                      Hoy
                    </button>
                    @if (suggestedRenewalStartDate(); as nextDate) {
                      <button
                        type="button"
                        data-testid="manual-sub-date-after-active-btn"
                        (click)="manualStartDate.set(nextDate)"
                        class="px-2 py-0.5 rounded border border-primary/40 bg-lightprimary/40 text-[11px] font-semibold text-primary hover:bg-lightprimary cursor-pointer"
                      >
                        Al vencer actual ({{ nextDate }})
                      </button>
                    }
                  </div>
                </div>
                @if (latestCustomerActiveSub(); as currentSub) {
                  <p class="text-[11px] text-bodytext">
                    Membresía actual: <strong>{{ currentSub.planName }}</strong> (vence el {{ currentSub.endDate }}).
                  </p>
                }
                <input
                  id="manual-start-date"
                  type="date"
                  [ngModel]="manualStartDate()"
                  (ngModelChange)="manualStartDate.set($event)"
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link"
                />
              </div>

              <div class="flex justify-end pt-1">
                <button
                  type="button"
                  (click)="activeManualStep.set(2)"
                  class="px-3 py-1.5 rounded-lg bg-lightprimary text-primary text-xs font-bold hover:bg-primary hover:text-white transition-colors cursor-pointer"
                >
                  Continuar a Cobro / Asignación →
                </button>
              </div>
            </div>
          </app-step-section>

          <app-step-section
            testId="reception-step-2"
            [stepNumber]="2"
            title="Cobro POS o Asignación Especial"
            subtitle="Envía al Punto de Venta o gestiona autorización de supervisor."
            [summary]="manualStep2Summary()"
            [expanded]="activeManualStep() === 2"
            [completed]="false"
            (headerClick)="activeManualStep.set(2)"
          >
            <div class="space-y-3">
              @if (!manualPlanId()) {
                <p class="text-xs text-bodytext italic">
                  Selecciona primero un socio y un plan en el paso 1 para ver las opciones de cobro o asignación.
                </p>
              }

              @if (selectedPlanHasCatalogTrigger()) {
                <div class="p-3.5 rounded-lg border border-primary/30 bg-lightprimary/20 space-y-2.5">
                  <p class="text-xs font-bold text-link">Cobro Recomendado en Punto de Venta</p>
                  <p class="text-[11px] text-bodytext">
                    Este plan se activa automáticamente al confirmar su pago en POS.
                  </p>
                  @if (!hasOpenCashShift()) {
                    <div
                      data-testid="reception-closed-shift-warning"
                      class="p-2.5 rounded-lg border border-warning/50 bg-lightwarning text-warning text-xs font-semibold"
                    >
                      No hay un turno de caja abierto en esta sucursal. Abre tu caja primero para poder cobrar o enviar al carrito POS.
                    </div>
                  }
                  <div class="flex flex-wrap gap-2">
                    <button
                      type="button"
                      data-testid="reception-pay-pos-now-btn"
                      [disabled]="!manualCustomerId() || !hasOpenCashShift()"
                      (click)="sendManualSelectionToPos(true)"
                      class="px-3 py-1.5 rounded bg-primary text-white text-xs font-bold hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
                    >
                      Cobrar en POS ahora
                    </button>
                    <button
                      type="button"
                      data-testid="reception-park-cart-btn"
                      [disabled]="!manualCustomerId() || !hasOpenCashShift()"
                      (click)="sendManualSelectionToPos(false)"
                      class="px-3 py-1.5 rounded border border-primary text-primary text-xs font-semibold hover:bg-lightprimary disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
                    >
                      Enviar a carrito en espera
                    </button>
                  </div>
                </div>
              }

              @if (manualPlanId() && !canAssignWithoutPayment()) {
                <div class="p-3.5 rounded-lg border border-warning/50 bg-lightwarning/20 space-y-3" data-testid="reception-auth-required-box">
                  <div>
                    <p class="text-xs font-bold text-warning">Autorización Requerida para Asignar sin Cobro</p>
                    <p class="text-[11px] text-bodytext">
                      No cuentas con permiso directo para otorgar membresías sin pago en POS. Valida con PIN de supervisor o envía una solicitud remota.
                    </p>
                  </div>

                  <div class="grid grid-cols-1 sm:grid-cols-12 gap-2 items-end">
                    <div class="sm:col-span-7">
                      <label for="manual-sup-pin" class="block text-[11px] font-semibold text-link mb-1">PIN Presencial de Supervisor</label>
                      <input
                        id="manual-sup-pin"
                        type="password"
                        [ngModel]="supervisorPin()"
                        (ngModelChange)="supervisorPin.set($event)"
                        placeholder="PIN numérico"
                        class="w-full px-2.5 py-1.5 rounded border border-border bg-surface text-xs text-link"
                      />
                    </div>
                    <div class="sm:col-span-5">
                      <button
                        type="button"
                        data-testid="reception-submit-pin-auth-btn"
                        [disabled]="!manualCustomerId() || !supervisorPin().trim()"
                        (click)="createManualWithPin()"
                        class="w-full px-2.5 py-1.5 rounded bg-warning text-white text-xs font-bold disabled:opacity-50 cursor-pointer"
                      >
                        Validar PIN y asignar
                      </button>
                    </div>
                  </div>

                  <div class="pt-2 border-t border-warning/30 space-y-2">
                    <label for="manual-auth-justification" class="block text-[11px] font-semibold text-link">
                      O Solicitar Autorización Remota (Gerencia / Admin)
                    </label>
                    <input
                      id="manual-auth-justification"
                      type="text"
                      [ngModel]="authJustification()"
                      (ngModelChange)="authJustification.set($event)"
                      placeholder="Motivo: cortesía, acuerdo corporativo..."
                      class="w-full px-2.5 py-1.5 rounded border border-border bg-surface text-xs text-link"
                    />
                    @if (!pendingAuthRequest()) {
                      <button
                        type="button"
                        data-testid="reception-request-remote-auth-btn"
                        [disabled]="!manualCustomerId() || !authJustification().trim() || isSubmittingAuth()"
                        (click)="requestRemoteAuthorization()"
                        class="px-3 py-1.5 rounded border border-warning text-warning text-xs font-semibold hover:bg-lightwarning disabled:opacity-50 cursor-pointer"
                      >
                        {{ isSubmittingAuth() ? 'Enviando...' : 'Solicitar autorización de supervisor' }}
                      </button>
                    } @else {
                      <div class="flex flex-wrap items-center justify-between gap-2 p-2 rounded bg-surface border border-border text-xs">
                        <span class="text-bodytext">
                          Solicitud <strong>#{{ pendingAuthRequest()!.id.slice(0, 8) }}</strong> ({{ pendingAuthRequest()!.status }})
                        </span>
                        <button
                          type="button"
                          data-testid="reception-verify-remote-auth-btn"
                          [disabled]="!manualCustomerId()"
                          (click)="verifyAndAssignRemoteAuthorization()"
                          class="px-3 py-1.5 rounded bg-primary text-white text-xs font-bold hover:bg-primaryemphasis cursor-pointer"
                        >
                          Verificar aprobación y asignar
                        </button>
                      </div>
                    }
                  </div>
                </div>
              }
            </div>
          </app-step-section>
        </div>

        <div drawerFooter class="flex justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="manualDrawerOpen.set(false)">
            Cancelar
          </app-button>
          @if (canAssignWithoutPayment()) {
            <app-button
              variant="primary"
              size="sm"
              data-testid="confirm-manual-sub-btn"
              [disabled]="!manualCustomerId() || !manualPlanId()"
              (btnClick)="createManualSubscription()"
            >
              Asignar sin pago
            </app-button>
          }
        </div>
      </app-drawer>

      <!-- Drawer: Freeze -->
      <app-drawer
        [isOpen]="freezeDrawerOpen()"
        title="Congelar Suscripción (Freeze)"
        [subtitle]="freezeTarget()?.customerName || ''"
        [hasFooter]="true"
        width="md"
        (closed)="freezeDrawerOpen.set(false)"
      >
        <div class="space-y-4">
          <div>
            <label for="freeze-start" class="text-xs font-semibold text-link block mb-1">Desde</label>
            <input
              id="freeze-start"
              type="date"
              [ngModel]="freezeStart()"
              (ngModelChange)="freezeStart.set($event)"
              class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link"
            />
          </div>
          <div>
            <label for="freeze-end" class="text-xs font-semibold text-link block mb-1">Hasta</label>
            <input
              id="freeze-end"
              type="date"
              [ngModel]="freezeEnd()"
              (ngModelChange)="freezeEnd.set($event)"
              class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link"
            />
          </div>
          <div>
            <label for="freeze-reason" class="text-xs font-semibold text-link block mb-1">Motivo</label>
            <input
              id="freeze-reason"
              type="text"
              [ngModel]="freezeReason()"
              (ngModelChange)="freezeReason.set($event)"
              placeholder="Ej: Viaje laboral / Reposo médico"
              class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link"
            />
          </div>
        </div>
        <div drawerFooter class="flex justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="freezeDrawerOpen.set(false)">
            Cancelar
          </app-button>
          <app-button variant="accent" size="sm" (btnClick)="confirmFreeze()">
            Aplicar Freeze
          </app-button>
        </div>
      </app-drawer>
    </app-page-wrapper>
  `,
})
export class ReceptionComponent implements OnInit {
  private readonly subscriptionService = inject(SubscriptionService);
  readonly accessService = inject(AccessControlService);
  private readonly customerService = inject(CustomerService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly notificationService = inject(NotificationService, { optional: true });
  private readonly accessAudioService = inject(AccessAudioService);
  private readonly configurationService = inject(ConfigurationService, { optional: true });
  private readonly authService = inject(AuthService, { optional: true });
  private readonly catalogService = inject(CatalogService, { optional: true });
  private readonly financeService = inject(FinanceService, { optional: true });
  private readonly posHeldCartsService = inject(PosHeldCartsService);
  private readonly attributionService = inject(AttributionService);
  private readonly router = inject(Router, { optional: true });

  readonly dishes = signal<DishPriceDto[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly supervisorPin = signal<string>('');
  readonly authJustification = signal<string>('');
  readonly pendingAuthRequest = signal<ShiftAuthorizationDto | null>(null);
  readonly isSubmittingAuth = signal<boolean>(false);

  readonly audioConfig = signal<AccessAudioConfig>(DEFAULT_ACCESS_AUDIO_CONFIG);
  readonly receptionAudioEnabled = signal<boolean>(false);
  readonly branchTimezone = computed<string>(
    () => this.branchContextService.activeBranch?.()?.timezone || 'America/La_Paz'
  );

  readonly kpis = signal<SubscriptionSummaryKpisDto>({
    activeCount: 0,
    scheduledCount: 0,
    frozenCount: 0,
    expiringSoonCount: 0,
    expiredCount: 0,
  });
  readonly subscriptions = signal<CustomerSubscriptionDto[]>([]);
  readonly logs = signal<AttendanceLogDto[]>([]);
  readonly plans = signal<SubscriptionPlanDto[]>([]);
  readonly directory = signal<CustomerDirectoryItemDto[]>([]);

  readonly subsSearch = signal<string>('');
  readonly subsPage = signal<number>(0);
  readonly subsPageSize = signal<number>(10);
  readonly logsPage = signal<number>(0);
  readonly logsPageSize = signal<number>(8);
  readonly logsTotal = signal<number>(0);
  readonly visits = signal<Map<string, VisitReview>>(new Map());
  readonly adjustingVisit = signal<{ visit: VisitReview; memberName: string } | null>(null);
  readonly scheduleTarget = signal<CustomerSubscriptionDto | null>(null);
  readonly activeBranchId = computed(() => this.branchContextService.activeBranchId() || null);
  readonly canManageSubscriptions = computed(() => this.authService?.hasPermission?.('subscriptions:manage') ?? true);

  readonly statusFilter = signal<SubscriptionStatus | ''>('');
  readonly expiringSoonOnly = signal<boolean>(false);

  readonly checkInType = signal<CheckInCredentialType>('CI');
  readonly checkInValue = signal<string>('');
  readonly isCheckingIn = signal<boolean>(false);
  readonly lastCheckInResult = signal<CheckInResultDto | null>(null);

  readonly manualDrawerOpen = signal<boolean>(false);
  readonly activeManualStep = signal<1 | 2>(1);
  readonly manualCustomerId = signal<string>('');
  readonly manualPlanId = signal<string>('');
  readonly manualStartDate = signal<string>('');

  readonly filteredSubscriptions = computed<CustomerSubscriptionDto[]>(() => {
    const q = this.subsSearch().trim().toLowerCase();
    const list = this.subscriptions();
    if (!q) return list;
    return list.filter((s) =>
      `${s.customerName} ${s.customerDocumentNumber ?? ''} ${s.planName}`.toLowerCase().includes(q)
    );
  });

  readonly paginatedSubscriptions = computed<CustomerSubscriptionDto[]>(() => {
    const start = this.subsPage() * this.subsPageSize();
    return this.filteredSubscriptions().slice(start, start + this.subsPageSize());
  });

  readonly manualStep1Summary = computed<string>(() => {
    const cust = this.directory().find((c) => c.id === this.manualCustomerId())?.fullName || 'Sin socio';
    const plan = this.plans().find((p) => p.id === this.manualPlanId())?.name || 'Sin plan';
    return `${cust} · ${plan}`;
  });

  readonly manualStep2Summary = computed<string>(() => {
    if (!this.manualPlanId()) return 'Selecciona socio y plan primero';
    return this.selectedPlanHasCatalogTrigger() ? 'Cobro POS o Autorización' : 'Asignación manual';
  });

  readonly customerSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.directory().map((c) => ({
      value: c.id,
      label: c.fullName,
      code: c.documentNumber || undefined,
      sublabel: c.phone || 'Sin teléfono',
    }))
  );

  readonly planSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.plans().map((p) => ({
      value: p.id,
      label: p.name,
      sublabel: p.planMode === 'DURATION' ? `${p.durationDays} días` : `${p.totalSessions} sesiones`,
    }))
  );

  readonly selectedManualPlan = computed<SubscriptionPlanDto | null>(
    () => this.plans().find((p) => p.id === this.manualPlanId()) ?? null
  );

  readonly selectedPlanHasCatalogTrigger = computed<boolean>(() =>
    Boolean(
      this.selectedManualPlan()?.triggers?.some(
        (t) => t.isActive && t.triggerSource === 'CATALOG_ITEM' && !!t.catalogItemId
      )
    )
  );

  readonly isSelectedPlanFreeOnboardingOnly = computed<boolean>(() => {
    const active = (this.selectedManualPlan()?.triggers ?? []).filter((t) => t.isActive);
    return active.length > 0 && active.every((t) => t.triggerSource === 'CUSTOMER_ONBOARDING');
  });

  readonly hasOpenCashShift = computed<boolean>(() =>
    typeof this.financeService?.hasOpenShift === 'function' ? this.financeService.hasOpenShift() : true
  );

  readonly canAssignWithoutPayment = computed<boolean>(() => {
    const hasPerm =
      typeof this.authService?.hasPermission === 'function'
        ? this.authService.hasPermission('subscriptions:assign_without_payment')
        : false;
    const isAdmin =
      typeof this.authService?.hasRole === 'function'
        ? this.authService.hasRole('ADMIN_TENANT') || this.authService.hasRole('SUPERADMIN')
        : false;
    return hasPerm || isAdmin || this.isSelectedPlanFreeOnboardingOnly();
  });

  readonly latestCustomerActiveSub = computed<CustomerSubscriptionDto | null>(() => {
    const custId = this.manualCustomerId();
    if (!custId) return null;
    const activeOrScheduled = this.subscriptions().filter(
      (s) => s.customerId === custId && (s.status === 'ACTIVE' || s.status === 'SCHEDULED')
    );
    if (activeOrScheduled.length === 0) return null;
    return activeOrScheduled.reduce((latest, cur) => (cur.endDate > latest.endDate ? cur : latest));
  });

  readonly suggestedRenewalStartDate = computed<string | null>(() => {
    const latest = this.latestCustomerActiveSub();
    if (!latest?.endDate) return null;
    const parts = latest.endDate.split('-').map(Number);
    if (parts.length !== 3 || parts.some((n) => Number.isNaN(n))) return null;
    const utcNext = new Date(Date.UTC(parts[0], parts[1] - 1, parts[2] + 1));
    return utcNext.toISOString().slice(0, 10);
  });

  readonly freezeDrawerOpen = signal<boolean>(false);
  readonly freezeTarget = signal<CustomerSubscriptionDto | null>(null);
  readonly freezeStart = signal<string>(new Date().toISOString().slice(0, 10));
  readonly freezeEnd = signal<string>(new Date().toISOString().slice(0, 10));
  readonly freezeReason = signal<string>('');

  ngOnInit(): void {
    this.loadAll();
    void this.accessService.refreshPendingCount();
    const branchId = this.branchContextService.activeBranchId() || null;
    if (typeof this.financeService?.loadCurrentShift === 'function') {
      this.financeService.loadCurrentShift(branchId || undefined).subscribe({ error: () => undefined });
    }
    this.configurationService?.loadRuntimeParameters?.('BRANCH', 'GYM', branchId).subscribe({
      next: (params) => {
        const parsed = parseAccessAudioConfig(params);
        this.audioConfig.set(parsed);
        this.receptionAudioEnabled.set(parsed.receptionAudioEnabled);
      },
      error: () => undefined,
    });
  }

  loadAll(): void {
    this.loadKpis();
    this.loadSubscriptions();
    this.loadLogs();
    this.subscriptionService.listPlans(true).subscribe({
      next: (list) => this.plans.set(list ?? []),
    });
    this.customerService.loadDirectory().subscribe({
      next: (list) => this.directory.set(list ?? []),
    });
    const branchId = this.branchContextService.activeBranchId() || undefined;
    if (typeof this.catalogService?.getDishes === 'function') {
      this.catalogService.getDishes(branchId, false).subscribe({
        next: (list) => this.dishes.set(list ?? []),
      });
    }
    if (typeof this.catalogService?.getCombos === 'function') {
      this.catalogService.getCombos(branchId).subscribe({
        next: (list) => this.combos.set(list ?? []),
      });
    }
  }

  loadKpis(): void {
    this.subscriptionService.getKpis().subscribe({
      next: (res) => this.kpis.set(res),
    });
  }

  loadSubscriptions(): void {
    this.subscriptionService
      .listSubscriptions({
        status: this.statusFilter(),
        expiringSoon: this.expiringSoonOnly(),
      })
      .subscribe({
        next: (list) => this.subscriptions.set(list ?? []),
      });
  }

  loadLogs(): void {
    const branchId = this.branchContextService.activeBranchId() || undefined;
    this.accessService.listLogs({ branchId, page: this.logsPage(), size: this.logsPageSize() }).subscribe({
      next: (res) => {
        const content = res?.content ?? [];
        this.logs.set(content);
        this.logsTotal.set(res?.totalElements ?? content.length);
        this.loadVisits();
      },
    });
  }

  /** A qué disciplina cuentan los ingresos que se ven en la bitácora. */
  loadVisits(): void {
    const branchId = this.branchContextService.activeBranchId();
    const days = this.logs()
      .map((log) => formatDate(log.checkedInAt, 'yyyy-MM-dd', 'en-US', this.utcOffset(log.checkedInAt)))
      .sort();
    this.visits.set(new Map());
    if (!branchId || days.length === 0 || !this.canSeeVisits()) return;
    const last = days[days.length - 1];
    const earliest = formatDate(Date.parse(`${last}T00:00:00Z`) - 30 * 86_400_000, 'yyyy-MM-dd', 'en-US', 'UTC');
    this.attributionService.listVisits(branchId, days[0] > earliest ? days[0] : earliest, last).subscribe({
      next: (rows) => this.visits.set(new Map(rows.map((row) => [row.attendanceId, row]))),
      error: () => undefined,
    });
  }

  disciplineNames(visit: VisitReview): string[] {
    return visit.disciplineIds.map((id) => visit.options.find((o) => o.disciplineId === id)?.name ?? 'Disciplina');
  }

  private utcOffset(instant: string): string {
    const name = new Intl.DateTimeFormat('en-US', { timeZone: this.branchTimezone(), timeZoneName: 'longOffset' })
      .formatToParts(new Date(instant))
      .find((part) => part.type === 'timeZoneName')?.value;
    return name?.replace('GMT', '') || '+00:00';
  }

  private canSeeVisits(): boolean {
    const auth = this.authService;
    if (!auth?.hasPermission) return true;
    return auth.hasPermission('compensation:read') || auth.hasPermission('compensation:override_attendance');
  }

  onLogsPageChange(nextPage: number): void {
    this.logsPage.set(nextPage);
    this.loadLogs();
  }

  onLogsPageSizeChange(nextSize: number): void {
    this.logsPageSize.set(nextSize);
    this.logsPage.set(0);
    this.loadLogs();
  }

  async performCheckIn(): Promise<void> {
    const value = this.checkInValue().trim();
    if (!value || this.isCheckingIn()) {
      return;
    }
    this.isCheckingIn.set(true);
    try {
      const result = await this.accessService.checkInWithOfflineFallback(this.checkInType(), value);
      this.lastCheckInResult.set(result);
      if (this.receptionAudioEnabled()) {
        this.accessAudioService.announce(result, this.audioConfig());
      }
      this.checkInValue.set('');
      this.loadKpis();
      this.loadSubscriptions();
      this.loadLogs();
    } finally {
      this.isCheckingIn.set(false);
    }
  }

  async syncOfflineQueue(): Promise<void> {
    const res = await this.accessService.syncPendingAttendance();
    this.notificationService?.show(
      'success',
      `Se conciliaron ${res.totalProcessed} marcación(es) offline.`
    );
    this.loadLogs();
  }

  openManualDrawer(): void {
    const branchId = this.branchContextService.activeBranchId() || undefined;
    if (typeof this.financeService?.loadCurrentShift === 'function') {
      this.financeService.loadCurrentShift(branchId).subscribe({ error: () => undefined });
    }
    this.activeManualStep.set(1);
    this.manualDrawerOpen.set(true);
  }

  onManualPlanChange(planId: string): void {
    this.manualPlanId.set(planId);
    this.pendingAuthRequest.set(null);
    this.supervisorPin.set('');
  }

  setManualDateToday(): void {
    const now = new Date();
    const y = now.getFullYear();
    const m = String(now.getMonth() + 1).padStart(2, '0');
    const d = String(now.getDate()).padStart(2, '0');
    this.manualStartDate.set(`${y}-${m}-${d}`);
  }

  sendManualSelectionToPos(immediate: boolean): void {
    const cust = this.directory().find((c) => c.id === this.manualCustomerId());
    const plan = this.selectedManualPlan();
    if (!cust || !plan) return;
    const payload = this.buildPosPayloadForReception(cust, plan);
    if (!payload) {
      this.notificationService?.show('warning', 'El plan seleccionado no tiene un ítem POS vinculado.');
      return;
    }

    this.manualDrawerOpen.set(false);
    if (immediate) {
      this.posHeldCartsService.stageImmediateCheckout(payload);
      void this.router?.navigate(['/pos']);
    } else {
      this.posHeldCartsService.parkCart(payload);
      this.notificationService?.show('success', `Plan "${plan.name}" enviado a carritos en espera del POS.`);
    }
  }

  createManualWithPin(): void {
    const pin = this.supervisorPin().trim();
    if (!pin) return;
    this.submitManualAssignment({ supervisorPin: pin });
  }

  requestRemoteAuthorization(): void {
    const branchId = this.branchContextService.activeBranchId();
    const planId = this.manualPlanId();
    const justification = this.authJustification().trim();
    if (!branchId || !planId || !justification || !this.financeService) {
      return;
    }
    this.isSubmittingAuth.set(true);
    this.financeService
      .createAuthorization({
        branchId,
        requestType: 'SUBSCRIPTION_UNPAID',
        referenceId: planId,
        amount: 0,
        justification,
      })
      .subscribe({
        next: (created) => {
          this.isSubmittingAuth.set(false);
          this.pendingAuthRequest.set(created);
          this.notificationService?.show('info', 'Solicitud enviada al supervisor para aprobación.');
        },
        error: () => {
          this.isSubmittingAuth.set(false);
        },
      });
  }

  verifyAndAssignRemoteAuthorization(): void {
    const pending = this.pendingAuthRequest();
    if (!pending || !this.financeService) return;
    this.financeService.getAuthorizationById(pending.id).subscribe({
      next: (fresh) => {
        this.pendingAuthRequest.set(fresh);
        if (fresh.status === 'APPROVED') {
          this.submitManualAssignment({ authorizationRequestId: fresh.id });
        } else if (fresh.status === 'REJECTED') {
          this.notificationService?.show('error', fresh.decisionNotes || 'Solicitud rechazada por el supervisor.');
          this.pendingAuthRequest.set(null);
        } else {
          this.notificationService?.show('warning', 'La autorización aún está pendiente de aprobación.');
        }
      },
    });
  }

  createManualSubscription(): void {
    this.submitManualAssignment();
  }

  private submitManualAssignment(authExtras?: {
    supervisorPin?: string;
    authorizationRequestId?: string;
  }): void {
    if (!this.manualCustomerId() || !this.manualPlanId()) {
      return;
    }
    this.subscriptionService
      .createManualSubscription({
        customerId: this.manualCustomerId(),
        planId: this.manualPlanId(),
        branchId: this.branchContextService.activeBranchId() || null,
        startDate: this.manualStartDate() || null,
        supervisorPin: authExtras?.supervisorPin ?? null,
        authorizationRequestId: authExtras?.authorizationRequestId ?? null,
      })
      .subscribe({
        next: () => {
          this.manualDrawerOpen.set(false);
          this.manualCustomerId.set('');
          this.manualPlanId.set('');
          this.manualStartDate.set('');
          this.supervisorPin.set('');
          this.authJustification.set('');
          this.pendingAuthRequest.set(null);
          this.loadKpis();
          this.loadSubscriptions();
          this.notificationService?.show('success', 'Suscripción manual activada.');
        },
      });
  }

  private buildPosPayloadForReception(
    customer: CustomerDirectoryItemDto,
    plan: SubscriptionPlanDto
  ): HeldCartPayload | null {
    return this.posHeldCartsService.buildSubscriptionCartPayload({
      source: 'SUBSCRIPTIONS',
      customer: {
        id: customer.id,
        fullName: customer.fullName,
        documentNumber: customer.documentNumber ?? null,
        phone: customer.phone ?? null,
      },
      plan,
      dishes: this.dishes(),
      combos: this.combos(),
    });
  }

  promptReschedule(sub: CustomerSubscriptionDto): void {
    if (typeof window === 'undefined') {
      return;
    }
    const nextDate = window.prompt('Nueva fecha de inicio (YYYY-MM-DD):', sub.startDate);
    if (!nextDate || nextDate.trim() === sub.startDate) {
      return;
    }
    this.subscriptionService.rescheduleStartDate(sub.id, nextDate.trim()).subscribe({
      next: () => {
        this.loadSubscriptions();
        this.loadKpis();
        this.notificationService?.show('success', 'Fecha de inicio actualizada.');
      },
    });
  }

  openFreezeDrawer(sub: CustomerSubscriptionDto): void {
    this.freezeTarget.set(sub);
    const today = new Date().toISOString().slice(0, 10);
    this.freezeStart.set(today);
    this.freezeEnd.set(today);
    this.freezeReason.set('');
    this.freezeDrawerOpen.set(true);
  }

  confirmFreeze(): void {
    const target = this.freezeTarget();
    if (!target) {
      return;
    }
    this.subscriptionService
      .freezeSubscription(target.id, {
        freezeStartDate: this.freezeStart(),
        freezeEndDate: this.freezeEnd(),
        reason: this.freezeReason().trim() || undefined,
      })
      .subscribe({
        next: () => {
          this.freezeDrawerOpen.set(false);
          this.loadSubscriptions();
          this.loadKpis();
          this.notificationService?.show('success', 'Suscripción congelada y vigencia extendida.');
        },
      });
  }

  unfreeze(sub: CustomerSubscriptionDto): void {
    this.subscriptionService.unfreezeSubscription(sub.id).subscribe({
      next: () => {
        this.loadSubscriptions();
        this.loadKpis();
        this.notificationService?.show('success', 'Suscripción reanudada.');
      },
    });
  }

  cancelSubscription(sub: CustomerSubscriptionDto): void {
    if (typeof window === 'undefined') {
      return;
    }
    const reason = window.prompt('Motivo de anulación:', 'Corrección administrativa');
    if (!reason || !reason.trim()) {
      return;
    }
    this.subscriptionService.cancelSubscription(sub.id, reason.trim()).subscribe({
      next: () => {
        this.loadSubscriptions();
        this.loadKpis();
        this.notificationService?.show('success', 'Suscripción anulada.');
      },
    });
  }

  statusBadge(status: SubscriptionStatus): 'success' | 'info' | 'warning' | 'error' | 'neutral' {
    switch (status) {
      case 'ACTIVE':
        return 'success';
      case 'SCHEDULED':
        return 'info';
      case 'FROZEN':
        return 'warning';
      case 'EXPIRED':
      case 'CANCELLED':
        return 'error';
      default:
        return 'neutral';
    }
  }
}

import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import QRCode from 'qrcode';
import { CustomerService } from '../../../core/services/customer.service';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { AccessControlService } from '../../../core/services/access-control.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import { CatalogService } from '../../../core/services/catalog.service';
import { FinanceService } from '../../../core/services/finance.service';
import { AuthService } from '../../../core/services/auth.service';
import { HeldCartPayload, PosHeldCartsService } from '../../../core/services/pos-held-carts.service';
import { ComboDto, DishPriceDto } from '../../../core/models/catalog.models';
import { resolveMediaUrl } from '../../../core/config/runtime-env';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../../core/models/lifecycle.models';
import {
  AccessCredentialDto,
  CreateCustomerRequest,
  CustomerDocumentType,
  CustomerDto,
  CustomerStatus,
  CustomerSubscriptionDto,
  SubscriptionPlanDto,
} from '../../../core/models/gym.models';
import {
  BadgeComponent,
  ButtonComponent,
  CameraCaptureModalComponent,
  DrawerComponent,
  IconComponent,
  ImageCropperModalComponent,
  LifecycleImpactModalComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  StepSectionComponent,
  TablePaginationComponent,
} from '../../../shared/components/ui';

@Component({
  selector: 'app-gym-members',
  standalone: true,
  imports: [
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
    LifecycleImpactModalComponent,
    CameraCaptureModalComponent,
    ImageCropperModalComponent,
  ],
  template: `
    <app-page-wrapper
      [title]="pageTitle()"
      [subtitle]="pageSubtitle()"
    >
      <div pageActions class="flex items-center gap-2">
        <app-button
          variant="primary"
          size="md"
          data-testid="new-member-btn"
          (btnClick)="openCreateDrawer()"
        >
          <app-icon name="user-plus" size="sm" class="mr-1.5"></app-icon>
          {{ hasSubscriptionsModule() ? 'Nuevo Socio' : 'Nuevo Cliente' }}
        </app-button>
      </div>

      <!-- Contenedor único estilo Stitch: Buscador integrado + Tabla + Paginación -->
      <section class="tecton-card overflow-hidden">
        <div class="p-4 border-b border-border bg-surface flex flex-col sm:flex-row sm:items-center gap-3">
          <div class="relative flex-1">
            <app-icon
              name="magnifer"
              size="sm"
              class="text-bodytext absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
            ></app-icon>
            <input
              type="search"
              data-testid="members-search-input"
              [ngModel]="searchQuery()"
              (ngModelChange)="onSearchChange($event)"
              placeholder="Buscar por CI, nombre completo o teléfono..."
              class="w-full pl-9 pr-3 py-2 text-sm rounded-[7px] border border-border bg-surface-muted/50 text-link focus:bg-surface focus:border-primary focus:outline-none"
            />
          </div>

          <div class="flex items-center gap-2 shrink-0">
            <select
              data-testid="members-status-filter"
              [ngModel]="statusFilter()"
              (ngModelChange)="onStatusFilterChange($event)"
              class="px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
              aria-label="Filtrar por estado de socio"
            >
              <option value="">Todos los estados</option>
              <option value="ACTIVE">Activos</option>
              <option value="INACTIVE">Inactivos</option>
            </select>

            <app-button variant="neutral" size="sm" (btnClick)="loadCustomers()">
              <app-icon name="refresh" size="sm" class="mr-1"></app-icon>
              Actualizar
            </app-button>
          </div>
        </div>

        @if (isLoading()) {
          <div class="p-10 text-center text-sm text-bodytext">Cargando directorio...</div>
        } @else if (customers().length === 0) {
          <div class="p-12 text-center space-y-3">
            <app-icon name="users-group" size="xl" class="mx-auto text-bodytext opacity-50"></app-icon>
            <h3 class="text-base font-bold text-link">Sin registros encontrados con este criterio</h3>
            <p class="text-xs text-bodytext max-w-md mx-auto">
              Registra al primer socio para emitir automáticamente su código QR digital y activar promociones de bienvenida configuradas.
            </p>
            <app-button variant="primary" size="sm" (btnClick)="openCreateDrawer()">
              {{ hasSubscriptionsModule() ? 'Registrar primer socio' : 'Registrar primer cliente' }}
            </app-button>
          </div>
        } @else {
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse" data-testid="members-table">
              <thead>
                <tr class="border-b border-border bg-surface-muted/60 text-[11px] uppercase tracking-wider text-bodytext">
                  <th class="px-5 py-3.5 font-semibold">{{ hasSubscriptionsModule() ? 'Socio' : 'Cliente' }}</th>
                  <th class="px-5 py-3.5 font-semibold">Contacto</th>
                  <th class="px-5 py-3.5 font-semibold">Emergencia</th>
                  <th class="px-5 py-3.5 font-semibold">Estado</th>
                  <th class="px-5 py-3.5 font-semibold text-right">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-border/80 text-sm">
                @for (member of customers(); track member.id) {
                  <tr
                    [attr.data-testid]="'member-row-' + member.id"
                    (click)="openInspectOrEdit(member)"
                    class="hover:bg-surface-muted/60 cursor-pointer transition-colors"
                    [class.bg-lightprimary/40]="selectedMember()?.id === member.id && drawerOpen()"
                  >
                    <td class="px-5 py-3.5">
                      <div class="flex items-center gap-3">
                        @if (resolvePhoto(member.photoUrl); as photo) {
                          <img
                            [src]="photo"
                            [alt]="member.fullName"
                            class="w-10 h-10 rounded-full object-cover border border-border shrink-0"
                          />
                        } @else {
                          <div class="w-10 h-10 rounded-full bg-lightprimary text-primary font-bold text-xs flex items-center justify-center shrink-0">
                            {{ initials(member.fullName) }}
                          </div>
                        }
                        <div class="min-w-0">
                          <p class="font-bold text-link truncate">{{ member.fullName }}</p>
                          <p class="text-[11px] text-bodytext truncate">
                            {{ member.documentType }} {{ member.documentNumber || 'Sin documento' }}
                            @if (member.email) { · {{ member.email }} }
                          </p>
                        </div>
                      </div>
                    </td>
                    <td class="px-5 py-3.5 text-xs font-medium text-link">{{ member.phone || '—' }}</td>
                    <td class="px-5 py-3.5 text-xs text-bodytext">
                      {{ member.fitnessProfile?.emergencyContactName || 'Sin registro' }}
                    </td>
                    <td class="px-5 py-3.5">
                      <app-badge [color]="member.status === 'ACTIVE' ? 'success' : 'neutral'" [dot]="true">
                        {{ member.status === 'ACTIVE' ? 'ACTIVO' : 'INACTIVO' }}
                      </app-badge>
                    </td>
                    <td class="px-5 py-3.5 text-right" (click)="$event.stopPropagation()">
                      <div class="inline-flex items-center gap-1.5">
                        <button
                          type="button"
                          [attr.data-testid]="'member-edit-btn-' + member.id"
                          (click)="openEditDrawer(member)"
                          class="px-2.5 py-1.5 rounded-md border border-border bg-surface text-xs font-semibold text-link hover:border-primary hover:text-primary cursor-pointer transition-colors"
                        >
                          Ficha / QR
                        </button>
                        <button
                          type="button"
                          [attr.data-testid]="'toggle-member-btn-' + member.id"
                          (click)="toggleMemberStatus(member)"
                          class="px-2.5 py-1.5 rounded-md border border-border bg-surface text-xs font-semibold text-bodytext hover:text-link cursor-pointer transition-colors"
                        >
                          {{ member.status === 'ACTIVE' ? 'Desactivar' : 'Reactivar' }}
                        </button>
                        @if (canDeleteCustomers()) {
                          <button
                            type="button"
                            [attr.data-testid]="'archive-member-btn-' + member.id"
                            (click)="openMemberLifecycle(member, 'DELETE')"
                            class="px-2.5 py-1.5 rounded-md border border-error/30 bg-surface text-xs font-semibold text-error hover:bg-error/10 cursor-pointer transition-colors"
                          >
                            Archivar
                          </button>
                        }
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <app-table-pagination
            testId="members-pagination"
            [itemLabel]="hasSubscriptionsModule() ? 'socios' : 'clientes'"
            [page]="page()"
            [pageSize]="pageSize()"
            [totalItems]="totalElements()"
            [pageSizeOptions]="[10, 20, 50]"
            (pageChange)="onPageChange($event)"
            (pageSizeChange)="onPageSizeChange($event)"
          ></app-table-pagination>
        }
      </section>

      <!-- Drawer relativo push-container de Ficha, Edición, Foto y QR -->
      <app-drawer
        pageDrawer
        [isOpen]="drawerOpen()"
        [title]="drawerTitle()"
        [subtitle]="drawerSubtitle()"
        [isDirty]="isDirty()"
        [hasFooter]="true"
        width="lg"
        (closed)="handleDrawerClosed()"
      >
        <form class="space-y-5" (ngSubmit)="saveMember()">
          <!-- Tarjeta Inline Handoff a POS al crear socio con plan pago (OBS-032 / BUG-1008) -->
          @if (handoffPendingMember(); as handoff) {
            <div
              class="p-4 rounded-xl border border-primary/40 bg-lightprimary/20 space-y-3"
              data-testid="member-plan-handoff-card"
            >
              <div class="flex items-start justify-between gap-2">
                <div>
                  <h3 class="text-sm font-bold text-link">Socio registrado: cobra su plan en POS</h3>
                  <p class="text-xs text-bodytext">
                    Para activar <strong>{{ handoff.plan.name }}</strong> para <strong>{{ handoff.customer.fullName }}</strong>, registra el cobro en Punto de Venta:
                  </p>
                </div>
                <span class="text-xs font-bold text-primary shrink-0">
                  Bs. {{ (handoff.cartPayload.items[0]?.unitPrice ?? 0) | number:'1.2-2' }}
                </span>
              </div>

              @if (!hasOpenCashShift()) {
                <div
                  data-testid="member-closed-shift-warning"
                  class="p-2.5 rounded-lg border border-warning/50 bg-lightwarning text-warning text-xs font-semibold"
                >
                  No hay un turno de caja abierto en esta sucursal. Abre tu caja primero para poder cobrar o enviar al carrito POS.
                </div>
              }

              <div class="flex flex-wrap gap-2">
                <button
                  type="button"
                  data-testid="member-handoff-pay-now-btn"
                  [disabled]="!hasOpenCashShift()"
                  (click)="goToPosNowFromHandoff()"
                  class="px-3 py-2 rounded-lg bg-primary text-white text-xs font-bold hover:bg-primaryemphasis disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
                >
                  Ir a pagar ahora en POS
                </button>
                <button
                  type="button"
                  data-testid="member-handoff-park-btn"
                  [disabled]="!hasOpenCashShift()"
                  (click)="parkToCartFromHandoff()"
                  class="px-3 py-2 rounded-lg border border-primary text-primary text-xs font-semibold hover:bg-lightprimary disabled:opacity-50 disabled:cursor-not-allowed cursor-pointer"
                >
                  Guardar en carrito (en espera)
                </button>
                <button
                  type="button"
                  (click)="handoffPendingMember.set(null)"
                  class="px-3 py-2 rounded-lg border border-border text-bodytext text-xs font-semibold hover:bg-surface-muted cursor-pointer"
                >
                  Seguir en Socios sin enviar a POS
                </button>
              </div>
            </div>
          }

          <!-- Foto + QR + Membresías en acordeón limpio cuando el socio ya existe -->
          @if (selectedMember(); as member) {
            <div class="flex items-center gap-3.5 p-3.5 rounded-xl bg-surface-muted/70 border border-border">
              @if (resolvePhoto(member.photoUrl); as photo) {
                <img
                  [src]="photo"
                  [alt]="member.fullName"
                  class="w-14 h-14 rounded-full object-cover border-2 border-primary/30 shrink-0"
                />
              } @else {
                <div class="w-14 h-14 rounded-full bg-lightprimary text-primary font-bold text-base flex items-center justify-center shrink-0">
                  {{ initials(member.fullName) }}
                </div>
              }
              <div class="min-w-0 flex-1 space-y-1">
                <div class="flex items-center gap-2">
                  <p class="text-sm font-bold text-link truncate">{{ member.fullName }}</p>
                  <app-badge [color]="member.status === 'ACTIVE' ? 'success' : 'neutral'" [dot]="true">
                    {{ member.status }}
                  </app-badge>
                </div>
                <div class="flex flex-wrap items-center gap-2">
                  <label class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded border border-border bg-surface text-[11px] font-semibold text-link hover:border-primary cursor-pointer">
                    <app-icon name="upload" size="xs"></app-icon>
                    <span>{{ isUploadingPhoto() ? 'Subiendo...' : 'Subir archivo' }}</span>
                    <input
                      type="file"
                      accept="image/png,image/jpeg,image/webp"
                      class="hidden"
                      data-testid="member-photo-input"
                      (change)="onPhotoSelected($event)"
                    />
                  </label>
                  <button
                    type="button"
                    data-testid="member-camera-btn"
                    [disabled]="isUploadingPhoto()"
                    (click)="openCameraModal()"
                    class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded border border-primary/40 bg-lightprimary/40 text-[11px] font-semibold text-primary hover:bg-primary hover:text-white transition-colors cursor-pointer disabled:opacity-50"
                  >
                    <app-icon name="camera" size="xs"></app-icon>
                    <span>Tomar foto</span>
                  </button>
                </div>
              </div>
            </div>

            @if (hasSubscriptionsModule()) {
              <app-step-section
                testId="member-edit-step-overview"
                [stepNumber]="1"
                title="Membresías y Carnet QR"
                [summary]="memberOverviewSummary()"
                [expanded]="activeEditSection() === 'overview'"
                [completed]="memberSubscriptions().length > 0 || !!activeQrCredential()"
                (headerClick)="activeEditSection.set('overview')"
              >
                <div class="space-y-3.5">
                  <div class="flex items-center justify-between gap-3 p-3 rounded-lg bg-surface-muted/50 border border-border">
                    <div class="min-w-0 space-y-1">
                      <p class="text-xs font-bold text-link">Pase Digital QR</p>
                      <p class="text-[11px] font-mono text-bodytext truncate" data-testid="member-qr-value">
                        {{ activeQrCredential()?.credentialValue || 'Generando QR...' }}
                      </p>
                      <div class="flex items-center gap-1.5 pt-1">
                        <button
                          type="button"
                          data-testid="member-qr-download-btn"
                          [disabled]="!qrDataUrl()"
                          (click)="downloadQrPng()"
                          class="px-2 py-1 rounded bg-primary text-white text-[11px] font-semibold hover:bg-primaryemphasis disabled:opacity-50 cursor-pointer inline-flex items-center gap-1"
                        >
                          <app-icon name="download" size="xs"></app-icon>
                          PNG
                        </button>
                        <button
                          type="button"
                          data-testid="member-qr-regenerate-btn"
                          (click)="regenerateQr()"
                          class="px-2 py-1 rounded border border-border bg-surface text-[11px] font-semibold text-link hover:border-primary cursor-pointer"
                        >
                          Rotar QR
                        </button>
                      </div>
                    </div>
                    @if (qrDataUrl(); as qrImg) {
                      <img
                        [src]="qrImg"
                        alt="Código QR del socio"
                        data-testid="member-qr-image"
                        class="w-20 h-20 rounded border border-border bg-white p-1 shrink-0"
                      />
                    }
                  </div>

                  <div class="space-y-2">
                    <h3 class="text-xs font-bold uppercase tracking-wider text-bodytext">
                      Membresías y Vigencia ({{ memberSubscriptions().length }})
                    </h3>
                    @if (memberSubscriptions().length === 0) {
                      <p class="text-xs text-bodytext italic p-3 rounded border border-dashed border-border">
                        Sin membresías registradas aún. Vende un plan en POS o asígnalo en Recepción.
                      </p>
                    } @else {
                      <div class="space-y-1.5">
                        @for (sub of memberSubscriptions(); track sub.id) {
                          <div class="p-2.5 rounded border border-border bg-surface flex items-center justify-between gap-2 text-xs">
                            <div class="min-w-0">
                              <p class="font-semibold text-link truncate">{{ sub.planName || 'Plan' }}</p>
                              <p class="text-[11px] text-bodytext">
                                {{ sub.startDate }} → {{ sub.endDate }}
                                @if (sub.planMode === 'SESSION_PACK' && sub.remainingSessions !== null && sub.remainingSessions !== undefined) {
                                  · {{ sub.remainingSessions }}/{{ sub.initialSessions }} sesiones
                                }
                              </p>
                            </div>
                            <app-badge [color]="sub.status === 'ACTIVE' ? 'success' : sub.status === 'FROZEN' ? 'warning' : 'neutral'">
                              {{ sub.status }}
                            </app-badge>
                          </div>
                        }
                      </div>
                    }
                  </div>
                </div>
              </app-step-section>
            }

            <app-step-section
              testId="member-edit-step-details"
              [stepNumber]="hasSubscriptionsModule() ? 2 : 1"
              title="Datos Personales y Contacto"
              [summary]="memberStep1Summary()"
              [expanded]="activeEditSection() === 'details'"
              [completed]="!!fullName().trim()"
              (headerClick)="activeEditSection.set('details')"
            >
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div class="sm:col-span-2">
                  <label for="member-full-name" class="text-xs font-semibold text-link block mb-1">
                    Nombre Completo <span class="text-error">*</span>
                  </label>
                  <input
                    id="member-full-name"
                    type="text"
                    data-testid="member-fullname-input"
                    [ngModel]="fullName()"
                    (ngModelChange)="fullName.set($event); markDirty()"
                    name="fullName"
                    required
                    placeholder="Ej: Mateo Morales"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>

                <div>
                  <label for="member-doc-type" class="text-xs font-semibold text-link block mb-1">Tipo Documento</label>
                  <select
                    id="member-doc-type"
                    [ngModel]="documentType()"
                    (ngModelChange)="documentType.set($event); markDirty()"
                    name="documentType"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  >
                    <option value="CI">CI</option>
                    <option value="NIT">NIT</option>
                    <option value="PASSPORT">Pasaporte</option>
                    <option value="OTHER">Otro</option>
                  </select>
                </div>

                <div>
                  <label for="member-doc-number" class="text-xs font-semibold text-link block mb-1">
                    Número CI / NIT (Check-in rápido)
                  </label>
                  <input
                    id="member-doc-number"
                    type="text"
                    data-testid="member-document-input"
                    [ngModel]="documentNumber()"
                    (ngModelChange)="documentNumber.set($event); markDirty()"
                    name="documentNumber"
                    placeholder="Ej: 8392012"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>

                <div>
                  <label for="member-phone" class="text-xs font-semibold text-link block mb-1">Teléfono / WhatsApp</label>
                  <input
                    id="member-phone"
                    type="tel"
                    [ngModel]="phone()"
                    (ngModelChange)="phone.set($event); markDirty()"
                    name="phone"
                    placeholder="+591 70000000"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>

                <div>
                  <label for="member-email" class="text-xs font-semibold text-link block mb-1">Correo Electrónico</label>
                  <input
                    id="member-email"
                    type="email"
                    [ngModel]="email()"
                    (ngModelChange)="email.set($event); markDirty()"
                    name="email"
                    placeholder="socio@ejemplo.com"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>

                <div class="sm:col-span-2">
                  <label for="member-address" class="text-xs font-semibold text-link block mb-1">Dirección (Opcional)</label>
                  <input
                    id="member-address"
                    type="text"
                    data-testid="member-address-input"
                    maxlength="255"
                    [ngModel]="address()"
                    (ngModelChange)="address.set($event); markDirty()"
                    name="address"
                    placeholder="Ej: Av. Banzer 4to Anillo #120"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>

                <div>
                  <label for="member-birth-date" class="text-xs font-semibold text-link block mb-1">Fecha Nacimiento</label>
                  <input
                    id="member-birth-date"
                    type="date"
                    [ngModel]="birthDate()"
                    (ngModelChange)="birthDate.set($event); markDirty()"
                    name="birthDate"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>

                <div>
                  <label for="member-medical-clearance" class="text-xs font-semibold text-link block mb-1">
                    Certificado Médico Vigente Hasta
                  </label>
                  <input
                    id="member-medical-clearance"
                    type="date"
                    [ngModel]="medicalClearanceUntil()"
                    (ngModelChange)="medicalClearanceUntil.set($event); markDirty()"
                    name="medicalClearanceUntil"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>
              </div>
            </app-step-section>

            @if (hasSubscriptionsModule()) {
              <app-step-section
                testId="member-edit-step-fitness"
                [stepNumber]="3"
                title="Perfil Fitness y Emergencia"
                [summary]="memberStep2Summary()"
                [expanded]="activeEditSection() === 'fitness'"
                [completed]="!!emergencyContactName().trim()"
                (headerClick)="activeEditSection.set('fitness')"
              >
                <div class="space-y-3">
                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label for="member-emergency-name" class="text-xs font-semibold text-link block mb-1">
                        Contacto de Emergencia
                      </label>
                      <input
                        id="member-emergency-name"
                        type="text"
                        [ngModel]="emergencyContactName()"
                        (ngModelChange)="emergencyContactName.set($event); markDirty()"
                        name="emergencyContactName"
                        placeholder="Nombre de familiar / contacto"
                        class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                      />
                    </div>
                    <div>
                      <label for="member-emergency-phone" class="text-xs font-semibold text-link block mb-1">
                        Teléfono de Emergencia
                      </label>
                      <input
                        id="member-emergency-phone"
                        type="tel"
                        [ngModel]="emergencyContactPhone()"
                        (ngModelChange)="emergencyContactPhone.set($event); markDirty()"
                        name="emergencyContactPhone"
                        placeholder="+591 71111111"
                        class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                      />
                    </div>
                  </div>
                  <div>
                    <label for="member-medical-notes" class="text-xs font-semibold text-link block mb-1">
                      Observaciones Médicas / Lesiones
                    </label>
                    <textarea
                      id="member-medical-notes"
                      rows="2"
                      [ngModel]="medicalNotes()"
                      (ngModelChange)="medicalNotes.set($event); markDirty()"
                      name="medicalNotes"
                      placeholder="Alergias, restricciones cardiovasculares o lesiones relevantes..."
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    ></textarea>
                  </div>

                  <div
                    data-testid="member-biometrics-coming-soon"
                    aria-disabled="true"
                    class="p-3.5 rounded-lg border border-dashed border-border bg-surface-muted/70 opacity-65 select-none pointer-events-none"
                  >
                    <div class="flex items-center justify-between gap-2 mb-2">
                      <span class="text-xs font-bold text-bodytext uppercase tracking-wider">
                        Medidas Corporales y Objetivos (Antropometría)
                      </span>
                      <span class="px-2 py-0.5 rounded-full bg-surface border border-border text-[10px] font-bold text-bodytext">
                        Próximamente · PB-097
                      </span>
                    </div>
                    <div class="grid grid-cols-3 gap-2 text-xs text-bodytext">
                      <div class="p-2 rounded bg-surface border border-border">Peso (kg): —</div>
                      <div class="p-2 rounded bg-surface border border-border">Altura (cm): —</div>
                      <div class="p-2 rounded bg-surface border border-border">Objetivo: —</div>
                    </div>
                  </div>
                </div>
              </app-step-section>
            }
          } @else {
            <!-- MODO CREACIÓN: Foto opcional (WebP) + Steppers Colapsables -->
            <div class="space-y-3">
              <div class="flex items-center gap-3.5 p-3.5 rounded-xl bg-surface-muted/70 border border-border">
                @if (pendingMemberPhotoPreviewUrl(); as preview) {
                  <img
                    [src]="preview"
                    alt="Vista previa de foto del socio"
                    class="w-14 h-14 rounded-full object-cover border-2 border-primary/40 shrink-0"
                    data-testid="member-photo-preview"
                  />
                } @else {
                  <div class="w-14 h-14 rounded-full bg-lightprimary text-primary font-bold text-base flex items-center justify-center shrink-0">
                    {{ initials(fullName() || 'NS') }}
                  </div>
                }
                <div class="min-w-0 flex-1 space-y-1">
                  <p class="text-xs font-bold text-link">Fotografía del perfil (opcional)</p>
                  <p class="text-[11px] text-bodytext">Se optimiza automáticamente a WebP 400&times;400.</p>
                  <div class="flex flex-wrap items-center gap-2 pt-0.5">
                    <label class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded border border-border bg-surface text-[11px] font-semibold text-link hover:border-primary cursor-pointer">
                      <app-icon name="upload" size="xs"></app-icon>
                      <span>Subir archivo</span>
                      <input
                        type="file"
                        accept="image/png,image/jpeg,image/webp"
                        class="hidden"
                        data-testid="member-photo-input"
                        (change)="onPhotoSelected($event)"
                      />
                    </label>
                    <button
                      type="button"
                      data-testid="member-camera-btn"
                      (click)="openCameraModal()"
                      class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded border border-primary/40 bg-lightprimary/40 text-[11px] font-semibold text-primary hover:bg-primary hover:text-white transition-colors cursor-pointer"
                    >
                      <app-icon name="camera" size="xs"></app-icon>
                      <span>Tomar foto</span>
                    </button>
                    @if (pendingMemberPhotoBlob()) {
                      <button
                        type="button"
                        (click)="clearPendingPhoto()"
                        class="px-2 py-1 rounded text-[11px] font-semibold text-error hover:bg-lighterror cursor-pointer"
                      >
                        Quitar
                      </button>
                    }
                  </div>
                </div>
              </div>
              <app-step-section
                testId="member-step-1"
                [stepNumber]="1"
                title="Datos Personales y Contacto"
                subtitle="Identificación rápida por CI y canales de contacto."
                [summary]="memberStep1Summary()"
                [expanded]="activeCreateStep() === 1"
                [completed]="!!fullName().trim()"
                (headerClick)="activeCreateStep.set(1)"
              >
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div class="sm:col-span-2">
                    <label for="member-full-name" class="text-xs font-semibold text-link block mb-1">
                      Nombre Completo <span class="text-error">*</span>
                    </label>
                    <input
                      id="member-full-name"
                      type="text"
                      data-testid="member-fullname-input"
                      [ngModel]="fullName()"
                      (ngModelChange)="fullName.set($event); markDirty()"
                      name="fullName"
                      required
                      placeholder="Ej: Mateo Morales"
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>

                  <div>
                    <label for="member-doc-type" class="text-xs font-semibold text-link block mb-1">Tipo Documento</label>
                    <select
                      id="member-doc-type"
                      [ngModel]="documentType()"
                      (ngModelChange)="documentType.set($event); markDirty()"
                      name="documentType"
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    >
                      <option value="CI">CI</option>
                      <option value="NIT">NIT</option>
                      <option value="PASSPORT">Pasaporte</option>
                      <option value="OTHER">Otro</option>
                    </select>
                  </div>

                  <div>
                    <label for="member-doc-number" class="text-xs font-semibold text-link block mb-1">
                      Número CI / NIT (Check-in rápido)
                    </label>
                    <input
                      id="member-doc-number"
                      type="text"
                      data-testid="member-document-input"
                      [ngModel]="documentNumber()"
                      (ngModelChange)="documentNumber.set($event); markDirty()"
                      name="documentNumber"
                      placeholder="Ej: 8392012"
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>

                  <div>
                    <label for="member-phone" class="text-xs font-semibold text-link block mb-1">Teléfono / WhatsApp</label>
                    <input
                      id="member-phone"
                      type="tel"
                      [ngModel]="phone()"
                      (ngModelChange)="phone.set($event); markDirty()"
                      name="phone"
                      placeholder="+591 70000000"
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>

                  <div>
                    <label for="member-email" class="text-xs font-semibold text-link block mb-1">Correo Electrónico</label>
                    <input
                      id="member-email"
                      type="email"
                      [ngModel]="email()"
                      (ngModelChange)="email.set($event); markDirty()"
                      name="email"
                      placeholder="socio@ejemplo.com"
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>

                  <div class="sm:col-span-2">
                    <label for="member-address" class="text-xs font-semibold text-link block mb-1">Dirección (Opcional)</label>
                    <input
                      id="member-address"
                      type="text"
                      data-testid="member-address-input"
                      maxlength="255"
                      [ngModel]="address()"
                      (ngModelChange)="address.set($event); markDirty()"
                      name="address"
                      placeholder="Ej: Av. Banzer 4to Anillo #120"
                      class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>
                </div>

                <div class="flex justify-end pt-3">
                  <button
                    type="button"
                    (click)="activeCreateStep.set(2)"
                    class="px-3 py-1.5 rounded-lg bg-lightprimary text-primary text-xs font-bold hover:bg-primary hover:text-white transition-colors cursor-pointer"
                  >
                    Siguiente: Ficha Médica / Fechas →
                  </button>
                </div>
              </app-step-section>

              <app-step-section
                testId="member-step-2"
                [stepNumber]="2"
                [title]="hasSubscriptionsModule() ? 'Ficha Médica y Emergencia' : 'Fechas Adicionales'"
                subtitle="Nacimiento, vigencia médica y contacto de emergencia (opcional)."
                [summary]="memberStep2Summary()"
                [expanded]="activeCreateStep() === 2"
                [completed]="activeCreateStep() > 2 || !!emergencyContactName().trim() || !!birthDate()"
                (headerClick)="activeCreateStep.set(2)"
              >
                <div class="space-y-3">
                  <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label for="member-birth-date" class="text-xs font-semibold text-link block mb-1">Fecha Nacimiento</label>
                      <input
                        id="member-birth-date"
                        type="date"
                        [ngModel]="birthDate()"
                        (ngModelChange)="birthDate.set($event); markDirty()"
                        name="birthDate"
                        class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                      />
                    </div>
                    <div>
                      <label for="member-medical-clearance" class="text-xs font-semibold text-link block mb-1">
                        Certificado Médico Vigente Hasta
                      </label>
                      <input
                        id="member-medical-clearance"
                        type="date"
                        [ngModel]="medicalClearanceUntil()"
                        (ngModelChange)="medicalClearanceUntil.set($event); markDirty()"
                        name="medicalClearanceUntil"
                        class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                      />
                    </div>
                  </div>

                  @if (hasSubscriptionsModule()) {
                    <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                      <div>
                        <label for="member-emergency-name" class="text-xs font-semibold text-link block mb-1">
                          Contacto de Emergencia
                        </label>
                        <input
                          id="member-emergency-name"
                          type="text"
                          [ngModel]="emergencyContactName()"
                          (ngModelChange)="emergencyContactName.set($event); markDirty()"
                          name="emergencyContactName"
                          placeholder="Nombre de familiar / contacto"
                          class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                        />
                      </div>
                      <div>
                        <label for="member-emergency-phone" class="text-xs font-semibold text-link block mb-1">
                          Teléfono de Emergencia
                        </label>
                        <input
                          id="member-emergency-phone"
                          type="tel"
                          [ngModel]="emergencyContactPhone()"
                          (ngModelChange)="emergencyContactPhone.set($event); markDirty()"
                          name="emergencyContactPhone"
                          placeholder="+591 71111111"
                          class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                        />
                      </div>
                    </div>
                    <div>
                      <label for="member-medical-notes" class="text-xs font-semibold text-link block mb-1">
                        Observaciones Médicas / Lesiones
                      </label>
                      <textarea
                        id="member-medical-notes"
                        rows="2"
                        [ngModel]="medicalNotes()"
                        (ngModelChange)="medicalNotes.set($event); markDirty()"
                        name="medicalNotes"
                        placeholder="Alergias, restricciones cardiovasculares o lesiones relevantes..."
                        class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                      ></textarea>
                    </div>
                  }
                </div>

                @if (hasSubscriptionsModule()) {
                  <div class="flex justify-between items-center pt-3">
                    <button
                      type="button"
                      (click)="activeCreateStep.set(1)"
                      class="text-xs font-semibold text-bodytext hover:text-link cursor-pointer"
                    >
                      ← Paso 1
                    </button>
                    <button
                      type="button"
                      (click)="activeCreateStep.set(3)"
                      class="px-3 py-1.5 rounded-lg bg-lightprimary text-primary text-xs font-bold hover:bg-primary hover:text-white transition-colors cursor-pointer"
                    >
                      Siguiente: Plan Inicial POS →
                    </button>
                  </div>
                }
              </app-step-section>

              @if (hasSubscriptionsModule()) {
                <app-step-section
                  testId="member-step-3"
                  [stepNumber]="3"
                  title="Plan Inicial al Registrar"
                  subtitle="Opcional: selecciona un plan para cobrarlo enseguida en POS."
                  [summary]="memberStep3Summary()"
                  [expanded]="activeCreateStep() === 3"
                  [completed]="!!selectedInitialPlanId()"
                  (headerClick)="activeCreateStep.set(3)"
                >
                  <div class="p-3.5 rounded-lg border border-primary/30 bg-lightprimary/20 space-y-3" data-testid="member-onboarding-plan-box">
                    @if (freeOnboardingPlans().length > 0) {
                      <span
                        data-testid="member-onboarding-free-badge"
                        class="inline-flex px-2.5 py-1 rounded-full bg-lightsuccess text-success text-[11px] font-semibold"
                      >
                        Incluye prueba automática: {{ freeOnboardingPlanNames() }}
                      </span>
                    }

                    @if (paidPosPlanOptions().length > 0) {
                      <div>
                        <span class="text-xs font-semibold text-link block mb-1">
                          ¿Deseas contratar un plan adicional en POS? (Opcional)
                        </span>
                        <app-searchable-select
                          [options]="paidPosPlanOptions()"
                          [value]="selectedInitialPlanId()"
                          (valueChange)="selectedInitialPlanId.set($event)"
                          ariaLabel="Plan inicial opcional para cobrar en POS"
                          testId="member-initial-plan-select"
                          placeholder="Opcional: seleccionar plan para cobrar en POS..."
                          [compact]="true"
                        ></app-searchable-select>
                        <p class="text-[11px] text-bodytext mt-1">
                          La membresía se activará automáticamente solo después de confirmar su cobro en Punto de Venta.
                        </p>
                        @if (!hasOpenCashShift()) {
                          <p class="text-[11px] text-warning font-semibold mt-1">
                            Nota: Actualmente no hay turno de caja abierto; deberás abrir caja antes de cobrar en POS.
                          </p>
                        }
                      </div>
                    } @else {
                      <p class="text-xs text-bodytext italic">No hay planes con venta directa en POS configurados aún.</p>
                    }
                  </div>
                </app-step-section>
              }
            </div>
          }
        </form>

        <div drawerFooter class="flex items-center justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="drawerOpen.set(false)">
            Cerrar
          </app-button>
          <app-button
            variant="primary"
            size="sm"
            data-testid="save-member-btn"
            [disabled]="isSaving() || !fullName().trim()"
            (btnClick)="saveMember()"
          >
            {{ isSaving() ? 'Guardando...' : selectedMember() ? 'Actualizar Socio' : 'Crear Socio' }}
          </app-button>
        </div>
      </app-drawer>

      <app-lifecycle-impact-modal
        [isOpen]="lifecycleModalOpen()"
        [impact]="lifecycleImpact()"
        [isLoadingImpact]="isLoadingLifecycleImpact()"
        [isSubmitting]="isSubmittingLifecycle()"
        (confirmExecution)="confirmMemberLifecycle($event)"
        (cancelModal)="closeMemberLifecycle()"
      ></app-lifecycle-impact-modal>

      @if (isCameraModalOpen()) {
        <app-camera-capture-modal
          modalTitle="Tomar Foto del Socio"
          (captured)="onCameraPhotoCaptured($event)"
          (cancelled)="isCameraModalOpen.set(false)"
        ></app-camera-capture-modal>
      }

      @if (cropperSourceFile(); as file) {
        <app-image-cropper-modal
          [imageFile]="file"
          [aspectRatio]="1"
          [outputWidth]="400"
          [outputHeight]="400"
          modalTitle="Encuadre y Foto del Socio"
          ariaLabel="Ajustar y Encuadrar Foto del Socio"
          (cropped)="onMemberPhotoCropped($event)"
          (cancelled)="onMemberCropperCancelled()"
        ></app-image-cropper-modal>
      }
    </app-page-wrapper>
  `,
})
export class MembersComponent implements OnInit, OnDestroy {
  private readonly customerService = inject(CustomerService);
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly accessService = inject(AccessControlService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly notificationService = inject(NotificationService, { optional: true });
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  private readonly catalogService = inject(CatalogService, { optional: true });
  private readonly financeService = inject(FinanceService, { optional: true });
  private readonly posHeldCartsService = inject(PosHeldCartsService);
  private readonly router = inject(Router, { optional: true });
  private readonly authService = inject(AuthService, { optional: true });

  readonly canDeleteCustomers = computed<boolean>(() => {
    const user = this.authService?.currentUser?.();
    if (!user) return true;
    return typeof this.authService?.hasPermission === 'function'
      ? this.authService.hasPermission('customers:delete')
      : true;
  });

  readonly lifecycleModalOpen = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly isSubmittingLifecycle = signal<boolean>(false);
  readonly pendingLifecycleMember = signal<CustomerDto | null>(null);

  readonly hasOpenCashShift = computed<boolean>(() =>
    typeof this.financeService?.hasOpenShift === 'function' ? this.financeService.hasOpenShift() : true
  );

  readonly plans = signal<SubscriptionPlanDto[]>([]);
  readonly dishes = signal<DishPriceDto[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly selectedInitialPlanId = signal<string>('');
  readonly handoffPendingMember = signal<{
    customer: CustomerDto;
    plan: SubscriptionPlanDto;
    cartPayload: HeldCartPayload;
  } | null>(null);

  readonly freeOnboardingPlans = computed(() =>
    this.plans().filter(
      (p) =>
        p.isActive &&
        (p.triggers ?? []).some((t) => t.isActive && t.triggerSource === 'CUSTOMER_ONBOARDING')
    )
  );

  readonly freeOnboardingPlanNames = computed(() =>
    this.freeOnboardingPlans()
      .map((p) => p.name)
      .join(', ')
  );

  readonly paidPosPlanOptions = computed<SearchableSelectOption[]>(() =>
    this.plans()
      .filter(
        (p) =>
          p.isActive &&
          (p.triggers ?? []).some((t) => t.isActive && t.triggerSource === 'CATALOG_ITEM' && !!t.catalogItemId)
      )
      .map((p) => {
        const resolved = this.resolveCatalogTriggerItem(p);
        return {
          value: p.id,
          label: p.name,
          code: resolved?.code,
          sublabel: resolved
            ? `${resolved.name} · Bs. ${resolved.unitPrice.toFixed(2)}`
            : p.planMode === 'DURATION'
              ? `${p.durationDays} días`
              : `${p.totalSessions} sesiones`,
        };
      })
  );

  readonly hasSubscriptionsModule = computed<boolean>(() => {
    const svc = this.verticalProfileService;
    if (svc && typeof svc.hasProgram === 'function') {
      return svc.hasProgram('SUBSCRIPTIONS_PLANS') || svc.hasProgram('ACCESS_RECEPTION');
    }
    return true;
  });

  readonly pageTitle = computed<string>(() =>
    this.hasSubscriptionsModule() ? 'Socios y Clientes' : 'Clientes'
  );
  readonly pageSubtitle = computed<string>(() =>
    this.hasSubscriptionsModule()
      ? 'Directorio unificado, credencial QR de acceso, ficha de emergencia y vigencia de membresías.'
      : 'Directorio unificado de clientes para ventas en POS, facturación y seguimiento CRM.'
  );

  readonly customers = signal<CustomerDto[]>([]);
  readonly totalElements = signal<number>(0);
  readonly page = signal<number>(0);
  readonly pageSize = signal<number>(10);
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly isUploadingPhoto = signal<boolean>(false);
  readonly isCameraModalOpen = signal<boolean>(false);
  readonly cropperSourceFile = signal<File | null>(null);
  readonly pendingMemberPhotoBlob = signal<Blob | null>(null);
  readonly pendingMemberPhotoPreviewUrl = signal<string | null>(null);
  private pendingPhotoObjectUrl: string | null = null;
  readonly searchQuery = signal<string>('');
  readonly statusFilter = signal<CustomerStatus | ''>('');

  readonly drawerOpen = signal<boolean>(false);
  readonly isDirty = signal<boolean>(false);
  readonly selectedMember = signal<CustomerDto | null>(null);
  readonly activeCreateStep = signal<1 | 2 | 3>(1);
  readonly activeEditSection = signal<'overview' | 'details' | 'fitness'>('overview');
  readonly memberSubscriptions = signal<CustomerSubscriptionDto[]>([]);
  readonly activeQrCredential = signal<AccessCredentialDto | null>(null);
  readonly qrDataUrl = signal<string | null>(null);

  readonly memberStep1Summary = computed<string>(() => {
    const n = this.fullName().trim() || 'Sin nombre';
    const doc = this.documentNumber().trim();
    return doc ? `${n} · ${this.documentType()} ${doc}` : n;
  });

  readonly memberStep2Summary = computed<string>(() => {
    const emerg = this.emergencyContactName().trim();
    return emerg ? `Emergencia: ${emerg}` : 'Sin restricciones / opcional';
  });

  readonly memberStep3Summary = computed<string>(() => {
    const planId = this.selectedInitialPlanId();
    if (!planId) return 'Sin plan adicional en POS';
    return this.plans().find((p) => p.id === planId)?.name || 'Plan seleccionado';
  });

  readonly memberOverviewSummary = computed<string>(() => {
    const activeCount = this.memberSubscriptions().filter((s) => s.status === 'ACTIVE').length;
    const qr = this.activeQrCredential()?.credentialValue ? 'QR activo' : 'Sin QR';
    return `${activeCount} activa(s) · ${qr}`;
  });

  // Campos del formulario
  readonly fullName = signal<string>('');
  readonly documentType = signal<CustomerDocumentType>('CI');
  readonly documentNumber = signal<string>('');
  readonly phone = signal<string>('');
  readonly email = signal<string>('');
  readonly address = signal<string>('');
  readonly birthDate = signal<string>('');
  readonly emergencyContactName = signal<string>('');
  readonly emergencyContactPhone = signal<string>('');
  readonly medicalNotes = signal<string>('');
  readonly medicalClearanceUntil = signal<string>('');

  readonly drawerTitle = computed<string>(() =>
    this.selectedMember() ? this.selectedMember()!.fullName : 'Registrar Nuevo Socio'
  );
  readonly drawerSubtitle = computed<string>(() =>
    this.selectedMember()
      ? 'Edición de perfil, fotografía, pase QR y membresías activas.'
      : 'Al guardar se emite automáticamente su QR digital y planes de bienvenida.'
  );

  ngOnInit(): void {
    this.loadCustomers();
    if (this.hasSubscriptionsModule()) {
      const branchId = this.branchContextService.activeBranchId() || undefined;
      if (typeof this.financeService?.loadCurrentShift === 'function') {
        this.financeService.loadCurrentShift(branchId).subscribe({ error: () => undefined });
      }
      if (typeof this.subscriptionService.listPlans === 'function') {
        this.subscriptionService.listPlans(true).subscribe({
          next: (list) => this.plans.set(list ?? []),
        });
      }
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
  }

  loadCustomers(): void {
    this.isLoading.set(true);
    this.customerService
      .listCustomers({
        q: this.searchQuery(),
        status: this.statusFilter(),
        page: this.page(),
        size: this.pageSize(),
      })
      .subscribe({
        next: (res) => {
          const content = res?.content ?? [];
          this.customers.set(content);
          this.totalElements.set(res?.totalElements ?? content.length);
          this.isLoading.set(false);
        },
        error: () => {
          this.isLoading.set(false);
        },
      });
  }

  onSearchChange(q: string): void {
    this.searchQuery.set(q);
    this.page.set(0);
    this.loadCustomers();
  }

  onStatusFilterChange(status: CustomerStatus | ''): void {
    this.statusFilter.set(status);
    this.page.set(0);
    this.loadCustomers();
  }

  onPageChange(nextPage: number): void {
    this.page.set(nextPage);
    this.loadCustomers();
  }

  onPageSizeChange(nextSize: number): void {
    this.pageSize.set(nextSize);
    this.page.set(0);
    this.loadCustomers();
  }

  openCreateDrawer(): void {
    this.selectedMember.set(null);
    this.activeCreateStep.set(1);
    this.handoffPendingMember.set(null);
    this.memberSubscriptions.set([]);
    this.activeQrCredential.set(null);
    this.qrDataUrl.set(null);
    this.selectedInitialPlanId.set('');
    this.clearPendingPhoto();
    this.resetForm();
    this.isDirty.set(false);
    this.drawerOpen.set(true);
  }

  openInspectOrEdit(member: CustomerDto): void {
    if (this.drawerOpen() && this.isDirty()) {
      return;
    }
    this.openEditDrawer(member);
  }

  openEditDrawer(member: CustomerDto): void {
    this.selectedMember.set(member);
    this.activeEditSection.set(this.hasSubscriptionsModule() ? 'overview' : 'details');
    this.handoffPendingMember.set(null);
    this.clearPendingPhoto();
    this.populateForm(member);
    this.isDirty.set(false);
    this.drawerOpen.set(true);
    this.loadMemberDetails(member.id);
  }

  handleDrawerClosed(): void {
    this.drawerOpen.set(false);
    this.isDirty.set(false);
    this.clearPendingPhoto();
  }

  ngOnDestroy(): void {
    this.revokePendingPhotoPreview();
  }

  markDirty(): void {
    this.isDirty.set(true);
  }

  saveMember(): void {
    const trimmedName = this.fullName().trim();
    if (!trimmedName || this.isSaving()) {
      return;
    }
    this.isSaving.set(true);
    const branchId = this.branchContextService.activeBranchId() || null;

    const payload: CreateCustomerRequest = {
      homeBranchId: this.selectedMember()?.homeBranchId ?? branchId,
      documentType: this.documentType(),
      documentNumber: this.documentNumber().trim() || null,
      fullName: trimmedName,
      phone: this.phone().trim() || null,
      email: this.email().trim() || null,
      address: this.address().trim() || null,
      birthDate: this.birthDate() || null,
      fitnessProfile: {
        emergencyContactName: this.emergencyContactName().trim() || null,
        emergencyContactPhone: this.emergencyContactPhone().trim() || null,
        medicalNotes: this.medicalNotes().trim() || null,
        medicalClearanceUntil: this.medicalClearanceUntil() || null,
      },
    };

    const current = this.selectedMember();
    const pendingPhoto = !current ? this.pendingMemberPhotoBlob() : null;
    const chosenPlan =
      !current && this.selectedInitialPlanId()
        ? (this.plans().find((p) => p.id === this.selectedInitialPlanId()) ?? null)
        : null;
    const request$ = current
      ? this.customerService.updateCustomer(current.id, payload)
      : this.customerService.createCustomer(payload);

    request$.subscribe({
      next: (saved) => {
        this.isSaving.set(false);
        this.isDirty.set(false);
        this.selectedMember.set(saved);
        this.populateForm(saved);
        this.loadMemberDetails(saved.id);
        this.loadCustomers();
        this.notify('success', current ? 'Socio actualizado correctamente.' : 'Socio creado y pase QR emitido.');

        if (pendingPhoto) {
          this.clearPendingPhoto();
          this.uploadCroppedMemberPhoto(saved.id, pendingPhoto, false);
        }

        if (!current && chosenPlan) {
          const cartPayload = this.buildPosPayloadForCustomerPlan(saved, chosenPlan);
          this.selectedInitialPlanId.set('');
          if (cartPayload) {
            this.handoffPendingMember.set({
              customer: saved,
              plan: chosenPlan,
              cartPayload,
            });
          }
        }
      },
      error: () => {
        this.isSaving.set(false);
      },
    });
  }

  goToPosNowFromHandoff(): void {
    const handoff = this.handoffPendingMember();
    if (!handoff) return;
    this.posHeldCartsService.stageImmediateCheckout(handoff.cartPayload);
    this.handoffPendingMember.set(null);
    this.drawerOpen.set(false);
    void this.router?.navigate(['/pos']);
  }

  parkToCartFromHandoff(): void {
    const handoff = this.handoffPendingMember();
    if (!handoff) return;
    this.posHeldCartsService.parkCart(handoff.cartPayload);
    this.handoffPendingMember.set(null);
    this.notify('success', `Plan "${handoff.plan.name}" enviado a carritos en espera del POS.`);
  }

  private resolveCatalogTriggerItem(plan: SubscriptionPlanDto): {
    dishId: string;
    code?: string;
    name: string;
    unitPrice: number;
    quantity: number;
    isCombo?: boolean;
    comboId?: string | null;
  } | null {
    const tr = (plan.triggers ?? []).find(
      (t) => t.isActive && t.triggerSource === 'CATALOG_ITEM' && !!t.catalogItemId
    );
    if (!tr || !tr.catalogItemId) {
      return null;
    }
    if (tr.catalogItemKind === 'COMBO') {
      const combo = this.combos().find((c) => c.id === tr.catalogItemId);
      return {
        dishId: tr.catalogItemId,
        code: combo?.code,
        name: combo?.name || plan.name,
        unitPrice: combo?.basePrice ?? 0,
        quantity: tr.quantityMultiplier || 1,
        isCombo: true,
        comboId: combo?.id || tr.catalogItemId,
      };
    }
    const dish = this.dishes().find((d) => d.dishId === tr.catalogItemId);
    return {
      dishId: tr.catalogItemId,
      code: dish?.code,
      name: dish?.name || plan.name,
      unitPrice: dish?.effectivePrice ?? dish?.basePrice ?? 0,
      quantity: tr.quantityMultiplier || 1,
    };
  }

  private buildPosPayloadForCustomerPlan(
    customer: CustomerDto,
    plan: SubscriptionPlanDto
  ): HeldCartPayload | null {
    return this.posHeldCartsService.buildSubscriptionCartPayload({
      source: 'CUSTOMERS',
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

  toggleMemberStatus(member: CustomerDto): void {
    if (member.status === 'ACTIVE') {
      this.openMemberLifecycle(member, 'DISABLE');
      return;
    }
    this.customerService.updateStatus(member.id, 'ACTIVE').subscribe({
      next: (updated) => {
        if (this.selectedMember()?.id === updated.id) {
          this.selectedMember.set(updated);
        }
        this.loadCustomers();
        this.notify('success', 'Socio marcado como Activo.');
      },
    });
  }

  openMemberLifecycle(member: CustomerDto, action: LifecycleAction): void {
    this.pendingLifecycleMember.set(member);
    this.lifecycleImpact.set(null);
    this.lifecycleModalOpen.set(true);
    this.isLoadingLifecycleImpact.set(true);
    this.customerService.getCustomerLifecycleImpact(member.id, action).subscribe({
      next: (impact) => {
        this.lifecycleImpact.set(impact);
        this.isLoadingLifecycleImpact.set(false);
      },
      error: () => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeMemberLifecycle();
        this.notify('error', 'No se pudo evaluar el impacto del socio.');
      },
    });
  }

  confirmMemberLifecycle(execution: LifecycleExecutionRequest): void {
    const member = this.pendingLifecycleMember();
    const impact = this.lifecycleImpact();
    if (!member || !impact) return;
    this.isSubmittingLifecycle.set(true);

    if (impact.action === 'DELETE') {
      this.customerService.deleteCustomer(member.id, execution).subscribe({
        next: () => {
          this.isSubmittingLifecycle.set(false);
          if (this.selectedMember()?.id === member.id) {
            this.drawerOpen.set(false);
            this.selectedMember.set(null);
          }
          this.closeMemberLifecycle();
          this.loadCustomers();
          this.notify('success', `Socio "${member.fullName}" enviado a Papelera.`);
        },
        error: () => {
          this.isSubmittingLifecycle.set(false);
        },
      });
      return;
    }

    this.customerService.updateStatus(member.id, 'INACTIVE').subscribe({
      next: (updated) => {
        this.isSubmittingLifecycle.set(false);
        if (this.selectedMember()?.id === updated.id) {
          this.selectedMember.set(updated);
        }
        this.closeMemberLifecycle();
        this.loadCustomers();
        this.notify('success', 'Socio marcado como Inactivo.');
      },
      error: () => {
        this.isSubmittingLifecycle.set(false);
      },
    });
  }

  closeMemberLifecycle(): void {
    this.lifecycleModalOpen.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleMember.set(null);
    this.isLoadingLifecycleImpact.set(false);
    this.isSubmittingLifecycle.set(false);
  }

  onPhotoSelected(event: Event): void {
    const input = event.target as HTMLInputElement | null;
    const file = input?.files?.[0];
    if (input) {
      input.value = '';
    }
    if (!file) {
      return;
    }
    if (!file.type.startsWith('image/')) {
      this.notify('warning', 'Selecciona un archivo de imagen válido (PNG, JPEG o WebP).');
      return;
    }
    this.cropperSourceFile.set(file);
  }

  openCameraModal(): void {
    this.isCameraModalOpen.set(true);
  }

  onCameraPhotoCaptured(file: File): void {
    this.isCameraModalOpen.set(false);
    this.cropperSourceFile.set(file);
  }

  onMemberCropperCancelled(): void {
    this.cropperSourceFile.set(null);
  }

  onMemberPhotoCropped(blob: Blob): void {
    this.cropperSourceFile.set(null);
    const current = this.selectedMember();
    if (current) {
      this.uploadCroppedMemberPhoto(current.id, blob, true);
      return;
    }
    this.revokePendingPhotoPreview();
    this.pendingMemberPhotoBlob.set(blob);
    if (typeof URL !== 'undefined' && URL.createObjectURL) {
      try {
        const preview = URL.createObjectURL(blob);
        this.pendingPhotoObjectUrl = preview;
        this.pendingMemberPhotoPreviewUrl.set(preview);
      } catch {
        this.pendingMemberPhotoPreviewUrl.set(null);
      }
    }
    this.markDirty();
  }

  clearPendingPhoto(): void {
    this.revokePendingPhotoPreview();
    this.pendingMemberPhotoBlob.set(null);
    this.pendingMemberPhotoPreviewUrl.set(null);
  }

  private revokePendingPhotoPreview(): void {
    if (this.pendingPhotoObjectUrl && typeof URL !== 'undefined' && URL.revokeObjectURL) {
      URL.revokeObjectURL(this.pendingPhotoObjectUrl);
      this.pendingPhotoObjectUrl = null;
    }
  }

  private uploadCroppedMemberPhoto(customerId: string, blob: Blob, showSuccessToast: boolean): void {
    const webpFile = new File([blob], 'member-photo.webp', {
      type: blob.type || 'image/webp',
    });
    this.isUploadingPhoto.set(true);
    this.customerService.uploadPhoto(customerId, webpFile).subscribe({
      next: (updated) => {
        this.isUploadingPhoto.set(false);
        if (this.selectedMember()?.id === updated.id) {
          this.selectedMember.set(updated);
        }
        this.loadCustomers();
        if (showSuccessToast) {
          this.notify('success', 'Fotografía optimizada y actualizada.');
        }
      },
      error: () => {
        this.isUploadingPhoto.set(false);
      },
    });
  }

  regenerateQr(): void {
    const current = this.selectedMember();
    if (!current) {
      return;
    }
    this.accessService.regenerateQr(current.id).subscribe({
      next: (cred) => {
        this.activeQrCredential.set(cred);
        void this.renderQrImage(cred.credentialValue);
        this.notify('success', 'Credencial QR rotada; el código anterior fue revocado.');
      },
    });
  }

  downloadQrPng(): void {
    const url = this.qrDataUrl();
    const member = this.selectedMember();
    if (!url || !member || typeof document === 'undefined') {
      return;
    }
    const anchor = document.createElement('a');
    anchor.href = url;
    const safeSlug = member.fullName.toLowerCase().replace(/[^a-z0-9]+/g, '-');
    anchor.download = `qr-${safeSlug || 'socio'}.png`;
    anchor.click();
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

  private loadMemberDetails(customerId: string): void {
    this.accessService.getCustomerCredentials(customerId).subscribe({
      next: (creds) => {
        const activeQr =
          creds.find((c) => c.credentialType === 'QR_DIGITAL' && c.isActive) ?? creds[0] ?? null;
        this.activeQrCredential.set(activeQr);
        if (activeQr?.credentialValue) {
          void this.renderQrImage(activeQr.credentialValue);
        }
      },
    });

    this.subscriptionService.listSubscriptions({ customerId }).subscribe({
      next: (subs) => this.memberSubscriptions.set(subs ?? []),
    });
  }

  private async renderQrImage(value: string): Promise<void> {
    try {
      const dataUrl = await QRCode.toDataURL(value, { width: 220, margin: 1 });
      this.qrDataUrl.set(dataUrl);
    } catch {
      this.qrDataUrl.set(null);
    }
  }

  private resetForm(): void {
    this.fullName.set('');
    this.documentType.set('CI');
    this.documentNumber.set('');
    this.phone.set('');
    this.email.set('');
    this.address.set('');
    this.birthDate.set('');
    this.emergencyContactName.set('');
    this.emergencyContactPhone.set('');
    this.medicalNotes.set('');
    this.medicalClearanceUntil.set('');
  }

  private populateForm(member: CustomerDto): void {
    this.fullName.set(member.fullName ?? '');
    this.documentType.set(member.documentType ?? 'CI');
    this.documentNumber.set(member.documentNumber ?? '');
    this.phone.set(member.phone ?? '');
    this.email.set(member.email ?? '');
    this.address.set(member.address ?? '');
    this.birthDate.set(member.birthDate ?? '');
    this.emergencyContactName.set(member.fitnessProfile?.emergencyContactName ?? '');
    this.emergencyContactPhone.set(member.fitnessProfile?.emergencyContactPhone ?? '');
    this.medicalNotes.set(member.fitnessProfile?.medicalNotes ?? '');
    this.medicalClearanceUntil.set(member.fitnessProfile?.medicalClearanceUntil ?? '');
  }

  private notify(type: 'success' | 'error' | 'warning' | 'info', message: string): void {
    this.notificationService?.show(type, message);
  }
}

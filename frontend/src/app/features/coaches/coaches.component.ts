import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { CoachesService } from '../../core/services/coaches.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { NotificationService } from '../../core/services/notification.service';
import { AuthService } from '../../core/services/auth.service';
import { LifecycleAction, LifecycleImpactDto } from '../../core/models/lifecycle.models';
import {
  CoachCommissionEntryDto,
  CoachDto,
  CoachScheduleMode,
  CommissionSettlementStatus,
  CommissionSourceType,
  CommissionType,
} from '../../core/models/coaches.models';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  PageWrapperComponent,
  StepSectionComponent,
  TablePaginationComponent,
} from '../../shared/components/ui';

@Component({
  selector: 'app-coaches',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    PageWrapperComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    IconComponent,
    StepSectionComponent,
    TablePaginationComponent,
    LifecycleImpactModalComponent,
  ],
  template: `
    <app-page-wrapper
      title="Coaches y Liquidación de Comisiones"
      subtitle="Directorio de instructores/colaboradores, modalidad de horario y reglas de pago o comisión."
    >
      <div pageActions class="flex items-center gap-2">
        <app-button
          variant="primary"
          size="md"
          data-testid="new-coach-btn"
          (btnClick)="openCreateDrawer()"
        >
          <app-icon name="plus" size="sm" class="mr-1"></app-icon>
          Nuevo Coach
        </app-button>
      </div>

      <!-- KPIs -->
      <section class="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-5" data-testid="coaches-kpis">
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Coaches Activos</span>
          <strong class="text-2xl font-bold text-primary">{{ activeCoachesCount() }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Comisiones Pendientes</span>
          <strong class="text-2xl font-bold text-warning">Bs. {{ pendingTotal() | number:'1.2-2' }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Comisiones Pagadas</span>
          <strong class="text-2xl font-bold text-success">Bs. {{ paidTotal() | number:'1.2-2' }}</strong>
        </div>
        <div class="tecton-card p-3.5">
          <span class="text-[11px] text-bodytext uppercase font-semibold block">Volumen Bruto</span>
          <strong class="text-2xl font-bold text-link dark:text-white">Bs. {{ grossTotal() | number:'1.2-2' }}</strong>
        </div>
      </section>

      <!-- Pestañas -->
      <div class="flex items-center gap-2 mb-4 border-b border-border pb-2">
        <button
          type="button"
          data-testid="coaches-tab-directory"
          (click)="activeTab.set('directory')"
          class="px-4 py-2 rounded-lg text-xs font-bold transition-colors cursor-pointer"
          [class.bg-primary]="activeTab() === 'directory'"
          [class.text-white]="activeTab() === 'directory'"
          [class.bg-surface-muted]="activeTab() !== 'directory'"
          [class.text-bodytext]="activeTab() !== 'directory'"
        >
          Directorio de Coaches ({{ coaches().length }})
        </button>
        <button
          type="button"
          data-testid="coaches-tab-commissions"
          (click)="activeTab.set('commissions')"
          class="px-4 py-2 rounded-lg text-xs font-bold transition-colors cursor-pointer"
          [class.bg-primary]="activeTab() === 'commissions'"
          [class.text-white]="activeTab() === 'commissions'"
          [class.bg-surface-muted]="activeTab() !== 'commissions'"
          [class.text-bodytext]="activeTab() !== 'commissions'"
        >
          Comisiones y Liquidación ({{ commissions().length }})
        </button>
      </div>

      @if (activeTab() === 'directory') {
        <section class="tecton-card overflow-hidden">
          <div class="p-4 border-b border-border bg-surface flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div class="relative flex-1 max-w-md">
              <app-icon
                name="magnifer"
                size="sm"
                class="text-bodytext absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
              ></app-icon>
              <input
                type="search"
                data-testid="coaches-search-input"
                [ngModel]="coachSearch()"
                (ngModelChange)="coachSearch.set($event); coachesPage.set(0)"
                placeholder="Buscar coach por nombre o especialidad..."
                class="w-full pl-9 pr-3 py-2 text-sm rounded-[7px] border border-border bg-surface-muted/50 text-link focus:bg-surface focus:border-primary focus:outline-none"
              />
            </div>

            <app-button variant="neutral" size="sm" (btnClick)="loadCoaches()">
              <app-icon name="refresh" size="sm" class="mr-1"></app-icon>
              Actualizar
            </app-button>
          </div>

          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-xs" data-testid="coaches-table">
              <thead>
                <tr class="border-b border-border bg-surface-muted/60 text-[11px] uppercase tracking-wider text-bodytext">
                  <th class="px-5 py-3.5 font-semibold">Coach / Especialidad</th>
                  <th class="px-5 py-3.5 font-semibold">Modalidad Horario</th>
                  <th class="px-5 py-3.5 font-semibold">Política Comisión</th>
                  <th class="px-5 py-3.5 font-semibold text-right">Salario Base</th>
                  <th class="px-5 py-3.5 font-semibold">Estado</th>
                  <th class="px-5 py-3.5 font-semibold text-right">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-border/80">
                @for (coach of paginatedCoaches(); track coach.id) {
                  <tr
                    (click)="openEditDrawer(coach)"
                    class="hover:bg-surface-muted/60 cursor-pointer transition-colors"
                    [class.bg-lightprimary/40]="editingCoachId() === coach.id && coachDrawerOpen()"
                  >
                    <td class="px-5 py-3.5">
                      <div class="flex items-center gap-3">
                        <div class="w-9 h-9 rounded-full bg-lightprimary text-primary font-bold text-xs flex items-center justify-center shrink-0">
                          {{ coachInitials(coach.fullName) }}
                        </div>
                        <div class="min-w-0">
                          <p class="font-bold text-link dark:text-white truncate">{{ coach.fullName }}</p>
                          <p class="text-[11px] text-bodytext truncate">
                            {{ coach.specialty || 'Entrenador General' }}
                            @if (coach.phone) { · {{ coach.phone }} }
                          </p>
                        </div>
                      </div>
                    </td>
                    <td class="px-5 py-3.5">{{ scheduleLabel(coach.scheduleMode) }}</td>
                    <td class="px-5 py-3.5 font-semibold text-primary">
                      @if (coach.commissionType === 'PERCENTAGE') {
                        {{ coach.commissionValue | number:'1.2-2' }}% sobre venta
                      } @else if (coach.commissionType === 'FIXED_PER_SESSION') {
                        Bs. {{ coach.commissionValue | number:'1.2-2' }} fijo / sesión
                      } @else {
                        Sin comisión variable
                      }
                    </td>
                    <td class="px-5 py-3.5 text-right font-mono font-semibold text-link">
                      Bs. {{ coach.baseSalary | number:'1.2-2' }}
                    </td>
                    <td class="px-5 py-3.5">
                      <app-badge [color]="coach.status === 'ACTIVE' ? 'success' : 'neutral'" [dot]="true">
                        {{ coach.status === 'ACTIVE' ? 'Activo' : 'Inactivo' }}
                      </app-badge>
                    </td>
                    <td class="px-5 py-3.5 text-right" (click)="$event.stopPropagation()">
                      <div class="inline-flex items-center gap-1.5">
                        <button
                          type="button"
                          (click)="openEditDrawer(coach)"
                          class="px-2.5 py-1.5 rounded-md border border-border bg-surface hover:border-primary text-[11px] font-semibold cursor-pointer"
                        >
                          Editar
                        </button>
                        <button
                          type="button"
                          [attr.data-testid]="'toggle-coach-btn-' + coach.id"
                          (click)="toggleCoachStatus(coach)"
                          class="px-2.5 py-1.5 rounded-md border border-border bg-surface hover:border-warning text-[11px] font-semibold cursor-pointer"
                        >
                          {{ coach.status === 'ACTIVE' ? 'Inactivar' : 'Activar' }}
                        </button>
                        @if (canDeleteCoaches()) {
                          <button
                            type="button"
                            [attr.data-testid]="'archive-coach-btn-' + coach.id"
                            (click)="openCoachLifecycle(coach, 'DELETE')"
                            class="px-2.5 py-1.5 rounded-md border border-error/30 bg-surface text-error hover:bg-error/10 text-[11px] font-semibold cursor-pointer"
                          >
                            Archivar
                          </button>
                        }
                      </div>
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="6" class="px-4 py-10 text-center text-bodytext">
                      Aún no registraste coaches en esta sucursal.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <app-table-pagination
            testId="coaches-pagination"
            itemLabel="coaches"
            [page]="coachesPage()"
            [pageSize]="coachesPageSize()"
            [totalItems]="filteredCoaches().length"
            [pageSizeOptions]="[10, 20, 50]"
            (pageChange)="coachesPage.set($event)"
            (pageSizeChange)="coachesPageSize.set($event); coachesPage.set(0)"
          ></app-table-pagination>
        </section>
      } @else {
        <!-- Registrar nueva sesión / venta comisionable -->
        <section class="tecton-card p-4 mb-4 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 class="text-sm font-bold text-link dark:text-white">Registrar Sesión o Comisión</h3>
              <p class="text-[11px] text-bodytext">Calcula automáticamente el monto según la política asignada al coach.</p>
            </div>
            @if (previewCommission() !== null) {
              <span class="px-3 py-1 rounded-full bg-lightprimary text-primary text-xs font-bold">
                Comisión estimada: Bs. {{ previewCommission() | number:'1.2-2' }}
              </span>
            }
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-2.5 items-end">
            <div>
              <label for="coach-rec-coach" class="text-[11px] font-semibold text-bodytext block mb-1">Coach</label>
              <select
                id="coach-rec-coach"
                [ngModel]="recordCoachId()"
                (ngModelChange)="recordCoachId.set($event)"
                class="w-full px-2.5 py-2 text-xs rounded-[7px] border border-border bg-surface text-link"
              >
                <option value="">Seleccionar...</option>
                @for (c of activeCoaches(); track c.id) {
                  <option [value]="c.id">{{ c.fullName }}</option>
                }
              </select>
            </div>
            <div>
              <label for="coach-rec-service" class="text-[11px] font-semibold text-bodytext block mb-1">Servicio / Clase</label>
              <input
                id="coach-rec-service"
                type="text"
                [ngModel]="recordServiceName()"
                (ngModelChange)="recordServiceName.set($event)"
                placeholder="Ej. Entrenamiento Personal"
                class="w-full px-2.5 py-2 text-xs rounded-[7px] border border-border bg-surface text-link"
              />
            </div>
            <div>
              <label for="coach-rec-customer" class="text-[11px] font-semibold text-bodytext block mb-1">Socio / Cliente</label>
              <input
                id="coach-rec-customer"
                type="text"
                [ngModel]="recordCustomerName()"
                (ngModelChange)="recordCustomerName.set($event)"
                placeholder="Opcional"
                class="w-full px-2.5 py-2 text-xs rounded-[7px] border border-border bg-surface text-link"
              />
            </div>
            <div>
              <label for="coach-rec-gross" class="text-[11px] font-semibold text-bodytext block mb-1">Monto Bruto (Bs.)</label>
              <input
                id="coach-rec-gross"
                type="number"
                min="0"
                step="0.01"
                [ngModel]="recordGrossAmount()"
                (ngModelChange)="recordGrossAmount.set(+$event || 0)"
                class="w-full px-2.5 py-2 text-xs rounded-[7px] border border-border bg-surface text-link"
              />
            </div>
            <div>
              <app-button
                variant="primary"
                size="sm"
                data-testid="record-commission-btn"
                [disabled]="!recordCoachId() || !recordServiceName().trim()"
                (btnClick)="submitCommission()"
              >
                Registrar Comisión
              </app-button>
            </div>
          </div>
        </section>

        <!-- Filtros y acción masiva -->
        <section class="tecton-card overflow-hidden">
          <div class="p-4 border-b border-border bg-surface flex flex-wrap items-center justify-between gap-2">
            <div class="flex flex-wrap items-center gap-2">
              <select
                [ngModel]="filterCoachId()"
                (ngModelChange)="filterCoachId.set($event); commissionsPage.set(0); loadCommissions()"
                class="px-2.5 py-1.5 text-xs rounded-md border border-border bg-surface text-link"
              >
                <option value="">Todos los coaches</option>
                @for (c of coaches(); track c.id) {
                  <option [value]="c.id">{{ c.fullName }}</option>
                }
              </select>
              <select
                [ngModel]="filterStatus()"
                (ngModelChange)="filterStatus.set($event); commissionsPage.set(0); loadCommissions()"
                class="px-2.5 py-1.5 text-xs rounded-md border border-border bg-surface text-link"
              >
                <option value="">Todos los estados</option>
                <option value="PENDING">Pendientes</option>
                <option value="PAID">Pagadas</option>
                <option value="VOIDED">Anuladas</option>
              </select>
            </div>

            @if (selectedEntryIds().length > 0) {
              <app-button
                variant="accent"
                size="sm"
                data-testid="batch-settle-btn"
                (btnClick)="settleBatch()"
              >
                Liquidar Seleccionadas ({{ selectedEntryIds().length }})
              </app-button>
            }
          </div>

          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse text-xs" data-testid="commissions-table">
              <thead>
                <tr class="border-b border-border bg-surface-muted/60 text-[11px] uppercase tracking-wider text-bodytext">
                  <th class="px-4 py-3 w-8"></th>
                  <th class="px-4 py-3 font-semibold">Fecha</th>
                  <th class="px-4 py-3 font-semibold">Coach</th>
                  <th class="px-4 py-3 font-semibold">Servicio / Socio</th>
                  <th class="px-4 py-3 font-semibold text-right">Bruto</th>
                  <th class="px-4 py-3 font-semibold text-right">Comisión</th>
                  <th class="px-4 py-3 font-semibold">Estado</th>
                  <th class="px-4 py-3 font-semibold text-right">Acciones</th>
                </tr>
              </thead>
              <tbody class="divide-y divide-border/80">
                @for (entry of paginatedCommissions(); track entry.id) {
                  <tr class="hover:bg-surface-muted/60 transition-colors">
                    <td class="px-4 py-3">
                      @if (entry.settlementStatus === 'PENDING') {
                        <input
                          type="checkbox"
                          [checked]="isEntrySelected(entry.id)"
                          (change)="toggleEntrySelection(entry.id)"
                        />
                      }
                    </td>
                    <td class="px-4 py-3 font-mono text-[11px]">{{ entry.entryDate }}</td>
                    <td class="px-4 py-3 font-bold text-link dark:text-white">{{ entry.coachName }}</td>
                    <td class="px-4 py-3">
                      <p class="font-medium text-link">{{ entry.serviceName }}</p>
                      @if (entry.customerName) {
                        <p class="text-[11px] text-bodytext">{{ entry.customerName }}</p>
                      }
                    </td>
                    <td class="px-4 py-3 text-right font-mono">Bs. {{ entry.grossAmount | number:'1.2-2' }}</td>
                    <td class="px-4 py-3 text-right font-mono font-bold text-primary">
                      Bs. {{ entry.commissionAmount | number:'1.2-2' }}
                    </td>
                    <td class="px-4 py-3">
                      <app-badge [color]="settlementBadge(entry.settlementStatus)" [dot]="true">
                        {{ entry.settlementStatus }}
                      </app-badge>
                    </td>
                    <td class="px-4 py-3 text-right">
                      @if (entry.settlementStatus === 'PENDING') {
                        <div class="inline-flex items-center gap-1.5">
                          <app-button
                            variant="primary"
                            size="xs"
                            [attr.data-testid]="'settle-commission-btn-' + entry.id"
                            (btnClick)="settleSingle(entry.id)"
                          >
                            Pagar
                          </app-button>
                          <button
                            type="button"
                            (click)="voidEntry(entry.id)"
                            class="px-2 py-1 rounded border border-border bg-surface text-error hover:bg-lighterror text-[11px] font-semibold cursor-pointer"
                          >
                            Anular
                          </button>
                        </div>
                      } @else if (entry.settledAt) {
                        <span class="text-[11px] text-bodytext">Liquidada</span>
                      }
                    </td>
                  </tr>
                } @empty {
                  <tr>
                    <td colspan="8" class="px-4 py-10 text-center text-bodytext">
                      Sin movimientos de comisiones para los filtros actuales.
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <app-table-pagination
            testId="commissions-pagination"
            itemLabel="comisiones"
            [page]="commissionsPage()"
            [pageSize]="commissionsPageSize()"
            [totalItems]="commissions().length"
            [pageSizeOptions]="[10, 20, 50]"
            (pageChange)="commissionsPage.set($event)"
            (pageSizeChange)="commissionsPageSize.set($event); commissionsPage.set(0)"
          ></app-table-pagination>
        </section>
      }

      <!-- Sidepanel Push Drawer Alta / Edición de Coach con Steppers Colapsables -->
      <app-drawer
        pageDrawer
        data-testid="coach-drawer"
        [isOpen]="coachDrawerOpen()"
        [title]="editingCoachId() ? 'Editar Coach' : 'Nuevo Coach / Colaborador'"
        subtitle="Configura identidad, modalidad de horario y política de comisiones."
        [isDirty]="coachFormDirty()"
        [hasFooter]="true"
        width="md"
        (closed)="closeCoachDrawer()"
      >
        <div class="space-y-3 text-xs">
          <app-step-section
            testId="coach-step-1"
            [stepNumber]="1"
            title="Identidad y Especialidad"
            subtitle="Datos personales, contacto y disciplina principal."
            [summary]="coachStep1Summary()"
            [expanded]="activeCoachStep() === 1"
            [completed]="!!formFullName().trim()"
            (headerClick)="activeCoachStep.set(1)"
          >
            <div class="space-y-3">
              <div>
                <label for="coach-form-name" class="font-semibold text-link block mb-1">Nombre completo *</label>
                <input
                  id="coach-form-name"
                  type="text"
                  [ngModel]="formFullName()"
                  (ngModelChange)="formFullName.set($event); coachFormDirty.set(true)"
                  placeholder="Ej. Coach Valeria Ríos"
                  class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                />
              </div>

              <div class="grid grid-cols-2 gap-2.5">
                <div>
                  <label for="coach-form-doc" class="font-semibold text-link block mb-1">CI / Documento</label>
                  <input
                    id="coach-form-doc"
                    type="text"
                    [ngModel]="formDoc()"
                    (ngModelChange)="formDoc.set($event); coachFormDirty.set(true)"
                    class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                  />
                </div>
                <div>
                  <label for="coach-form-phone" class="font-semibold text-link block mb-1">Teléfono</label>
                  <input
                    id="coach-form-phone"
                    type="text"
                    [ngModel]="formPhone()"
                    (ngModelChange)="formPhone.set($event); coachFormDirty.set(true)"
                    class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                  />
                </div>
              </div>

              <div>
                <label for="coach-form-specialty" class="font-semibold text-link block mb-1">Especialidad</label>
                <input
                  id="coach-form-specialty"
                  type="text"
                  [ngModel]="formSpecialty()"
                  (ngModelChange)="formSpecialty.set($event); coachFormDirty.set(true)"
                  placeholder="Musculación, CrossFit, Pilates..."
                  class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                />
              </div>

              <div class="flex justify-end pt-1">
                <button
                  type="button"
                  (click)="activeCoachStep.set(2)"
                  class="px-3 py-1.5 rounded-lg bg-lightprimary text-primary text-xs font-bold hover:bg-primary hover:text-white transition-colors cursor-pointer"
                >
                  Siguiente: Horario y Comisiones →
                </button>
              </div>
            </div>
          </app-step-section>

          <app-step-section
            testId="coach-step-2"
            [stepNumber]="2"
            title="Horario y Política de Comisiones"
            subtitle="Modalidad laboral, esquema de comisión y salario base."
            [summary]="coachStep2Summary()"
            [expanded]="activeCoachStep() === 2"
            [completed]="activeCoachStep() === 2 || !!editingCoachId()"
            (headerClick)="activeCoachStep.set(2)"
          >
            <div class="space-y-3">
              <div>
                <label for="coach-form-schedule" class="font-semibold text-link block mb-1">Modalidad de Horario</label>
                <select
                  id="coach-form-schedule"
                  [ngModel]="formScheduleMode()"
                  (ngModelChange)="formScheduleMode.set($event); coachFormDirty.set(true)"
                  class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                >
                  <option value="FIXED_SCHEDULE">Horario fijo</option>
                  <option value="PER_SESSION">Por sesión / clase</option>
                  <option value="MIXED">Mixto (horario + sesiones)</option>
                </select>
              </div>

              <div class="grid grid-cols-2 gap-2.5">
                <div>
                  <label for="coach-form-comm-type" class="font-semibold text-link block mb-1">Tipo de Comisión</label>
                  <select
                    id="coach-form-comm-type"
                    [ngModel]="formCommissionType()"
                    (ngModelChange)="formCommissionType.set($event); coachFormDirty.set(true)"
                    class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                  >
                    <option value="PERCENTAGE">Porcentaje (%)</option>
                    <option value="FIXED_PER_SESSION">Fijo por sesión (Bs.)</option>
                    <option value="NONE">Sin comisión</option>
                  </select>
                </div>
                <div>
                  <label for="coach-form-comm-val" class="font-semibold text-link block mb-1">
                    {{ formCommissionType() === 'PERCENTAGE' ? 'Porcentaje (%)' : 'Monto (Bs.)' }}
                  </label>
                  <input
                    id="coach-form-comm-val"
                    type="number"
                    min="0"
                    step="0.01"
                    [ngModel]="formCommissionValue()"
                    (ngModelChange)="formCommissionValue.set(+$event || 0); coachFormDirty.set(true)"
                    class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                  />
                </div>
              </div>

              <div>
                <label for="coach-form-salary" class="font-semibold text-link block mb-1">Salario base mensual (Bs.)</label>
                <input
                  id="coach-form-salary"
                  type="number"
                  min="0"
                  step="0.01"
                  [ngModel]="formBaseSalary()"
                  (ngModelChange)="formBaseSalary.set(+$event || 0); coachFormDirty.set(true)"
                  class="w-full px-3 py-2 rounded-[7px] border border-border bg-surface text-link"
                />
              </div>
            </div>
          </app-step-section>
        </div>

        <div drawerFooter class="flex justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="closeCoachDrawer()">
            Cancelar
          </app-button>
          <app-button
            variant="primary"
            size="sm"
            [disabled]="!formFullName().trim()"
            (btnClick)="saveCoach()"
          >
            {{ editingCoachId() ? 'Guardar Cambios' : 'Registrar Coach' }}
          </app-button>
        </div>
      </app-drawer>

      <app-lifecycle-impact-modal
        [isOpen]="lifecycleModalOpen()"
        [impact]="lifecycleImpact()"
        [isLoadingImpact]="isLoadingLifecycleImpact()"
        [isSubmitting]="isSubmittingLifecycle()"
        (confirmExecution)="confirmCoachLifecycle()"
        (cancelModal)="closeCoachLifecycle()"
      ></app-lifecycle-impact-modal>
    </app-page-wrapper>
  `,
})
export class CoachesComponent implements OnInit {
  private readonly coachesService = inject(CoachesService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly notificationService = inject(NotificationService, { optional: true });
  private readonly authService = inject(AuthService, { optional: true });

  readonly canDeleteCoaches = computed<boolean>(() => {
    const user = this.authService?.currentUser?.();
    if (!user) return true;
    return typeof this.authService?.hasPermission === 'function'
      ? this.authService.hasPermission('coaches:delete')
      : true;
  });

  readonly lifecycleModalOpen = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly isSubmittingLifecycle = signal<boolean>(false);
  readonly pendingLifecycleCoach = signal<CoachDto | null>(null);

  readonly activeTab = signal<'directory' | 'commissions'>('directory');
  readonly coaches = signal<CoachDto[]>([]);
  readonly commissions = signal<CoachCommissionEntryDto[]>([]);

  readonly coachSearch = signal<string>('');
  readonly coachesPage = signal<number>(0);
  readonly coachesPageSize = signal<number>(10);
  readonly commissionsPage = signal<number>(0);
  readonly commissionsPageSize = signal<number>(10);

  readonly filteredCoaches = computed<CoachDto[]>(() => {
    const q = this.coachSearch().trim().toLowerCase();
    const list = this.coaches();
    if (!q) return list;
    return list.filter((c) =>
      `${c.fullName} ${c.specialty ?? ''} ${c.documentNumber ?? ''}`.toLowerCase().includes(q)
    );
  });

  readonly paginatedCoaches = computed<CoachDto[]>(() => {
    const start = this.coachesPage() * this.coachesPageSize();
    return this.filteredCoaches().slice(start, start + this.coachesPageSize());
  });

  readonly paginatedCommissions = computed<CoachCommissionEntryDto[]>(() => {
    const start = this.commissionsPage() * this.commissionsPageSize();
    return this.commissions().slice(start, start + this.commissionsPageSize());
  });

  readonly activeCoaches = computed(() => this.coaches().filter((c) => c.status === 'ACTIVE'));
  readonly activeCoachesCount = computed(() => this.activeCoaches().length);
  readonly pendingTotal = computed(() =>
    this.commissions()
      .filter((c) => c.settlementStatus === 'PENDING')
      .reduce((acc, c) => acc + c.commissionAmount, 0)
  );
  readonly paidTotal = computed(() =>
    this.commissions()
      .filter((c) => c.settlementStatus === 'PAID')
      .reduce((acc, c) => acc + c.commissionAmount, 0)
  );
  readonly grossTotal = computed(() =>
    this.commissions()
      .filter((c) => c.settlementStatus !== 'VOIDED')
      .reduce((acc, c) => acc + c.grossAmount, 0)
  );

  // Filtros de comisiones
  readonly filterCoachId = signal<string>('');
  readonly filterStatus = signal<CommissionSettlementStatus | ''>('');
  readonly selectedEntryIds = signal<string[]>([]);

  // Registro rápido de comisión
  readonly recordCoachId = signal<string>('');
  readonly recordServiceName = signal<string>('');
  readonly recordCustomerName = signal<string>('');
  readonly recordGrossAmount = signal<number>(0);

  readonly previewCommission = computed<number | null>(() => {
    const coach = this.coaches().find((c) => c.id === this.recordCoachId());
    if (!coach) return null;
    if (coach.commissionType === 'PERCENTAGE') {
      return Number(((this.recordGrossAmount() * coach.commissionValue) / 100).toFixed(2));
    }
    if (coach.commissionType === 'FIXED_PER_SESSION') {
      return Number(coach.commissionValue.toFixed(2));
    }
    return 0;
  });

  // Drawer Coach
  readonly coachDrawerOpen = signal<boolean>(false);
  readonly coachFormDirty = signal<boolean>(false);
  readonly activeCoachStep = signal<1 | 2>(1);
  readonly editingCoachId = signal<string | null>(null);
  readonly formFullName = signal<string>('');
  readonly formDoc = signal<string>('');
  readonly formPhone = signal<string>('');
  readonly formSpecialty = signal<string>('');
  readonly formScheduleMode = signal<CoachScheduleMode>('PER_SESSION');
  readonly formCommissionType = signal<CommissionType>('PERCENTAGE');
  readonly formCommissionValue = signal<number>(20);
  readonly formBaseSalary = signal<number>(0);

  readonly coachStep1Summary = computed<string>(() => {
    const name = this.formFullName().trim() || 'Sin nombre';
    const spec = this.formSpecialty().trim() || 'Entrenador General';
    return `${name} · ${spec}`;
  });

  readonly coachStep2Summary = computed<string>(() => {
    const sched = this.scheduleLabel(this.formScheduleMode());
    const comm =
      this.formCommissionType() === 'PERCENTAGE'
        ? `${this.formCommissionValue()}%`
        : this.formCommissionType() === 'FIXED_PER_SESSION'
          ? `Bs. ${this.formCommissionValue()}/ses.`
          : 'Sin comisión';
    return `${sched} · ${comm} · Base Bs. ${this.formBaseSalary()}`;
  });

  ngOnInit(): void {
    this.loadCoaches();
    this.loadCommissions();
  }

  loadCoaches(): void {
    const branchId = this.branchContextService.activeBranchId() || null;
    this.coachesService.listCoaches(branchId).subscribe({
      next: (list) => this.coaches.set(list ?? []),
    });
  }

  loadCommissions(): void {
    const branchId = this.branchContextService.activeBranchId() || null;
    this.coachesService
      .listCommissions({
        branchId,
        coachId: this.filterCoachId() || null,
        status: this.filterStatus() || null,
      })
      .subscribe({
        next: (list) => {
          this.commissions.set(list ?? []);
          this.selectedEntryIds.set([]);
        },
      });
  }

  openCreateDrawer(): void {
    this.editingCoachId.set(null);
    this.activeCoachStep.set(1);
    this.coachFormDirty.set(false);
    this.formFullName.set('');
    this.formDoc.set('');
    this.formPhone.set('');
    this.formSpecialty.set('');
    this.formScheduleMode.set('PER_SESSION');
    this.formCommissionType.set('PERCENTAGE');
    this.formCommissionValue.set(20);
    this.formBaseSalary.set(0);
    this.coachDrawerOpen.set(true);
  }

  openEditDrawer(coach: CoachDto): void {
    this.editingCoachId.set(coach.id);
    this.activeCoachStep.set(1);
    this.coachFormDirty.set(false);
    this.formFullName.set(coach.fullName);
    this.formDoc.set(coach.documentNumber || '');
    this.formPhone.set(coach.phone || '');
    this.formSpecialty.set(coach.specialty || '');
    this.formScheduleMode.set(coach.scheduleMode);
    this.formCommissionType.set(coach.commissionType);
    this.formCommissionValue.set(coach.commissionValue);
    this.formBaseSalary.set(coach.baseSalary);
    this.coachDrawerOpen.set(true);
  }

  closeCoachDrawer(): void {
    this.coachDrawerOpen.set(false);
    this.coachFormDirty.set(false);
  }

  coachInitials(name: string): string {
    return (name || '')
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((p) => p[0]?.toUpperCase() ?? '')
      .join('') || 'C';
  }

  saveCoach(): void {
    const branchId = this.branchContextService.activeBranchId() || null;
    const payload = {
      branchId,
      fullName: this.formFullName().trim(),
      documentNumber: this.formDoc().trim() || null,
      phone: this.formPhone().trim() || null,
      specialty: this.formSpecialty().trim() || null,
      scheduleMode: this.formScheduleMode(),
      commissionType: this.formCommissionType(),
      commissionValue: this.formCommissionValue(),
      baseSalary: this.formBaseSalary(),
    };
    const editId = this.editingCoachId();
    const op$ = editId
      ? this.coachesService.updateCoach(editId, payload)
      : this.coachesService.createCoach(payload);

    op$.subscribe({
      next: () => {
        this.coachFormDirty.set(false);
        this.coachDrawerOpen.set(false);
        this.loadCoaches();
        this.notificationService?.success(editId ? 'Coach actualizado.' : 'Coach registrado.');
      },
    });
  }

  toggleCoachStatus(coach: CoachDto): void {
    if (coach.status === 'ACTIVE') {
      this.openCoachLifecycle(coach, 'DISABLE');
      return;
    }
    this.coachesService.updateStatus(coach.id, 'ACTIVE').subscribe({
      next: () => {
        this.loadCoaches();
        this.notificationService?.success('Estado del coach actualizado.');
      },
    });
  }

  openCoachLifecycle(coach: CoachDto, action: LifecycleAction): void {
    this.pendingLifecycleCoach.set(coach);
    this.lifecycleImpact.set(null);
    this.lifecycleModalOpen.set(true);
    this.isLoadingLifecycleImpact.set(true);
    this.coachesService.getCoachLifecycleImpact(coach.id, action).subscribe({
      next: (impact) => {
        this.lifecycleImpact.set(impact);
        this.isLoadingLifecycleImpact.set(false);
      },
      error: () => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeCoachLifecycle();
        this.notificationService?.error('No se pudo evaluar el impacto del coach.');
      },
    });
  }

  confirmCoachLifecycle(): void {
    const coach = this.pendingLifecycleCoach();
    const impact = this.lifecycleImpact();
    if (!coach || !impact) return;
    this.isSubmittingLifecycle.set(true);
    const req$: Observable<unknown> =
      impact.action === 'DELETE'
        ? this.coachesService.deleteCoach(coach.id)
        : this.coachesService.updateStatus(coach.id, 'INACTIVE');

    req$.subscribe({
      next: () => {
        this.isSubmittingLifecycle.set(false);
        this.closeCoachLifecycle();
        this.loadCoaches();
        this.notificationService?.success(
          impact.action === 'DELETE'
            ? `Coach "${coach.fullName}" enviado a Papelera.`
            : 'Estado del coach actualizado.'
        );
      },
      error: () => {
        this.isSubmittingLifecycle.set(false);
      },
    });
  }

  closeCoachLifecycle(): void {
    this.lifecycleModalOpen.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleCoach.set(null);
    this.isLoadingLifecycleImpact.set(false);
    this.isSubmittingLifecycle.set(false);
  }

  submitCommission(): void {
    if (!this.recordCoachId() || !this.recordServiceName().trim()) return;
    const branchId = this.branchContextService.activeBranchId() || null;
    this.coachesService
      .recordCommission({
        branchId,
        coachId: this.recordCoachId(),
        sourceType: 'SESSION' as CommissionSourceType,
        customerName: this.recordCustomerName().trim() || null,
        serviceName: this.recordServiceName().trim(),
        grossAmount: this.recordGrossAmount(),
      })
      .subscribe({
        next: () => {
          this.recordServiceName.set('');
          this.recordCustomerName.set('');
          this.recordGrossAmount.set(0);
          this.loadCommissions();
          this.notificationService?.success('Comisión registrada.');
        },
      });
  }

  isEntrySelected(id: string): boolean {
    return this.selectedEntryIds().includes(id);
  }

  toggleEntrySelection(id: string): void {
    this.selectedEntryIds.update((curr) =>
      curr.includes(id) ? curr.filter((x) => x !== id) : [...curr, id]
    );
  }

  settleSingle(entryId: string): void {
    this.coachesService
      .settleCommissions({
        entryIds: [entryId],
        notes: 'Liquidación registrada desde módulo de Coaches',
      })
      .subscribe({
        next: () => {
          this.loadCommissions();
          this.notificationService?.success('Comisión liquidada.');
        },
      });
  }

  settleBatch(): void {
    const ids = this.selectedEntryIds();
    if (ids.length === 0) return;
    this.coachesService
      .settleCommissions({
        entryIds: ids,
        notes: 'Liquidación en lote desde módulo de Coaches',
      })
      .subscribe({
        next: () => {
          this.loadCommissions();
          this.notificationService?.success('Comisiones liquidadas.');
        },
      });
  }

  voidEntry(entryId: string): void {
    this.coachesService.voidCommission(entryId).subscribe({
      next: () => {
        this.loadCommissions();
        this.notificationService?.success('Comisión anulada.');
      },
    });
  }

  scheduleLabel(mode: CoachScheduleMode): string {
    switch (mode) {
      case 'FIXED_SCHEDULE':
        return 'Horario Fijo';
      case 'PER_SESSION':
        return 'Por Sesión';
      case 'MIXED':
        return 'Mixto';
    }
  }

  settlementBadge(status: CommissionSettlementStatus): 'success' | 'warning' | 'error' {
    switch (status) {
      case 'PAID':
        return 'success';
      case 'PENDING':
        return 'warning';
      case 'VOIDED':
        return 'error';
    }
  }
}

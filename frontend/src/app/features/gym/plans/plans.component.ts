import { Component, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { Observable, map, of, switchMap } from 'rxjs';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { CatalogService } from '../../../core/services/catalog.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { AuthService } from '../../../core/services/auth.service';
import { CategoryDto, ComboDto, DishPriceDto } from '../../../core/models/catalog.models';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../../core/models/lifecycle.models';
import {
  BranchScope,
  CatalogItemKind,
  CreateSubscriptionPlanRequest,
  PlanMode,
  SubscriptionPlanDto,
  TriggerSource,
} from '../../../core/models/gym.models';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  StepSectionComponent,
  TablePaginationComponent,
} from '../../../shared/components/ui';
import { PlanDisciplinesEditorComponent } from './components/plan-disciplines-editor.component';
import { PlanChangeModalComponent, PlanCloneRequest } from './components/plan-change-modal.component';

interface EditableTriggerRow {
  triggerSource: TriggerSource;
  catalogItemId: string;
  catalogItemKind: CatalogItemKind;
  quantityMultiplier: number;
  isActive: boolean;
}

@Component({
  selector: 'app-gym-plans',
  standalone: true,
  imports: [
    PlanDisciplinesEditorComponent,
    PlanChangeModalComponent,
    CommonModule,
    FormsModule,
    RouterLink,
    PageWrapperComponent,
    ButtonComponent,
    BadgeComponent,
    DrawerComponent,
    IconComponent,
    SearchableSelectComponent,
    StepSectionComponent,
    TablePaginationComponent,
    LifecycleImpactModalComponent,
  ],
  template: `
    <app-page-wrapper
      title="Planes y Reglas de Activación"
      subtitle="Configura duración o paquetes de sesiones, cobertura entre sucursales, congelamiento y qué ventas POS o altas activan cada plan."
    >
      <div pageActions class="flex items-center gap-2">
        <a
          routerLink="/catalog"
          class="px-3 py-2 rounded-[7px] border border-border bg-surface text-xs font-semibold text-link hover:border-primary inline-flex items-center gap-1.5"
        >
          <app-icon name="tag" size="xs"></app-icon>
          Crear Servicio en Catálogo
        </a>
        <app-button
          variant="primary"
          size="md"
          data-testid="new-plan-btn"
          (btnClick)="openCreateDrawer()"
        >
          <app-icon name="plus" size="sm" class="mr-1"></app-icon>
          Nuevo Plan
        </app-button>
      </div>

      @if (isLoading()) {
        <div class="tecton-card p-8 text-center text-sm text-bodytext">Cargando catálogo de planes...</div>
      } @else if (plans().length === 0) {
        <div class="tecton-card p-10 text-center space-y-3">
          <app-icon name="fitness" size="xl" class="mx-auto text-bodytext opacity-50"></app-icon>
          <h3 class="text-base font-bold text-link">Aún no hay planes de membresía</h3>
          <p class="text-xs text-bodytext max-w-md mx-auto">
            Crea tus planes mensuales, pases de sesiones o días de prueba y enlázalos con productos de servicio del POS o al registro de socios.
          </p>
          <app-button variant="primary" size="sm" (btnClick)="openCreateDrawer()">
            Crear primer plan
          </app-button>
        </div>
      } @else {
        <!-- Barra de búsqueda y filtro integrada -->
        <section class="tecton-card p-4 mb-5 flex flex-col sm:flex-row sm:items-center gap-3">
          <div class="relative flex-1">
            <app-icon
              name="magnifer"
              size="sm"
              class="text-bodytext absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
            ></app-icon>
            <input
              type="search"
              data-testid="plans-search-input"
              [ngModel]="planSearch()"
              (ngModelChange)="onPlanSearchChange($event)"
              placeholder="Buscar plan por nombre o descripción..."
              class="w-full pl-9 pr-3 py-2 text-sm rounded-[7px] border border-border bg-surface-muted/40 text-link focus:bg-surface focus:border-primary focus:outline-none"
            />
          </div>
          <select
            data-testid="plans-status-filter"
            [ngModel]="planStatusFilter()"
            (ngModelChange)="onPlanStatusFilterChange($event)"
            aria-label="Filtrar planes por estado"
            class="px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
          >
            <option value="ALL">Todos ({{ plans().length }})</option>
            <option value="ACTIVE">Activos</option>
            <option value="INACTIVE">Inactivos</option>
          </select>
        </section>

        @if (filteredPlans().length === 0) {
          <div class="tecton-card p-8 text-center text-xs text-bodytext">
            No se encontraron planes con los filtros aplicados.
          </div>
        } @else {
          <div class="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4" data-testid="plans-grid">
            @for (plan of paginatedPlans(); track plan.id) {
              <article
                [attr.data-testid]="'plan-card-' + plan.id"
                tabindex="0"
                (click)="openEditDrawer(plan)"
                (keydown.enter)="openEditDrawer(plan)"
                class="tecton-card tecton-surface-hover p-5 flex flex-col gap-3.5 cursor-pointer border-t-4 hover:border-primary/60 focus:outline-none focus:ring-2 focus:ring-primary/40"
                [class.border-t-primary]="plan.isActive"
                [class.border-t-border]="!plan.isActive"
                [class.ring-2]="selectedPlan()?.id === plan.id && drawerOpen()"
                [class.ring-primary/30]="selectedPlan()?.id === plan.id && drawerOpen()"
              >
                <div class="flex items-start justify-between gap-2">
                  <div class="min-w-0">
                    <div class="flex items-center gap-2">
                      <span class="w-8 h-8 rounded-lg bg-lightprimary text-primary flex items-center justify-center shrink-0">
                        <app-icon name="fitness" size="sm"></app-icon>
                      </span>
                      <h3 class="text-base font-bold text-link truncate">{{ plan.name }}</h3>
                    </div>
                    <p class="text-xs text-bodytext line-clamp-2 mt-1.5">
                      {{ plan.description || 'Sin descripción comercial' }}
                    </p>
                  </div>
                  <app-badge [color]="plan.isActive ? 'success' : 'neutral'" [dot]="true">
                    {{ plan.isActive ? 'Activo' : 'Inactivo' }}
                  </app-badge>
                </div>

                <div class="grid grid-cols-2 gap-2.5 text-xs p-3.5 rounded-lg bg-surface-muted/70 border border-border">
                  <div>
                    <span class="text-bodytext block text-[10px] font-semibold uppercase tracking-wide">Modalidad</span>
                    <strong class="text-link">
                      {{ plan.planMode === 'DURATION' ? (plan.durationDays + ' días') : (plan.totalSessions + ' sesiones') }}
                    </strong>
                  </div>
                  <div>
                    <span class="text-bodytext block text-[10px] font-semibold uppercase tracking-wide">Cobertura</span>
                    <strong class="text-link">{{ scopeLabel(plan.branchScope) }}</strong>
                  </div>
                  <div>
                    <span class="text-bodytext block text-[10px] font-semibold uppercase tracking-wide">Freeze</span>
                    <strong class="text-link">
                      {{ plan.allowFreeze ? ('Hasta ' + plan.maxFreezeDays + ' días') : 'No permitido' }}
                    </strong>
                  </div>
                  <div>
                    <span class="text-bodytext block text-[10px] font-semibold uppercase tracking-wide">Reglas POS / Alta</span>
                    <strong class="text-primary">{{ plan.triggers.length }} regla(s)</strong>
                  </div>
                </div>

                <div class="mt-auto flex items-center justify-between pt-3 border-t border-border text-xs">
                  <button
                    type="button"
                    [attr.data-testid]="'plan-edit-btn-' + plan.id"
                    (click)="$event.stopPropagation(); openEditDrawer(plan)"
                    class="font-semibold text-primary hover:underline cursor-pointer inline-flex items-center gap-1"
                  >
                    <app-icon name="pen-new-square" size="xs"></app-icon>
                    <span>Editar plan y reglas</span>
                  </button>
                  <div class="inline-flex items-center gap-3">
                    <button
                      type="button"
                      [attr.data-testid]="'toggle-plan-btn-' + plan.id"
                      (click)="$event.stopPropagation(); togglePlanStatus(plan)"
                      class="font-semibold text-bodytext hover:text-link cursor-pointer"
                    >
                      {{ plan.isActive ? 'Pausar' : 'Activar' }}
                    </button>
                    @if (canDeleteSubscriptions()) {
                      <button
                        type="button"
                        [attr.data-testid]="'archive-plan-btn-' + plan.id"
                        (click)="$event.stopPropagation(); openPlanLifecycle(plan, 'DELETE')"
                        class="font-semibold text-error hover:underline cursor-pointer"
                      >
                        Archivar
                      </button>
                    }
                  </div>
                </div>
              </article>
            }
          </div>

          <div class="tecton-card overflow-hidden mt-4">
            <app-table-pagination
              testId="plans-pagination"
              itemLabel="planes"
              [page]="plansPage()"
              [pageSize]="plansPageSize()"
              [totalItems]="filteredPlans().length"
              [pageSizeOptions]="[6, 9, 12, 24]"
              (pageChange)="plansPage.set($event)"
              (pageSizeChange)="plansPageSize.set($event); plansPage.set(0)"
            ></app-table-pagination>
          </div>
        }
      }

      <!-- Drawer relativo push-container de Plan + Triggers N:M con Steppers Colapsables -->
      <app-drawer
        pageDrawer
        [isOpen]="drawerOpen()"
        [title]="selectedPlan() ? selectedPlan()!.name : 'Nuevo Plan de Membresía'"
        subtitle="Configura vigencia, restricciones y reglas de asignación por pasos."
        [isDirty]="isDirty()"
        [hasFooter]="true"
        width="lg"
        (closed)="drawerOpen.set(false); isDirty.set(false)"
      >
        <div class="space-y-3">
          <!-- PASO 1: IDENTIDAD Y MODALIDAD -->
          <app-step-section
            testId="plan-step-1"
            [stepNumber]="1"
            title="Identidad y Modalidad"
            subtitle="Nombre comercial, descripción y tipo de vigencia."
            [summary]="planStep1Summary()"
            [expanded]="activePlanStep() === 1"
            [completed]="!!name().trim()"
            (headerClick)="activePlanStep.set(1)"
          >
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
              <div class="sm:col-span-2">
                <label for="plan-name-input" class="text-xs font-semibold text-link block mb-1">
                  Nombre del Plan <span class="text-error">*</span>
                </label>
                <input
                  id="plan-name-input"
                  type="text"
                  data-testid="plan-name-input"
                  [ngModel]="name()"
                  (ngModelChange)="name.set($event); isDirty.set(true)"
                  placeholder="Ej: Plan Mensual Full"
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                />
              </div>

              <div class="sm:col-span-2">
                <label for="plan-desc-input" class="text-xs font-semibold text-link block mb-1">Descripción</label>
                <textarea
                  id="plan-desc-input"
                  rows="2"
                  [ngModel]="description()"
                  (ngModelChange)="description.set($event); isDirty.set(true)"
                  placeholder="Beneficios incluidos, horarios o restricciones..."
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                ></textarea>
              </div>

              <div>
                <label for="plan-mode-select" class="text-xs font-semibold text-link block mb-1">Modalidad</label>
                <select
                  id="plan-mode-select"
                  data-testid="plan-mode-select"
                  [ngModel]="planMode()"
                  (ngModelChange)="planMode.set($event); isDirty.set(true)"
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                >
                  <option value="DURATION">Por Duración (Días calendario)</option>
                  <option value="SESSION_PACK">Por Paquete de Sesiones (Tiquetera)</option>
                </select>
              </div>

              <div>
                <label for="plan-duration-input" class="text-xs font-semibold text-link block mb-1">
                  Días de Vigencia
                </label>
                <input
                  id="plan-duration-input"
                  type="number"
                  min="1"
                  data-testid="plan-duration-input"
                  [ngModel]="durationDays()"
                  (ngModelChange)="durationDays.set(+$event || 30); isDirty.set(true)"
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                />
              </div>

              @if (planMode() === 'SESSION_PACK') {
                <div class="sm:col-span-2">
                  <label for="plan-sessions-input" class="text-xs font-semibold text-link block mb-1">
                    Sesiones Incluidas
                  </label>
                  <input
                    id="plan-sessions-input"
                    type="number"
                    min="1"
                    data-testid="plan-sessions-input"
                    [ngModel]="totalSessions()"
                    (ngModelChange)="totalSessions.set(+$event || 10); isDirty.set(true)"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>
              }
            </div>

            <div class="flex justify-end pt-3">
              <button
                type="button"
                data-testid="plan-step-1-next"
                (click)="activePlanStep.set(2)"
                class="px-3 py-1.5 rounded-lg bg-lightprimary text-primary text-xs font-bold hover:bg-primary hover:text-white transition-colors cursor-pointer"
              >
                Siguiente: Cobertura y Horarios →
              </button>
            </div>
          </app-step-section>

          <!-- PASO 2: COBERTURA, HORARIOS Y CONGELAMIENTO -->
          <app-step-section
            testId="plan-step-2"
            [stepNumber]="2"
            title="Cobertura, Horarios y Freeze"
            subtitle="Sucursales habilitadas, días permitidos, franja horaria y congelamiento."
            [summary]="planStep2Summary()"
            [expanded]="activePlanStep() === 2"
            [completed]="activePlanStep() > 2 || !!selectedPlan()"
            (headerClick)="activePlanStep.set(2)"
          >
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
              <div>
                <label for="plan-scope-select" class="text-xs font-semibold text-link block mb-1">Alcance de Sucursales</label>
                <select
                  id="plan-scope-select"
                  [ngModel]="branchScope()"
                  (ngModelChange)="branchScope.set($event); isDirty.set(true)"
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                >
                  <option value="SINGLE_BRANCH">Sucursal Única</option>
                  <option value="SELECTED_BRANCHES">Multisucursal Seleccionada</option>
                  <option value="ALL_BRANCHES">Todas las Sucursales</option>
                </select>
              </div>

              <div>
                <label for="plan-priority-input" class="text-xs font-semibold text-link block mb-1">
                  Prioridad (desempate multi-plan)
                </label>
                <input
                  id="plan-priority-input"
                  type="number"
                  [ngModel]="selectionPriority()"
                  (ngModelChange)="selectionPriority.set(+$event || 100); isDirty.set(true)"
                  class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                />
              </div>

              <div class="flex items-center gap-2 pt-1">
                <input
                  id="plan-allow-freeze"
                  type="checkbox"
                  [ngModel]="allowFreeze()"
                  (ngModelChange)="allowFreeze.set(!!$event); isDirty.set(true)"
                  class="rounded border-border text-primary focus:ring-primary"
                />
                <label for="plan-allow-freeze" class="text-xs font-semibold text-link">
                  Permitir congelamiento (Freeze)
                </label>
              </div>

              @if (allowFreeze()) {
                <div>
                  <label for="plan-max-freeze" class="text-xs font-semibold text-link block mb-1">
                    Máximo días de freeze acumulables
                  </label>
                  <input
                    id="plan-max-freeze"
                    type="number"
                    min="0"
                    [ngModel]="maxFreezeDays()"
                    (ngModelChange)="maxFreezeDays.set(Math.max(0, +$event || 0)); isDirty.set(true)"
                    class="w-full px-3 py-2 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                  />
                </div>
              }

              <!-- Restricciones de Cobertura, Horarios y Límite Diario (OBS-036) -->
              <div class="sm:col-span-2 p-3.5 rounded-lg border border-border bg-surface-muted/40 space-y-3" data-testid="plan-restrictions-box">
                <div class="flex items-center justify-between gap-2">
                  <h4 class="text-xs font-bold uppercase tracking-wider text-link">Restricciones de Acceso</h4>
                  <span class="text-[11px] text-bodytext">Vacío = acceso libre</span>
                </div>

                @if (branchScope() === 'SELECTED_BRANCHES') {
                  <div>
                    <span class="text-xs font-semibold text-link block mb-1.5">Sucursales Habilitadas (Multisucursal)</span>
                    @if (availableBranches().length === 0) {
                      <p class="text-[11px] text-bodytext italic">No hay otras sucursales cargadas para seleccionar.</p>
                    } @else {
                      <div class="flex flex-wrap gap-2">
                        @for (br of availableBranches(); track br.id) {
                          <label class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded border border-border bg-surface text-xs cursor-pointer">
                            <input
                              type="checkbox"
                              [checked]="allowedBranchIds().includes(br.id)"
                              (change)="toggleAllowedBranch(br.id, $any($event.target).checked)"
                              class="rounded border-border text-primary focus:ring-primary"
                            />
                            <span>{{ br.name }}</span>
                          </label>
                        }
                      </div>
                    }
                  </div>
                }

                <div>
                  <span class="text-xs font-semibold text-link block mb-1.5">Días Permitidos de la Semana</span>
                  <div class="flex flex-wrap gap-1.5">
                    @for (day of weekDays; track day.code) {
                      <label
                        class="inline-flex items-center gap-1 px-2.5 py-1 rounded border text-xs font-medium cursor-pointer transition-colors"
                        [class.bg-lightprimary]="allowedDays().includes(day.code)"
                        [class.border-primary]="allowedDays().includes(day.code)"
                        [class.text-primary]="allowedDays().includes(day.code)"
                        [class.bg-surface]="!allowedDays().includes(day.code)"
                        [class.border-border]="!allowedDays().includes(day.code)"
                        [attr.data-testid]="'plan-day-' + day.code"
                      >
                        <input
                          type="checkbox"
                          class="sr-only"
                          [checked]="allowedDays().includes(day.code)"
                          (change)="toggleAllowedDay(day.code, $any($event.target).checked)"
                        />
                        <span>{{ day.label }}</span>
                      </label>
                    }
                  </div>
                </div>

                <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
                  <div>
                    <label for="plan-time-from" class="text-xs font-semibold text-link block mb-1">Hora Desde</label>
                    <input
                      id="plan-time-from"
                      type="time"
                      [ngModel]="allowedTimeFrom()"
                      (ngModelChange)="allowedTimeFrom.set($event || ''); isDirty.set(true)"
                      class="w-full px-3 py-1.5 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>
                  <div>
                    <label for="plan-time-to" class="text-xs font-semibold text-link block mb-1">Hora Hasta</label>
                    <input
                      id="plan-time-to"
                      type="time"
                      [ngModel]="allowedTimeTo()"
                      (ngModelChange)="allowedTimeTo.set($event || ''); isDirty.set(true)"
                      class="w-full px-3 py-1.5 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>
                  <div>
                    <label for="plan-max-checkins" class="text-xs font-semibold text-link block mb-1">Máx. Ingresos / Día</label>
                    <input
                      id="plan-max-checkins"
                      type="number"
                      min="1"
                      placeholder="Sin límite"
                      [ngModel]="maxCheckinsPerDay()"
                      (ngModelChange)="maxCheckinsPerDay.set($event ? Math.max(1, +$event) : null); isDirty.set(true)"
                      class="w-full px-3 py-1.5 text-sm rounded-[7px] border border-border bg-surface text-link focus:border-primary focus:outline-none"
                    />
                  </div>
                </div>
              </div>
            </div>

            <div class="flex justify-between items-center pt-3">
              <button
                type="button"
                (click)="activePlanStep.set(1)"
                class="text-xs font-semibold text-bodytext hover:text-link cursor-pointer"
              >
                ← Volver al paso 1
              </button>
              <button
                type="button"
                data-testid="plan-step-2-next"
                (click)="activePlanStep.set(3)"
                class="px-3 py-1.5 rounded-lg bg-lightprimary text-primary text-xs font-bold hover:bg-primary hover:text-white transition-colors cursor-pointer"
              >
                Siguiente: Reglas de Asignación →
              </button>
            </div>
          </app-step-section>

          <!-- PASO 3: REGLAS DE ASIGNACIÓN AUTOMÁTICA -->
          <app-step-section
            testId="plan-step-3"
            [stepNumber]="3"
            title="Reglas de Asignación Automática"
            subtitle="Vincula qué Producto, Servicio o Combo en POS (o alta de socio) activa este plan."
            [summary]="planStep3Summary()"
            [expanded]="activePlanStep() === 3"
            [completed]="editableTriggers().length > 0"
            (headerClick)="activePlanStep.set(3)"
          >
            <div class="space-y-3">
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-2" data-testid="plan-rules-actions-row">
                <button
                  type="button"
                  data-testid="open-inline-service-btn"
                  (click)="openInlineServiceForm()"
                  class="w-full px-3 py-2 rounded-lg border border-primary/40 bg-surface text-primary text-xs font-semibold hover:bg-lightprimary transition-colors cursor-pointer text-center"
                >
                  Crear Servicio y Asociar
                </button>
                <button
                  type="button"
                  data-testid="add-plan-trigger-btn"
                  (click)="addTriggerRow()"
                  class="w-full px-3 py-2 rounded-lg bg-lightprimary text-primary text-xs font-semibold hover:bg-primary hover:text-white transition-colors cursor-pointer text-center"
                >
                  Añadir Servicio Existente
                </button>
              </div>

              @if (inlineServiceConfirmation(); as msg) {
                <div
                  data-testid="inline-service-created-banner"
                  class="p-2.5 rounded-lg border border-success/40 bg-lightsuccess text-success text-xs font-semibold flex items-center justify-between gap-2"
                >
                  <span>{{ msg }}</span>
                  <button
                    type="button"
                    (click)="inlineServiceConfirmation.set(null)"
                    class="text-xs opacity-70 hover:opacity-100 cursor-pointer"
                  >
                    ×
                  </button>
                </div>
              }

              @if (creatingServiceOpen()) {
                <div class="p-3 rounded-lg border border-primary/40 bg-surface space-y-2.5" data-testid="inline-service-form">
                  <div class="flex items-center justify-between">
                    <span class="text-xs font-bold text-primary">Nuevo Servicio en Catálogo POS (sin inventario)</span>
                    <button
                      type="button"
                      (click)="creatingServiceOpen.set(false)"
                      class="text-xs text-bodytext hover:text-link cursor-pointer"
                    >
                      Cerrar
                    </button>
                  </div>
                  @if (categories().length === 0) {
                    <p class="text-xs text-warning">
                      No existen categorías en el catálogo. Crea primero una categoría en Catálogo antes de generar el servicio.
                    </p>
                  } @else {
                    <div class="grid grid-cols-1 sm:grid-cols-12 gap-2 items-end text-xs">
                      <div class="sm:col-span-5">
                        <label for="inline-srv-name" class="block font-semibold text-link mb-1">Nombre del Servicio</label>
                        <input
                          id="inline-srv-name"
                          type="text"
                          [ngModel]="newServiceName()"
                          (ngModelChange)="newServiceName.set($event)"
                          class="w-full px-2.5 py-1.5 rounded border border-border bg-surface text-link"
                          placeholder="Ej: Mensualidad Gimnasio"
                        />
                      </div>
                      <div class="sm:col-span-3">
                        <label for="inline-srv-price" class="block font-semibold text-link mb-1">Precio Venta (Bs.)</label>
                        <input
                          id="inline-srv-price"
                          type="number"
                          min="0"
                          step="0.01"
                          [ngModel]="newServicePrice()"
                          (ngModelChange)="newServicePrice.set(Math.max(0, +$event || 0))"
                          class="w-full px-2.5 py-1.5 rounded border border-border bg-surface text-link"
                        />
                      </div>
                      <div class="sm:col-span-4">
                        <label for="inline-srv-cat" class="block font-semibold text-link mb-1">Categoría</label>
                        <select
                          id="inline-srv-cat"
                          [ngModel]="newServiceCategoryId()"
                          (ngModelChange)="newServiceCategoryId.set($event)"
                          class="w-full px-2.5 py-1.5 rounded border border-border bg-surface text-link"
                        >
                          @for (cat of categories(); track cat.id) {
                            <option [value]="cat.id">{{ cat.name }}</option>
                          }
                        </select>
                      </div>
                    </div>
                    <div class="flex justify-end gap-2 pt-1">
                      <app-button variant="neutral" size="sm" (btnClick)="creatingServiceOpen.set(false)">
                        Cancelar
                      </app-button>
                      <app-button
                        variant="primary"
                        size="sm"
                        data-testid="confirm-inline-service-btn"
                        [disabled]="isCreatingService() || !newServiceName().trim() || !newServiceCategoryId()"
                        (btnClick)="createInlineService()"
                      >
                        {{ isCreatingService() ? 'Creando...' : 'Crear y Asociar al Plan' }}
                      </app-button>
                    </div>
                  }
                </div>
              }

              @if (editableTriggers().length === 0) {
                <p class="text-xs text-bodytext italic">Sin reglas configuradas (requiere cobro manual o autorización en Recepción).</p>
              } @else {
                <div class="space-y-2">
                  @for (tr of editableTriggers(); track $index; let idx = $index) {
                    <div class="p-2.5 rounded border border-border bg-surface grid grid-cols-1 sm:grid-cols-12 gap-2 items-center text-xs">
                      <div class="sm:col-span-4">
                        <select
                          [ngModel]="tr.triggerSource"
                          (ngModelChange)="updateTriggerRow(idx, { triggerSource: $event })"
                          class="w-full px-2 py-1.5 rounded border border-border bg-surface text-link"
                        >
                          <option value="CATALOG_ITEM">Venta en POS (Ítem)</option>
                          <option value="CUSTOMER_ONBOARDING">Alta de Nuevo Socio</option>
                        </select>
                      </div>

                      @if (tr.triggerSource === 'CATALOG_ITEM') {
                        <div class="sm:col-span-5">
                          <app-searchable-select
                            [options]="catalogSelectOptions()"
                            [value]="tr.catalogItemId"
                            (valueChange)="onTriggerCatalogItemChange(idx, $event)"
                            [compact]="true"
                            [testId]="'plan-trigger-select-' + idx"
                            placeholder="Buscar producto, servicio o combo..."
                          ></app-searchable-select>
                        </div>
                      } @else {
                        <div class="sm:col-span-5 text-[11px] text-bodytext italic px-2">
                          Se activa 1 sola vez al crear socio
                        </div>
                      }

                      <div class="sm:col-span-2">
                        <input
                          type="number"
                          min="1"
                          [ngModel]="tr.quantityMultiplier"
                          (ngModelChange)="updateTriggerRow(idx, { quantityMultiplier: Math.max(1, +$event || 1) })"
                          title="Multiplicador"
                          class="w-full px-2 py-1.5 rounded border border-border bg-surface text-link text-center"
                        />
                      </div>

                      <div class="sm:col-span-1 text-right">
                        <button
                          type="button"
                          (click)="removeTriggerRow(idx)"
                          class="p-1 text-error hover:bg-lighterror rounded cursor-pointer"
                          title="Quitar regla"
                        >
                          <app-icon name="trash-bin" size="xs"></app-icon>
                        </button>
                      </div>
                    </div>
                  }
                </div>
              }
            </div>
          </app-step-section>

          <!-- PASO 4: DISCIPLINAS Y REPARTO -->
          <app-step-section
            testId="plan-step-4"
            [stepNumber]="4"
            title="Disciplinas y reparto del plan"
            subtitle="Opcional. Qué disciplinas incluye y cuánto de lo pagado toca a cada una."
            [summary]="disciplinesSummary()"
            [expanded]="activePlanStep() === 4"
            [completed]="(disciplinesEditor()?.items()?.length ?? 0) > 0"
            (headerClick)="activePlanStep.set(4)"
          >
            @if (drawerOpen()) {
              <app-plan-disciplines-editor
                [planId]="selectedPlan()?.id ?? null"
                [planBranchId]="planBranchId()"
                [branchId]="activeBranchId()"
                (changed)="isDirty.set(true)"
              />
            }
          </app-step-section>
        </div>

        <div drawerFooter class="flex items-center justify-end gap-2">
          <app-button variant="neutral" size="sm" (btnClick)="drawerOpen.set(false)">
            Cancelar
          </app-button>
          <app-button
            variant="primary"
            size="sm"
            data-testid="save-plan-btn"
            [disabled]="isSaving() || !name().trim()"
            (btnClick)="savePlan()"
          >
            {{ isSaving() ? 'Guardando...' : selectedPlan() ? 'Guardar Plan' : 'Crear Plan' }}
          </app-button>
        </div>
      </app-drawer>

      <app-plan-change-modal
      [isOpen]="planChangeOpen()"
      [originalName]="selectedPlan()?.name ?? ''"
      [suggestedName]="name()"
      [saving]="isSaving()"
      (clone)="savePlan($event)"
      (changeSame)="savePlan('same')"
      (closed)="planChangeOpen.set(false)"
    />

    <app-lifecycle-impact-modal
        [isOpen]="lifecycleModalOpen()"
        [impact]="lifecycleImpact()"
        [isLoadingImpact]="isLoadingLifecycleImpact()"
        [isSubmitting]="isSubmittingLifecycle()"
        [allowDependentSelection]="true"
        [allowPauseFallback]="true"
        (pauseInstead)="switchArchiveToPause()"
        (confirmExecution)="confirmPlanLifecycle($event)"
        (cancelModal)="closePlanLifecycle()"
      ></app-lifecycle-impact-modal>
    </app-page-wrapper>
  `,
})
export class PlansComponent implements OnInit {
  protected readonly Math = Math;
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly catalogService = inject(CatalogService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly notificationService = inject(NotificationService, { optional: true });
  private readonly authService = inject(AuthService, { optional: true });

  readonly canDeleteSubscriptions = computed<boolean>(() => {
    const user = this.authService?.currentUser?.();
    if (!user) return true;
    return typeof this.authService?.hasPermission === 'function'
      ? this.authService.hasPermission('subscriptions:delete')
      : true;
  });

  readonly lifecycleModalOpen = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly isSubmittingLifecycle = signal<boolean>(false);
  readonly pendingLifecyclePlan = signal<SubscriptionPlanDto | null>(null);

  readonly plans = signal<SubscriptionPlanDto[]>([]);
  readonly dishes = signal<DishPriceDto[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly categories = signal<CategoryDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);

  readonly drawerOpen = signal<boolean>(false);
  readonly isDirty = signal<boolean>(false);
  readonly selectedPlan = signal<SubscriptionPlanDto | null>(null);
  readonly activePlanStep = signal<1 | 2 | 3 | 4>(1);
  private readonly disciplinesEditor = viewChild(PlanDisciplinesEditorComponent);
  readonly planChangeOpen = signal(false);
  readonly activeBranchId = computed(() => this.branchContextService.activeBranchId() || null);
  readonly planBranchId = computed(() => (this.branchScope() === 'SINGLE_BRANCH' ? this.activeBranchId() : null));

  readonly planSearch = signal<string>('');
  readonly planStatusFilter = signal<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  readonly plansPage = signal<number>(0);
  readonly plansPageSize = signal<number>(9);

  readonly name = signal<string>('');
  readonly description = signal<string>('');
  readonly planMode = signal<PlanMode>('DURATION');
  readonly durationDays = signal<number>(30);
  readonly totalSessions = signal<number>(10);
  readonly branchScope = signal<BranchScope>('SINGLE_BRANCH');
  readonly allowedBranchIds = signal<string[]>([]);
  readonly allowedDays = signal<string[]>([]);
  readonly allowedTimeFrom = signal<string>('');
  readonly allowedTimeTo = signal<string>('');
  readonly maxCheckinsPerDay = signal<number | null>(null);
  readonly selectionPriority = signal<number>(100);
  readonly allowFreeze = signal<boolean>(true);
  readonly maxFreezeDays = signal<number>(15);
  readonly editableTriggers = signal<EditableTriggerRow[]>([]);

  readonly creatingServiceOpen = signal<boolean>(false);
  readonly newServiceName = signal<string>('');
  readonly newServicePrice = signal<number>(0);
  readonly newServiceCategoryId = signal<string>('');
  readonly isCreatingService = signal<boolean>(false);
  readonly inlineServiceConfirmation = signal<string | null>(null);

  readonly weekDays = [
    { code: 'MON', label: 'Lun' },
    { code: 'TUE', label: 'Mar' },
    { code: 'WED', label: 'Mié' },
    { code: 'THU', label: 'Jue' },
    { code: 'FRI', label: 'Vie' },
    { code: 'SAT', label: 'Sáb' },
    { code: 'SUN', label: 'Dom' },
  ] as const;

  readonly availableBranches = computed(() => {
    const fn = (this.branchContextService as unknown as { branches?: () => { id: string; name: string }[] }).branches;
    return typeof fn === 'function' ? (fn() ?? []) : [];
  });

  readonly selectableCatalogItems = computed<{ id: string; kind: CatalogItemKind; label: string; code?: string }[]>(() => {
    const dishOptions = this.dishes().map((d) => ({
      id: d.dishId,
      kind: 'DISH' as CatalogItemKind,
      label: `${d.name}${d.itemType === 'SERVICE' ? ' [Servicio]' : ' [Producto]'}`,
      code: d.code,
    }));
    const comboOptions = this.combos().map((c) => ({
      id: c.id,
      kind: 'COMBO' as CatalogItemKind,
      label: `${c.name} [Combo]`,
      code: c.code,
    }));
    return [...dishOptions, ...comboOptions];
  });

  readonly catalogSelectOptions = computed<SearchableSelectOption[]>(() =>
    this.selectableCatalogItems().map((item) => ({
      value: item.id,
      label: item.label,
      code: item.code,
      sublabel: item.kind === 'COMBO' ? 'Combo / Pack' : 'Ítem de catálogo',
    }))
  );

  readonly filteredPlans = computed<SubscriptionPlanDto[]>(() => {
    const q = this.planSearch().trim().toLowerCase();
    const status = this.planStatusFilter();
    return this.plans().filter((p) => {
      if (status === 'ACTIVE' && !p.isActive) return false;
      if (status === 'INACTIVE' && p.isActive) return false;
      if (!q) return true;
      return `${p.name} ${p.description ?? ''}`.toLowerCase().includes(q);
    });
  });

  readonly paginatedPlans = computed<SubscriptionPlanDto[]>(() => {
    const start = this.plansPage() * this.plansPageSize();
    return this.filteredPlans().slice(start, start + this.plansPageSize());
  });

  readonly planStep1Summary = computed<string>(() => {
    const title = this.name().trim() || 'Sin nombre';
    const modeLabel =
      this.planMode() === 'DURATION' ? `${this.durationDays()} días` : `${this.totalSessions()} sesiones`;
    return `${title} · ${modeLabel}`;
  });

  readonly planStep2Summary = computed<string>(() => {
    const scope = this.scopeLabel(this.branchScope());
    const freeze = this.allowFreeze() ? `Freeze ${this.maxFreezeDays()}d` : 'Sin freeze';
    const schedule =
      this.allowedTimeFrom() && this.allowedTimeTo()
        ? `${this.allowedTimeFrom()}–${this.allowedTimeTo()}`
        : 'Horario libre';
    return `${scope} · ${freeze} · ${schedule}`;
  });

  readonly planStep3Summary = computed<string>(() => {
    const count = this.editableTriggers().length;
    return count === 0 ? 'Sin reglas automáticas' : `${count} regla(s) configurada(s)`;
  });

  ngOnInit(): void {
    this.loadPlans();
    const branchId = this.branchContextService.activeBranchId() || undefined;
    this.catalogService.getDishes(branchId, false).subscribe({
      next: (list) => this.dishes.set(list ?? []),
    });
    this.catalogService.getCombos(branchId).subscribe({
      next: (list) => this.combos.set(list ?? []),
    });
    if (typeof this.catalogService.getCategories === 'function') {
      this.catalogService.getCategories().subscribe({
        next: (cats) => {
          const list = cats ?? [];
          this.categories.set(list);
          if (!this.newServiceCategoryId() && list.length > 0) {
            this.newServiceCategoryId.set(list[0].id);
          }
        },
      });
    }
  }

  loadPlans(): void {
    this.isLoading.set(true);
    this.subscriptionService.listPlans(false).subscribe({
      next: (list) => {
        this.plans.set(list ?? []);
        this.isLoading.set(false);
      },
      error: () => this.isLoading.set(false),
    });
  }

  onPlanSearchChange(q: string): void {
    this.planSearch.set(q);
    this.plansPage.set(0);
  }

  onPlanStatusFilterChange(status: 'ALL' | 'ACTIVE' | 'INACTIVE'): void {
    this.planStatusFilter.set(status);
    this.plansPage.set(0);
  }

  disciplinesSummary(): string {
    const count = this.disciplinesEditor()?.items().length ?? 0;
    return count === 0 ? 'Sin disciplinas' : `${count} disciplina${count === 1 ? '' : 's'}`;
  }

  openCreateDrawer(): void {
    const activeBranchId = this.branchContextService.activeBranchId();
    this.selectedPlan.set(null);
    this.activePlanStep.set(1);
    this.name.set('');
    this.description.set('');
    this.planMode.set('DURATION');
    this.durationDays.set(30);
    this.totalSessions.set(10);
    this.branchScope.set('SINGLE_BRANCH');
    this.allowedBranchIds.set(activeBranchId ? [activeBranchId] : []);
    this.allowedDays.set([]);
    this.allowedTimeFrom.set('');
    this.allowedTimeTo.set('');
    this.maxCheckinsPerDay.set(null);
    this.selectionPriority.set(100);
    this.allowFreeze.set(true);
    this.maxFreezeDays.set(15);
    this.editableTriggers.set([]);
    this.creatingServiceOpen.set(false);
    this.inlineServiceConfirmation.set(null);
    this.isDirty.set(false);
    this.drawerOpen.set(true);
  }

  openEditDrawer(plan: SubscriptionPlanDto): void {
    if (this.drawerOpen() && this.isDirty()) {
      return;
    }
    this.selectedPlan.set(plan);
    this.activePlanStep.set(1);
    this.name.set(plan.name);
    this.description.set(plan.description ?? '');
    this.planMode.set(plan.planMode);
    this.durationDays.set(plan.durationDays ?? 30);
    this.totalSessions.set(plan.totalSessions ?? 10);
    this.branchScope.set(plan.branchScope);
    this.allowedBranchIds.set([...(plan.allowedBranchIds ?? [])]);
    this.allowedDays.set(
      plan.allowedDaysMask
        ? plan.allowedDaysMask.split(',').map((d) => d.trim().toUpperCase()).filter(Boolean)
        : []
    );
    this.allowedTimeFrom.set(plan.allowedTimeFrom ? plan.allowedTimeFrom.slice(0, 5) : '');
    this.allowedTimeTo.set(plan.allowedTimeTo ? plan.allowedTimeTo.slice(0, 5) : '');
    this.maxCheckinsPerDay.set(plan.maxCheckinsPerDay ?? null);
    this.selectionPriority.set(plan.selectionPriority);
    this.allowFreeze.set(plan.allowFreeze);
    this.maxFreezeDays.set(plan.maxFreezeDays);
    this.editableTriggers.set(
      (plan.triggers ?? []).map((t) => ({
        triggerSource: t.triggerSource,
        catalogItemId: t.catalogItemId ?? '',
        catalogItemKind: t.catalogItemKind ?? 'DISH',
        quantityMultiplier: t.quantityMultiplier || 1,
        isActive: t.isActive,
      }))
    );
    this.creatingServiceOpen.set(false);
    this.isDirty.set(false);
    this.drawerOpen.set(true);
  }

  toggleAllowedBranch(branchId: string, checked: boolean): void {
    this.allowedBranchIds.update((list) =>
      checked ? (list.includes(branchId) ? list : [...list, branchId]) : list.filter((id) => id !== branchId)
    );
    this.isDirty.set(true);
  }

  toggleAllowedDay(dayCode: string, checked: boolean): void {
    this.allowedDays.update((list) =>
      checked ? (list.includes(dayCode) ? list : [...list, dayCode]) : list.filter((d) => d !== dayCode)
    );
    this.isDirty.set(true);
  }

  openInlineServiceForm(): void {
    this.activePlanStep.set(3);
    this.newServiceName.set(this.name().trim() || 'Servicio de Membresía');
    if (!this.newServiceCategoryId() && this.categories().length > 0) {
      this.newServiceCategoryId.set(this.categories()[0].id);
    }
    this.inlineServiceConfirmation.set(null);
    this.creatingServiceOpen.set(true);
  }

  createInlineService(): void {
    const cleanName = this.newServiceName().trim();
    const categoryId = this.newServiceCategoryId();
    if (!cleanName || !categoryId || this.isCreatingService()) {
      return;
    }
    this.isCreatingService.set(true);
    const activeBranchId = this.branchContextService.activeBranchId() || null;

    const persistWithCode = (code: string) => {
      this.catalogService
        .createDish({
          categoryId,
          branchId: activeBranchId,
          code,
          name: cleanName,
          salePrice: Math.max(0, Number(this.newServicePrice() || 0)),
          isActive: true,
          itemType: 'SERVICE',
          inventoryStrategy: 'COMMERCIAL_NO_INVENTORY',
        })
        .subscribe({
          next: (created) => {
            const addedPrice: DishPriceDto = {
              dishId: created.id,
              code: created.code,
              name: created.name,
              description: created.description ?? null,
              categoryId: created.categoryId,
              categoryName: this.categories().find((c) => c.id === created.categoryId)?.name || 'Servicios',
              basePrice: created.salePrice,
              effectivePrice: created.salePrice,
              hasOverride: false,
              isAvailable: true,
              branchId: activeBranchId,
              itemType: created.itemType ?? 'SERVICE',
            };
            this.dishes.update((list) => [addedPrice, ...list]);
            this.editableTriggers.update((rows) => [
              ...rows,
              {
                triggerSource: 'CATALOG_ITEM',
                catalogItemId: created.id,
                catalogItemKind: 'DISH',
                quantityMultiplier: 1,
                isActive: true,
              },
            ]);
            this.isCreatingService.set(false);
            this.creatingServiceOpen.set(false);
            this.inlineServiceConfirmation.set(
              `Servicio "${created.name}" creado en Catálogo y seleccionado abajo. Revisa la configuración y pulsa Guardar/Crear Plan.`
            );
            this.isDirty.set(true);
            this.notificationService?.show('success', `Servicio "${created.name}" creado y asociado al plan.`);
          },
          error: () => {
            this.isCreatingService.set(false);
          },
        });
    };

    if (typeof this.catalogService.suggestNextDishCode === 'function') {
      this.catalogService.suggestNextDishCode(categoryId).subscribe({
        next: (res) => persistWithCode(res?.nextCode || `SRV-${Date.now().toString().slice(-4)}`),
        error: () => persistWithCode(`SRV-${Date.now().toString().slice(-4)}`),
      });
    } else {
      persistWithCode(`SRV-${Date.now().toString().slice(-4)}`);
    }
  }

  addTriggerRow(): void {
    this.activePlanStep.set(3);
    this.editableTriggers.update((rows) => [
      ...rows,
      {
        triggerSource: 'CATALOG_ITEM',
        catalogItemId: '',
        catalogItemKind: 'DISH',
        quantityMultiplier: 1,
        isActive: true,
      },
    ]);
    this.isDirty.set(true);
  }

  updateTriggerRow(index: number, patch: Partial<EditableTriggerRow>): void {
    this.editableTriggers.update((rows) =>
      rows.map((row, idx) => (idx === index ? { ...row, ...patch } : row))
    );
    this.isDirty.set(true);
  }

  onTriggerCatalogItemChange(index: number, itemId: string): void {
    const match = this.selectableCatalogItems().find((opt) => opt.id === itemId);
    this.updateTriggerRow(index, {
      catalogItemId: itemId,
      catalogItemKind: match?.kind ?? 'DISH',
    });
  }

  removeTriggerRow(index: number): void {
    this.editableTriggers.update((rows) => rows.filter((_, idx) => idx !== index));
    this.isDirty.set(true);
  }

  /**
   * @param choice qué hacer con un plan existente cuyas disciplinas cambiaron; sin él, se pregunta.
   */
  savePlan(choice?: 'same' | PlanCloneRequest): void {
    if (!this.name().trim() || this.isSaving()) {
      return;
    }
    if (this.disciplinesEditor()?.error()) {
      this.activePlanStep.set(4);
      return;
    }
    if (!choice && this.selectedPlan() && this.disciplinesEditor()?.hasChanges()) {
      this.planChangeOpen.set(true);
      return;
    }
    this.planChangeOpen.set(false);
    this.isSaving.set(true);
    const activeBranchId = this.branchContextService.activeBranchId() || null;

    const canonicalDays = this.weekDays
      .map((d) => d.code)
      .filter((code) => this.allowedDays().includes(code));

    const payload: CreateSubscriptionPlanRequest = {
      name: this.name().trim(),
      description: this.description().trim() || null,
      planMode: this.planMode(),
      durationDays: this.durationDays(),
      totalSessions: this.planMode() === 'SESSION_PACK' ? this.totalSessions() : null,
      branchScope: this.branchScope(),
      defaultBranchId: activeBranchId,
      allowedBranchIds:
        this.branchScope() === 'SELECTED_BRANCHES'
          ? this.allowedBranchIds()
          : activeBranchId
            ? [activeBranchId]
            : [],
      allowedDaysMask: canonicalDays.length > 0 ? canonicalDays.join(',') : null,
      allowedTimeFrom: this.allowedTimeFrom() ? this.allowedTimeFrom() : null,
      allowedTimeTo: this.allowedTimeTo() ? this.allowedTimeTo() : null,
      maxCheckinsPerDay: this.maxCheckinsPerDay() ? Math.max(1, Number(this.maxCheckinsPerDay())) : null,
      allowFreeze: this.allowFreeze(),
      maxFreezeDays: this.allowFreeze() ? this.maxFreezeDays() : 0,
      selectionPriority: this.selectionPriority(),
    };

    const existing = this.selectedPlan();
    const editor = this.disciplinesEditor();
    if (existing && editor && choice && choice !== 'same') {
      this.clonePlan(existing, editor, { ...payload, name: choice.name }, choice.deactivateOriginal);
      return;
    }
    const save$ = existing
      ? this.subscriptionService.updatePlan(existing.id, payload)
      : this.subscriptionService.createPlan(payload);
    // Si el plan pasa a varias sucursales, primero quedan sus disciplinas comunes: así el cambio de alcance es válido.
    const disciplinesFirst$ =
      existing && editor && payload.branchScope !== 'SINGLE_BRANCH' ? editor.save(existing.id) : of(null);
    let savedPlanId: string | null = null;

    disciplinesFirst$
      .pipe(
        switchMap(() => save$),
        switchMap((savedPlan) => {
          savedPlanId = savedPlan.id;
          return this.subscriptionService.replaceTriggers(savedPlan.id, { triggers: this.triggersToSave() });
        }),
        switchMap((finalPlan) => (editor ? editor.save(finalPlan.id).pipe(map(() => finalPlan)) : of(finalPlan)))
      )
      .subscribe({
        next: (finalPlan) => {
          this.isSaving.set(false);
          this.isDirty.set(false);
          this.selectedPlan.set(finalPlan);
          this.loadPlans();
          this.notificationService?.show('success', 'Plan y disparadores guardados correctamente.');
        },
        error: () => {
          this.isSaving.set(false);
          // El plan ya existe: seguir sobre él evita crearlo dos veces al reintentar.
          if (!existing && savedPlanId) {
            this.drawerOpen.set(false);
            this.loadPlans();
          }
        },
      });
  }

  private triggersToSave() {
    return this.editableTriggers()
      .filter((t) => t.triggerSource === 'CUSTOMER_ONBOARDING' || !!t.catalogItemId)
      .map((t) => ({
        triggerSource: t.triggerSource,
        catalogItemId: t.triggerSource === 'CATALOG_ITEM' ? t.catalogItemId : null,
        catalogItemKind: t.triggerSource === 'CATALOG_ITEM' ? t.catalogItemKind : null,
        quantityMultiplier: t.quantityMultiplier,
        isActive: t.isActive,
      }));
  }

  /**
   * Crea el plan nuevo y deja el original como estaba. Las reglas de venta solo pasan al nuevo si el
   * original se desactiva (antes de copiarlas), para que una venta nunca active los dos.
   */
  private clonePlan(
    original: SubscriptionPlanDto,
    editor: PlanDisciplinesEditorComponent,
    payload: CreateSubscriptionPlanRequest,
    deactivateOriginal: boolean
  ): void {
    const triggers = deactivateOriginal ? this.triggersToSave() : [];
    let created: SubscriptionPlanDto | null = null;
    this.subscriptionService
      .createPlan(payload)
      .pipe(
        switchMap((plan) => {
          created = plan;
          return editor.save(plan.id);
        }),
        switchMap(() =>
          deactivateOriginal ? this.subscriptionService.togglePlanStatus(original.id, false) : of(null)
        ),
        switchMap(() => this.subscriptionService.replaceTriggers(created!.id, { triggers }))
      )
      .subscribe({
        next: (plan) => {
          this.isSaving.set(false);
          this.isDirty.set(false);
          this.openEditDrawer(plan);
          this.loadPlans();
          this.notificationService?.show('success', `Plan «${plan.name}» creado.`);
        },
        error: () => {
          this.isSaving.set(false);
          if (created) {
            this.drawerOpen.set(false);
            this.loadPlans();
            this.notificationService?.show(
              'warning',
              `El plan «${created.name}» se creó, pero quedó incompleto. Revísalo antes de usarlo.`
            );
          }
        },
      });
  }

  togglePlanStatus(plan: SubscriptionPlanDto): void {
    if (plan.isActive) {
      this.openPlanLifecycle(plan, 'DISABLE');
      return;
    }
    this.subscriptionService.togglePlanStatus(plan.id, true).subscribe({
      next: () => {
        this.loadPlans();
        this.notificationService?.show('success', 'Plan activado.');
      },
    });
  }

  openPlanLifecycle(plan: SubscriptionPlanDto, action: LifecycleAction): void {
    this.pendingLifecyclePlan.set(plan);
    this.lifecycleImpact.set(null);
    this.lifecycleModalOpen.set(true);
    this.isLoadingLifecycleImpact.set(true);
    this.subscriptionService.getPlanLifecycleImpact(plan.id, action).subscribe({
      next: (impact) => {
        this.lifecycleImpact.set(impact);
        this.isLoadingLifecycleImpact.set(false);
      },
      error: () => {
        this.isLoadingLifecycleImpact.set(false);
        this.closePlanLifecycle();
        this.notificationService?.show('error', 'No se pudo evaluar el impacto del plan.');
      },
    });
  }

  switchArchiveToPause(): void {
    const plan = this.pendingLifecyclePlan();
    if (!plan) return;
    this.openPlanLifecycle(plan, 'DISABLE');
  }

  confirmPlanLifecycle(execution: LifecycleExecutionRequest): void {
    const plan = this.pendingLifecyclePlan();
    const impact = this.lifecycleImpact();
    if (!plan || !impact) return;
    this.isSubmittingLifecycle.set(true);
    const req$: Observable<unknown> =
      impact.action === 'DELETE'
        ? this.subscriptionService.deletePlan(plan.id, execution)
        : this.subscriptionService.togglePlanStatus(plan.id, false, execution);

    req$.subscribe({
      next: () => {
        this.isSubmittingLifecycle.set(false);
        this.closePlanLifecycle();
        this.loadPlans();
        this.notificationService?.show(
          'success',
          impact.action === 'DELETE'
            ? `Plan "${plan.name}" enviado a Papelera.`
            : `Plan "${plan.name}" pausado.`
        );
      },
      error: () => {
        this.isSubmittingLifecycle.set(false);
      },
    });
  }

  closePlanLifecycle(): void {
    this.lifecycleModalOpen.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecyclePlan.set(null);
    this.isLoadingLifecycleImpact.set(false);
    this.isSubmittingLifecycle.set(false);
  }

  scopeLabel(scope: BranchScope): string {
    switch (scope) {
      case 'ALL_BRANCHES':
        return 'Todas las sedes';
      case 'SELECTED_BRANCHES':
        return 'Multisede';
      default:
        return 'Sede única';
    }
  }
}

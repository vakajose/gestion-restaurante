import { Component, OnInit, computed, effect, inject, input, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PosService } from '../../../core/services/pos.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { AuthService } from '../../../core/services/auth.service';
import { CatalogService } from '../../../core/services/catalog.service';
import { DishPriceDto } from '../../../core/models/catalog.models';
import { LifecycleAction, LifecycleImpactDto } from '../../../core/models/lifecycle.models';
import {
  PricingRuleConditions,
  PricingRuleDiscountType,
  PricingRuleDto,
  PricingRuleTargetScope,
  PricingRuleType,
} from '../../../core/models/pos.models';
import {
  BadgeComponent,
  ButtonComponent,
  LifecycleImpactModalComponent,
} from '../../../shared/components/ui';

@Component({
  selector: 'app-pricing-rules-panel',
  standalone: true,
  imports: [CommonModule, FormsModule, BadgeComponent, ButtonComponent, LifecycleImpactModalComponent],
  template: `
    <div class="space-y-5 tecton-tab-enter" data-testid="pricing-rules-panel">
      <div class="card">
        <div class="card-body p-5 sm:p-6 space-y-5">
          <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-border dark:border-darkborder pb-4">
            <div>
              <h2 class="text-base font-bold text-link dark:text-white flex items-center gap-2">
                <span>⚡</span> Reglas de Precios y Descuentos Automáticos
              </h2>
              <p class="text-xs text-bodytext dark:text-darklink mt-1">
                Configura descuentos por combinación de productos/servicios, volumen por cantidad o monto mínimo de pedido. El Punto de Venta los evaluará en tiempo real.
              </p>
            </div>
            <div class="flex items-center gap-2.5 flex-wrap">
              <app-badge color="info" size="sm">
                {{ activeRulesCount() }} activas de {{ rules().length }}
              </app-badge>
              @if (canManageRules() && !isFormOpen()) {
                <app-button
                  variant="primary"
                  size="sm"
                  data-testid="create-pricing-rule-btn"
                  (btnClick)="openCreateForm()"
                >
                  ＋ Nueva Regla
                </app-button>
              }
            </div>
          </div>

          @if (isFormOpen()) {
            <div
              class="p-4 sm:p-5 rounded-xl border border-primary/25 bg-lightprimary/20 dark:bg-darkborder/20 space-y-4 tecton-expandable is-open"
              data-testid="pricing-rule-form"
            >
              <div class="flex items-center justify-between">
                <h3 class="text-sm font-bold text-link dark:text-white">
                  {{ editingRuleId() ? 'Editar Regla de Precio' : 'Nueva Regla de Precio' }}
                </h3>
                <button
                  type="button"
                  (click)="cancelForm()"
                  class="text-xs font-semibold text-bodytext hover:text-link dark:text-darklink dark:hover:text-white cursor-pointer"
                >
                  ✕ Cerrar
                </button>
              </div>

              @if (formError()) {
                <div class="p-3 rounded-lg bg-lighterror text-error text-xs font-medium border border-error/20">
                  {{ formError() }}
                </div>
              }

              <div class="grid grid-cols-1 md:grid-cols-2 gap-3.5">
                <div>
                  <label for="pricingRuleNameInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Nombre de la Regla *
                  </label>
                  <input
                    id="pricingRuleNameInput"
                    type="text"
                    data-testid="rule-name-input"
                    [ngModel]="ruleName()"
                    (ngModelChange)="ruleName.set($event)"
                    placeholder="Ej. Happy Hour 10% o Combo Café + Pastel"
                    class="form-control text-sm"
                  />
                </div>
                <div>
                  <label for="pricingRuleDescInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Descripción Operativa
                  </label>
                  <input
                    id="pricingRuleDescInput"
                    type="text"
                    data-testid="rule-description-input"
                    [ngModel]="ruleDescription()"
                    (ngModelChange)="ruleDescription.set($event)"
                    placeholder="Detalle visible para administradores y cajeros"
                    class="form-control text-sm"
                  />
                </div>
              </div>

              <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
                <div>
                  <label for="pricingRuleTypeSelect" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Tipo de Condición
                  </label>
                  <select
                    id="pricingRuleTypeSelect"
                    data-testid="rule-type-select"
                    [ngModel]="ruleType()"
                    (ngModelChange)="onRuleTypeChange($event)"
                    class="form-control text-sm cursor-pointer"
                  >
                    <option value="ORDER_SUBTOTAL_THRESHOLD">Por Monto Mínimo de Pedido</option>
                    <option value="QUANTITY_THRESHOLD">Por Cantidad Mínima de Ítems</option>
                    <option value="PRODUCT_COMBINATION">Por Combinación de Productos / Servicios</option>
                  </select>
                </div>

                <div>
                  <label for="pricingRuleDiscountTypeSelect" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Tipo de Beneficio
                  </label>
                  <select
                    id="pricingRuleDiscountTypeSelect"
                    data-testid="rule-discount-type-select"
                    [ngModel]="discountType()"
                    (ngModelChange)="discountType.set($event)"
                    class="form-control text-sm cursor-pointer"
                  >
                    <option value="PERCENTAGE">Porcentaje (%)</option>
                    <option value="FIXED">Monto Fijo (Bs.)</option>
                    <option value="SPECIAL_PRICE">Precio Especial Total (Bs.)</option>
                  </select>
                </div>

                <div>
                  <label for="pricingRuleDiscountValueInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Valor ({{ discountType() === 'PERCENTAGE' ? '%' : 'Bs.' }}) *
                  </label>
                  <input
                    id="pricingRuleDiscountValueInput"
                    type="number"
                    min="0"
                    step="0.01"
                    data-testid="rule-discount-value-input"
                    [ngModel]="discountValue()"
                    (ngModelChange)="discountValue.set(+$event || 0)"
                    class="form-control text-sm"
                  />
                </div>

                <div>
                  <label for="pricingRuleScopeSelect" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Alcance de Descuento
                  </label>
                  <select
                    id="pricingRuleScopeSelect"
                    data-testid="rule-target-scope-select"
                    [ngModel]="targetScope()"
                    (ngModelChange)="targetScope.set($event)"
                    class="form-control text-sm cursor-pointer"
                  >
                    <option value="ORDER">Todo el Pedido</option>
                    <option value="MATCHED_ITEMS">Solo Ítems Coincidentes</option>
                  </select>
                </div>
              </div>

              @if (ruleType() === 'ORDER_SUBTOTAL_THRESHOLD') {
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                  <div>
                    <label for="pricingRuleMinSubtotalInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                      Subtotal Mínimo (Bs.)
                    </label>
                    <input
                      id="pricingRuleMinSubtotalInput"
                      type="number"
                      min="0"
                      step="1"
                      data-testid="rule-min-subtotal-input"
                      [ngModel]="minSubtotal()"
                      (ngModelChange)="minSubtotal.set(+$event || 0)"
                      class="form-control text-sm"
                    />
                  </div>
                </div>
              } @else if (ruleType() === 'QUANTITY_THRESHOLD') {
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                  <div>
                    <label for="pricingRuleMinQuantityInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                      Cantidad Mínima de Unidades
                    </label>
                    <input
                      id="pricingRuleMinQuantityInput"
                      type="number"
                      min="1"
                      step="1"
                      data-testid="rule-min-quantity-input"
                      [ngModel]="minQuantity()"
                      (ngModelChange)="minQuantity.set(+$event || 1)"
                      class="form-control text-sm"
                    />
                  </div>
                </div>
              }

              @if (ruleType() === 'PRODUCT_COMBINATION' || ruleType() === 'QUANTITY_THRESHOLD') {
                <div class="space-y-2">
                  <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <label for="pricingRuleDishFilterInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink">
                      {{
                        ruleType() === 'PRODUCT_COMBINATION'
                          ? 'Productos / Servicios Requeridos en la Combinación (' + selectedDishIds().length + ' seleccionados)'
                          : 'Filtrar Productos / Servicios Específicos (opcional, vacío aplica a cualquiera)'
                      }}
                    </label>
                    <input
                      id="pricingRuleDishFilterInput"
                      type="text"
                      [ngModel]="dishFilter()"
                      (ngModelChange)="dishFilter.set($event)"
                      placeholder="Filtrar producto o servicio..."
                      class="form-control text-xs sm:w-56"
                    />
                  </div>
                  @if (filteredDishes().length === 0) {
                    <p class="text-xs text-bodytext/70 dark:text-darklink/70 italic">
                      No hay productos ni servicios cargados para seleccionar.
                    </p>
                  } @else {
                    <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2 max-h-44 overflow-y-auto p-2 rounded-lg border border-border dark:border-darkborder bg-white dark:bg-darkcard">
                      @for (dish of filteredDishes(); track dish.dishId) {
                        <label class="flex items-center gap-2 text-xs text-link dark:text-white p-1.5 rounded hover:bg-lightgray/60 dark:hover:bg-dark/40 cursor-pointer">
                          <input
                            type="checkbox"
                            [checked]="selectedDishIds().includes(dish.dishId)"
                            (change)="toggleDishSelection(dish.dishId)"
                            class="w-4 h-4 rounded text-primary"
                          />
                          <span class="truncate">{{ dish.name }}</span>
                          <span class="ml-auto text-[11px] font-mono text-bodytext/70">Bs {{ dish.effectivePrice | number: '1.2-2' }}</span>
                        </label>
                      }
                    </div>
                  }
                </div>
              }

              <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
                <div>
                  <label for="pricingRuleStartDateInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Fecha Inicio (Opcional)
                  </label>
                  <input
                    id="pricingRuleStartDateInput"
                    type="date"
                    [ngModel]="startDate()"
                    (ngModelChange)="startDate.set($event)"
                    class="form-control text-sm"
                  />
                </div>
                <div>
                  <label for="pricingRuleEndDateInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Fecha Fin (Opcional)
                  </label>
                  <input
                    id="pricingRuleEndDateInput"
                    type="date"
                    [ngModel]="endDate()"
                    (ngModelChange)="endDate.set($event)"
                    class="form-control text-sm"
                  />
                </div>
                <div>
                  <label for="pricingRuleStartTimeInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Hora Inicio (Opcional)
                  </label>
                  <input
                    id="pricingRuleStartTimeInput"
                    type="time"
                    [ngModel]="startTime()"
                    (ngModelChange)="startTime.set($event)"
                    class="form-control text-sm"
                  />
                </div>
                <div>
                  <label for="pricingRuleEndTimeInput" class="text-xs font-semibold uppercase tracking-wider text-link dark:text-darklink mb-1 block">
                    Hora Fin (Opcional)
                  </label>
                  <input
                    id="pricingRuleEndTimeInput"
                    type="time"
                    [ngModel]="endTime()"
                    (ngModelChange)="endTime.set($event)"
                    class="form-control text-sm"
                  />
                </div>
              </div>

              <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-2 border-t border-border/60 dark:border-darkborder">
                <label class="flex items-center gap-2 text-xs font-semibold text-link dark:text-white cursor-pointer">
                  <input
                    type="checkbox"
                    data-testid="rule-auto-apply-checkbox"
                    [ngModel]="autoApply()"
                    (ngModelChange)="autoApply.set($event)"
                    class="w-4 h-4 rounded text-primary"
                  />
                  <span>Aplicar automáticamente en POS al cumplirse la condición (sin confirmación del cajero)</span>
                </label>

                <div class="flex items-center gap-2 justify-end">
                  <app-button variant="neutral" size="sm" (btnClick)="cancelForm()">
                    Cancelar
                  </app-button>
                  <app-button
                    variant="primary"
                    size="sm"
                    data-testid="save-pricing-rule-btn"
                    [loading]="isSaving()"
                    [disabled]="isSaving() || !ruleName().trim() || discountValue() <= 0"
                    (btnClick)="saveRule()"
                  >
                    {{ editingRuleId() ? 'Guardar Cambios' : 'Guardar Regla' }}
                  </app-button>
                </div>
              </div>
            </div>
          }

          @if (isLoading()) {
            <div class="py-10 text-center text-sm text-bodytext dark:text-darklink">
              Cargando reglas de precios de la sucursal...
            </div>
          } @else if (rules().length === 0) {
            <div class="py-12 text-center text-bodytext dark:text-darklink border border-dashed border-border dark:border-darkborder rounded-xl">
              <span class="text-4xl block mb-2">🏷️</span>
              <p class="text-base font-semibold text-link dark:text-white">No hay reglas de precios configuradas</p>
              <p class="text-xs text-bodytext/75 dark:text-darklink/75 mt-1 mb-4">
                Crea reglas por monto mínimo, volumen o combinación de productos/servicios para agilizar promociones en caja.
              </p>
              @if (!isFormOpen() && canManageRules()) {
                <app-button
                  variant="soft-primary"
                  size="sm"
                  data-testid="empty-create-pricing-rule-btn"
                  (btnClick)="openCreateForm()"
                >
                  ＋ Crear Primera Regla
                </app-button>
              }
            </div>
          } @else {
            <div class="grid grid-cols-1 md:grid-cols-2 gap-3.5">
              @for (rule of rules(); track rule.id) {
                <div
                  class="p-4 rounded-xl border border-border dark:border-darkborder bg-white dark:bg-darkcard tecton-surface-hover flex flex-col justify-between gap-3"
                  [attr.data-testid]="'pricing-rule-row-' + rule.id"
                >
                  <div class="space-y-2">
                    <div class="flex items-start justify-between gap-2">
                      <div>
                        <h3 class="text-sm font-bold text-link dark:text-white">
                          {{ rule.name }}
                        </h3>
                        @if (rule.description) {
                          <p class="text-xs text-bodytext/80 dark:text-darklink/80 mt-0.5">
                            {{ rule.description }}
                          </p>
                        }
                      </div>
                      <app-badge [color]="rule.isActive ? 'success' : 'neutral'" size="sm" [dot]="true">
                        {{ rule.isActive ? 'Activa' : 'Inactiva' }}
                      </app-badge>
                    </div>

                    <div class="flex flex-wrap items-center gap-1.5">
                      <app-badge color="primary" size="sm">
                        {{ formatBenefit(rule) }}
                      </app-badge>
                      <app-badge color="info" size="sm">
                        {{ formatRuleType(rule.ruleType) }}
                      </app-badge>
                      <app-badge [color]="rule.autoApply ? 'success' : 'warning'" size="sm">
                        {{ rule.autoApply ? 'Automática' : 'Confirmación en POS' }}
                      </app-badge>
                    </div>

                    <p class="text-xs text-bodytext dark:text-darklink">
                      {{ describeConditions(rule) }}
                    </p>

                    @if (rule.startDate || rule.endDate || rule.startTime || rule.endTime) {
                      <p class="text-[11px] text-bodytext/75 dark:text-darklink/75 font-mono">
                        Vigencia:
                        {{ rule.startDate || '∞' }} → {{ rule.endDate || '∞' }}
                        @if (rule.startTime || rule.endTime) {
                          · {{ rule.startTime || '00:00' }}–{{ rule.endTime || '23:59' }}
                        }
                      </p>
                    }
                  </div>

                  @if (canManageRules()) {
                    <div class="flex items-center justify-end gap-2 pt-2 border-t border-border/60 dark:border-darkborder">
                      <button
                        type="button"
                        [attr.data-testid]="'toggle-rule-btn-' + rule.id"
                        (click)="toggleRule(rule)"
                        class="btn-light-primary px-2.5 py-1 text-xs cursor-pointer"
                      >
                        {{ rule.isActive ? 'Pausar' : 'Activar' }}
                      </button>
                      <button
                        type="button"
                        [attr.data-testid]="'edit-rule-btn-' + rule.id"
                        (click)="openEditForm(rule)"
                        class="btn-light-primary px-2.5 py-1 text-xs cursor-pointer"
                      >
                        ✏️ Editar
                      </button>
                      @if (canDeletePricing()) {
                        <button
                          type="button"
                          [attr.data-testid]="'delete-rule-btn-' + rule.id"
                          (click)="deleteRule(rule)"
                          class="px-2.5 py-1 text-xs rounded border border-error/30 text-error hover:bg-error/10 cursor-pointer"
                          title="Archivar regla"
                        >
                          🗑️
                        </button>
                      }
                    </div>
                  }
                </div>
              }
            </div>
          }
        </div>
      </div>

      <app-lifecycle-impact-modal
        [isOpen]="lifecycleModalOpen()"
        [impact]="lifecycleImpact()"
        [isLoadingImpact]="isLoadingLifecycleImpact()"
        [isSubmitting]="isSubmittingLifecycle()"
        (confirmExecution)="confirmRuleLifecycle()"
        (cancelModal)="closeRuleLifecycle()"
      ></app-lifecycle-impact-modal>
    </div>
  `,
})
export class PricingRulesPanelComponent implements OnInit {
  private readonly posService = inject(PosService);
  private readonly catalogService = inject(CatalogService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly authService = inject(AuthService);
  private readonly notificationService = inject(NotificationService);

  readonly dishes = input<DishPriceDto[]>([]);

  readonly canDeletePricing = computed<boolean>(() => {
    const user = this.authService.currentUser();
    if (!user) return true;
    return typeof this.authService.hasPermission === 'function'
      ? this.authService.hasPermission('pricing:delete')
      : true;
  });

  readonly lifecycleModalOpen = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly isSubmittingLifecycle = signal<boolean>(false);
  readonly pendingLifecycleRule = signal<PricingRuleDto | null>(null);

  readonly rules = computed(() =>
    typeof this.posService.pricingRules === 'function' ? this.posService.pricingRules() : []
  );
  readonly activeRulesCount = computed(() => this.rules().filter((r) => r.isActive).length);

  private readonly loadedDishes = signal<DishPriceDto[]>([]);
  readonly availableDishes = computed(() =>
    this.dishes().length > 0 ? this.dishes() : this.loadedDishes()
  );

  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly isFormOpen = signal<boolean>(false);
  readonly editingRuleId = signal<string | null>(null);
  readonly formError = signal<string | null>(null);

  // Form fields
  readonly ruleName = signal<string>('');
  readonly ruleDescription = signal<string>('');
  readonly ruleType = signal<PricingRuleType>('ORDER_SUBTOTAL_THRESHOLD');
  readonly discountType = signal<PricingRuleDiscountType>('PERCENTAGE');
  readonly discountValue = signal<number>(10);
  readonly targetScope = signal<PricingRuleTargetScope>('ORDER');
  readonly autoApply = signal<boolean>(false);
  readonly minSubtotal = signal<number>(100);
  readonly minQuantity = signal<number>(2);
  readonly selectedDishIds = signal<string[]>([]);
  readonly dishFilter = signal<string>('');
  readonly startDate = signal<string>('');
  readonly endDate = signal<string>('');
  readonly startTime = signal<string>('');
  readonly endTime = signal<string>('');

  readonly filteredDishes = computed(() => {
    const q = this.dishFilter().trim().toLowerCase();
    const list = this.availableDishes();
    if (!q) return list;
    return list.filter(
      (d) => d.name.toLowerCase().includes(q) || d.code.toLowerCase().includes(q)
    );
  });

  readonly canManageRules = computed(() => {
    const user = this.authService.currentUser?.();
    if (!user) return false;
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') return true;
    return typeof this.authService.hasPrivilege === 'function'
      ? this.authService.hasPrivilege(['catalog:write', 'settings:write', 'pos:price_override'])
      : true;
  });

  private lastLoadedBranchId: string | null | undefined = undefined;

  constructor() {
    effect(() => {
      const branchId = this.branchContextService.activeBranchId?.() ?? null;
      if (this.lastLoadedBranchId !== undefined && this.lastLoadedBranchId !== branchId) {
        this.loadRules(branchId);
      }
      this.lastLoadedBranchId = branchId;
    });
  }

  ngOnInit(): void {
    const branchId = this.branchContextService.activeBranchId?.() ?? undefined;
    this.lastLoadedBranchId = branchId ?? null;
    this.loadRules(branchId);
    if (this.dishes().length === 0 && typeof this.catalogService.getDishes === 'function') {
      this.catalogService.getDishes(branchId).subscribe({
        next: (dishes) => this.loadedDishes.set(dishes || []),
        error: () => this.loadedDishes.set([]),
      });
    }
  }

  async loadRules(branchId?: string | null): Promise<void> {
    if (typeof this.posService.loadPricingRules !== 'function') return;
    this.isLoading.set(true);
    try {
      await this.posService.loadPricingRules(branchId ?? undefined);
    } finally {
      this.isLoading.set(false);
    }
  }

  openCreateForm(): void {
    this.editingRuleId.set(null);
    this.formError.set(null);
    this.ruleName.set('');
    this.ruleDescription.set('');
    this.ruleType.set('ORDER_SUBTOTAL_THRESHOLD');
    this.discountType.set('PERCENTAGE');
    this.discountValue.set(10);
    this.targetScope.set('ORDER');
    this.autoApply.set(false);
    this.minSubtotal.set(100);
    this.minQuantity.set(2);
    this.selectedDishIds.set([]);
    this.dishFilter.set('');
    this.startDate.set('');
    this.endDate.set('');
    this.startTime.set('');
    this.endTime.set('');
    this.isFormOpen.set(true);
  }

  openEditForm(rule: PricingRuleDto): void {
    this.editingRuleId.set(rule.id);
    this.formError.set(null);
    this.ruleName.set(rule.name);
    this.ruleDescription.set(rule.description ?? '');
    this.ruleType.set((rule.ruleType as PricingRuleType) || 'ORDER_SUBTOTAL_THRESHOLD');
    this.discountType.set((rule.discountType as PricingRuleDiscountType) || 'PERCENTAGE');
    this.discountValue.set(rule.discountValue ?? 0);
    this.targetScope.set((rule.targetScope as PricingRuleTargetScope) || 'ORDER');
    this.autoApply.set(!!rule.autoApply);
    this.startDate.set(rule.startDate ?? '');
    this.endDate.set(rule.endDate ?? '');
    this.startTime.set(rule.startTime ?? '');
    this.endTime.set(rule.endTime ?? '');
    this.dishFilter.set('');

    const parsed = this.parseConditions(rule.conditionsJson);
    this.minSubtotal.set(parsed.minSubtotal ?? 100);
    this.minQuantity.set(parsed.minQuantity ?? 2);
    this.selectedDishIds.set(parsed.productIds ? [...parsed.productIds] : []);
    this.isFormOpen.set(true);
  }

  cancelForm(): void {
    this.isFormOpen.set(false);
    this.editingRuleId.set(null);
    this.formError.set(null);
  }

  onRuleTypeChange(nextType: PricingRuleType): void {
    this.ruleType.set(nextType);
    this.formError.set(null);
  }

  toggleDishSelection(dishId: string): void {
    this.selectedDishIds.update((list) =>
      list.includes(dishId) ? list.filter((id) => id !== dishId) : [...list, dishId]
    );
  }

  saveRule(): void {
    const name = this.ruleName().trim();
    const val = Number(this.discountValue());
    if (!name) {
      this.formError.set('El nombre de la regla es obligatorio.');
      return;
    }
    if (!Number.isFinite(val) || val <= 0) {
      this.formError.set('El valor del beneficio debe ser mayor a 0.');
      return;
    }

    const rType = this.ruleType();
    if (rType === 'PRODUCT_COMBINATION' && this.selectedDishIds().length === 0) {
      this.formError.set('Selecciona al menos un producto o servicio para la regla de combinación.');
      return;
    }

    const conditions: PricingRuleConditions = {};
    if (rType === 'ORDER_SUBTOTAL_THRESHOLD') {
      conditions.minSubtotal = Math.max(0, Number(this.minSubtotal()) || 0);
    } else if (rType === 'QUANTITY_THRESHOLD') {
      conditions.minQuantity = Math.max(1, Number(this.minQuantity()) || 1);
      if (this.selectedDishIds().length > 0) {
        conditions.productIds = this.selectedDishIds();
      }
    } else if (rType === 'PRODUCT_COMBINATION') {
      conditions.productIds = this.selectedDishIds();
    }

    const branchId = this.branchContextService.activeBranchId?.() ?? undefined;
    const payload = {
      branchId: branchId ?? null,
      name,
      description: this.ruleDescription().trim() || null,
      ruleType: rType,
      conditionsJson: JSON.stringify(conditions),
      startDate: this.startDate() || null,
      endDate: this.endDate() || null,
      startTime: this.startTime() || null,
      endTime: this.endTime() || null,
      discountType: this.discountType(),
      discountValue: val,
      targetScope: this.targetScope(),
      autoApply: this.autoApply(),
      isActive: true,
    };

    this.isSaving.set(true);
    this.formError.set(null);
    const editId = this.editingRuleId();
    const request$ = editId
      ? this.posService.updatePricingRule(editId, payload)
      : this.posService.createPricingRule(payload);

    request$.subscribe({
      next: () => {
        this.isSaving.set(false);
        this.isFormOpen.set(false);
        this.editingRuleId.set(null);
        this.notificationService.success(
          editId ? `Regla "${name}" actualizada correctamente.` : `Regla "${name}" creada correctamente.`
        );
        this.loadRules(branchId);
      },
      error: (err) => {
        this.isSaving.set(false);
        const msg = err?.problemDetail?.detail || err?.error?.detail || 'No se pudo guardar la regla de precios.';
        this.formError.set(msg);
        this.notificationService.error(msg);
      },
    });
  }

  toggleRule(rule: PricingRuleDto): void {
    if (rule.isActive) {
      this.openRuleLifecycle(rule, 'DISABLE');
      return;
    }
    const branchId = this.branchContextService.activeBranchId?.() ?? undefined;
    this.posService.updatePricingRuleStatus(rule.id, true).subscribe({
      next: (updated) => {
        this.notificationService.success(`Regla "${updated.name}" activada.`);
        this.loadRules(branchId);
      },
      error: () => this.notificationService.error('No se pudo cambiar el estado de la regla.'),
    });
  }

  deleteRule(rule: PricingRuleDto): void {
    this.openRuleLifecycle(rule, 'DELETE');
  }

  openRuleLifecycle(rule: PricingRuleDto, action: LifecycleAction): void {
    this.pendingLifecycleRule.set(rule);
    this.lifecycleImpact.set(null);
    this.lifecycleModalOpen.set(true);
    this.isLoadingLifecycleImpact.set(true);
    this.posService.getPricingRuleLifecycleImpact(rule.id, action).subscribe({
      next: (impact) => {
        this.lifecycleImpact.set(impact);
        this.isLoadingLifecycleImpact.set(false);
      },
      error: () => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeRuleLifecycle();
        this.notificationService.error('No se pudo evaluar el impacto de la regla de precios.');
      },
    });
  }

  confirmRuleLifecycle(): void {
    const rule = this.pendingLifecycleRule();
    const impact = this.lifecycleImpact();
    if (!rule || !impact) return;
    const branchId = this.branchContextService.activeBranchId?.() ?? undefined;
    this.isSubmittingLifecycle.set(true);

    if (impact.action === 'DELETE') {
      this.posService.deletePricingRule(rule.id).subscribe({
        next: () => {
          this.isSubmittingLifecycle.set(false);
          this.closeRuleLifecycle();
          this.notificationService.success(`Regla "${rule.name}" enviada a Papelera.`);
          this.loadRules(branchId);
        },
        error: () => {
          this.isSubmittingLifecycle.set(false);
          this.notificationService.error('No se pudo archivar la regla de precios.');
        },
      });
      return;
    }

    this.posService.updatePricingRuleStatus(rule.id, false).subscribe({
      next: (updated) => {
        this.isSubmittingLifecycle.set(false);
        this.closeRuleLifecycle();
        this.notificationService.success(`Regla "${updated.name}" pausada.`);
        this.loadRules(branchId);
      },
      error: () => {
        this.isSubmittingLifecycle.set(false);
        this.notificationService.error('No se pudo pausar la regla de precios.');
      },
    });
  }

  closeRuleLifecycle(): void {
    this.lifecycleModalOpen.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleRule.set(null);
    this.isLoadingLifecycleImpact.set(false);
    this.isSubmittingLifecycle.set(false);
  }

  formatRuleType(ruleType: string): string {
    switch (ruleType) {
      case 'PRODUCT_COMBINATION':
        return 'Combinación de Ítems';
      case 'QUANTITY_THRESHOLD':
        return 'Volumen / Cantidad';
      case 'ORDER_SUBTOTAL_THRESHOLD':
        return 'Monto Mínimo';
      default:
        return ruleType;
    }
  }

  formatBenefit(rule: PricingRuleDto): string {
    if (rule.discountType === 'PERCENTAGE') {
      return `-${rule.discountValue}%`;
    }
    if (rule.discountType === 'SPECIAL_PRICE') {
      return `Precio especial Bs ${Number(rule.discountValue).toFixed(2)}`;
    }
    return `-Bs ${Number(rule.discountValue).toFixed(2)}`;
  }

  describeConditions(rule: PricingRuleDto): string {
    const parsed = this.parseConditions(rule.conditionsJson);
    if (rule.ruleType === 'ORDER_SUBTOTAL_THRESHOLD') {
      return `Aplica en pedidos desde Bs ${Number(parsed.minSubtotal ?? 0).toFixed(2)} (${rule.targetScope === 'MATCHED_ITEMS' ? 'solo ítems' : 'todo el pedido'}).`;
    }
    if (rule.ruleType === 'QUANTITY_THRESHOLD') {
      const count = parsed.productIds?.length ?? 0;
      const scope = count > 0 ? `en ${count} ítem(s) específico(s)` : 'en cualquier producto o servicio';
      return `Aplica desde ${parsed.minQuantity ?? 1} unidades ${scope}.`;
    }
    if (rule.ruleType === 'PRODUCT_COMBINATION') {
      const ids = parsed.productIds ?? [];
      if (ids.length === 0) return 'Combinación sin ítems asignados.';
      const dishNames = ids.map((id) => this.availableDishes().find((d) => d.dishId === id)?.name || 'Ítem');
      return `Requiere combinar: ${dishNames.join(' + ')}.`;
    }
    return '';
  }

  private parseConditions(raw: string): PricingRuleConditions {
    try {
      return JSON.parse(raw) as PricingRuleConditions;
    } catch {
      return {};
    }
  }
}

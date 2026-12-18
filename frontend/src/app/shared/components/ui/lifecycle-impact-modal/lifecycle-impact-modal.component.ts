import { CommonModule } from '@angular/common';
import { Component, computed, effect, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  LifecycleEntityType,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
  LifecycleResolutionStrategy,
} from '../../../../core/models/lifecycle.models';
import { CategoryDto, IngredientDto } from '../../../../core/models/catalog.models';
import { ModalComponent } from '../modal/modal.component';
import { IconComponent } from '../icon/icon.component';
import { UiButtonVariant } from '../button/button.component';

@Component({
  selector: 'app-lifecycle-impact-modal',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalComponent, IconComponent],
  template: `
    <app-modal
      [isOpen]="isOpen()"
      [title]="modalTitle()"
      [subtitle]="modalSubtitle()"
      cancelLabel="Cancelar"
      [confirmLabel]="confirmButtonLabel()"
      [confirmVariant]="confirmVariant()"
      [confirmLoading]="isSubmitting()"
      [confirmDisabled]="isConfirmDisabled()"
      (closeModal)="onCancel()"
      (confirmModal)="submitExecution()"
    >
      <div class="space-y-4">
        @if (isLoadingImpact()) {
          <div class="flex items-center gap-3 rounded-lg border border-slate-200 bg-slate-50 px-4 py-6 text-sm text-slate-600 dark:border-slate-700 dark:bg-slate-800/60 dark:text-slate-300">
            <span class="h-4 w-4 animate-spin rounded-full border-2 border-primary border-t-transparent"></span>
            <span>Analizando dependencias activas e inventario vinculado...</span>
          </div>
        } @else if (impact(); as imp) {
          <!-- Bloqueadores estrictos -->
          @if (imp.blockers.length > 0) {
            <div class="rounded-lg border border-rose-200 bg-rose-50 p-3.5 dark:border-rose-500/30 dark:bg-rose-500/10">
              <div class="flex items-center gap-2 font-semibold text-rose-800 dark:text-rose-200 text-sm mb-2">
                <app-icon name="close-circle" size="sm"></app-icon>
                <span>Operación bloqueada ({{ imp.blockers.length }})</span>
              </div>
              <ul class="space-y-1.5 text-xs text-rose-700 dark:text-rose-300 list-disc pl-5">
                @for (blocker of imp.blockers; track blocker.code + blocker.message) {
                  <li>{{ blocker.message }}</li>
                }
              </ul>
              @if (allowPauseFallback() && imp.action === 'DELETE') {
                <div class="mt-3 pt-2.5 border-t border-rose-200/80 dark:border-rose-500/20 flex justify-end">
                  <button
                    type="button"
                    data-testid="lifecycle-pause-instead-btn"
                    class="rounded-md border border-amber-400 bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-900 hover:bg-amber-100 dark:border-amber-500/40 dark:bg-amber-500/15 dark:text-amber-200"
                    (click)="onPauseInstead()"
                  >
                    Pausar en su lugar
                  </button>
                </div>
              }
            </div>
          }

          <!-- Dependientes estrictos (no pueden continuar sin esta entidad) -->
          @if (imp.strictDependents.length > 0) {
            <div class="rounded-lg border border-rose-200 bg-rose-50/70 p-3.5 dark:border-rose-500/30 dark:bg-rose-500/10">
              <div class="flex items-center gap-2 font-semibold text-rose-800 dark:text-rose-200 text-sm mb-2">
                <span aria-hidden="true">🔴</span>
                <span>Dependientes estrictos ({{ imp.strictDependents.length }})</span>
              </div>
              <p class="text-xs text-rose-700 dark:text-rose-300 mb-2">
                Estos elementos dependen obligatoriamente de <strong>{{ imp.entityName }}</strong> y no pueden operar sin él:
              </p>
              <ul class="space-y-1.5 max-h-36 overflow-y-auto pr-1">
                @for (dep of imp.strictDependents; track dep.entityId + dep.entityType) {
                  <li class="rounded-md bg-white/80 dark:bg-slate-900/60 border border-rose-200/80 dark:border-rose-500/20 px-3 py-2 text-xs">
                    <div class="flex items-center justify-between gap-2">
                      <span class="font-semibold text-slate-900 dark:text-slate-100">{{ dep.entityName }}</span>
                      <span class="rounded bg-rose-100 px-1.5 py-0.5 text-[10px] font-medium text-rose-700 dark:bg-rose-500/20 dark:text-rose-300">
                        {{ entityTypeLabel(dep.entityType) }}
                      </span>
                    </div>
                    <p class="text-slate-600 dark:text-slate-400 mt-0.5">{{ dep.reason }}</p>
                  </li>
                }
              </ul>
            </div>
          }

          <!-- Dependientes compatibles (pueden continuar con ajuste) -->
          @if (imp.compatibleDependents.length > 0) {
            <div class="rounded-lg border border-amber-200 bg-amber-50/80 p-3.5 dark:border-amber-500/30 dark:bg-amber-500/10">
              <div class="flex items-center gap-2 font-semibold text-amber-900 dark:text-amber-200 text-sm mb-2">
                <span aria-hidden="true">🟡</span>
                <span>Dependientes compatibles ({{ imp.compatibleDependents.length }})</span>
              </div>
              <p class="text-xs text-amber-800 dark:text-amber-300 mb-2">
                @if (allowDependentSelection()) {
                  Selecciona cuáles dependientes deseas pausar junto con este elemento:
                } @else {
                  Pueden continuar funcionando con el ajuste seleccionado:
                }
              </p>
              <ul class="space-y-1.5 max-h-36 overflow-y-auto pr-1">
                @for (dep of imp.compatibleDependents; track dep.entityId + dep.entityType) {
                  <li class="rounded-md bg-white/80 dark:bg-slate-900/60 border border-amber-200/80 dark:border-amber-500/20 px-3 py-2 text-xs">
                    <div class="flex items-center justify-between gap-2">
                      @if (allowDependentSelection()) {
                        <label class="flex items-center gap-2 cursor-pointer flex-1">
                          <input
                            type="checkbox"
                            class="rounded border-slate-300 text-primary focus:ring-primary"
                            [checked]="isDependentSelected(dep.entityId)"
                            (change)="toggleDependentSelection(dep.entityId, $any($event.target).checked)"
                          />
                          <span class="font-semibold text-slate-900 dark:text-slate-100">{{ dep.entityName }}</span>
                        </label>
                      } @else {
                        <span class="font-semibold text-slate-900 dark:text-slate-100">{{ dep.entityName }}</span>
                      }
                      <span class="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-medium text-amber-800 dark:bg-amber-500/20 dark:text-amber-300">
                        {{ entityTypeLabel(dep.entityType) }}
                      </span>
                    </div>
                    <p class="text-slate-600 dark:text-slate-400 mt-0.5">{{ dep.reason }}</p>
                  </li>
                }
              </ul>
            </div>
          }

          <!-- Advertencias no bloqueantes (ej. stock remanente, recetas, citas históricas) -->
          @if (imp.warnings.length > 0) {
            <div class="rounded-lg border border-amber-200 bg-amber-50/50 p-3 dark:border-amber-500/25 dark:bg-amber-500/5">
              <div class="flex items-center gap-2 font-semibold text-amber-900 dark:text-amber-200 text-xs mb-1.5">
                <app-icon name="danger-triangle" size="xs"></app-icon>
                <span>Advertencias informativas</span>
              </div>
              <ul class="space-y-1 text-xs text-amber-800 dark:text-amber-300 list-disc pl-5">
                @for (warning of imp.warnings; track warning) {
                  <li>{{ warning }}</li>
                }
              </ul>
            </div>
          }

          <!-- Sin dependencias ni advertencias -->
          @if (
            imp.canProceed &&
            imp.strictDependents.length === 0 &&
            imp.compatibleDependents.length === 0 &&
            imp.warnings.length === 0
          ) {
            <div class="rounded-lg border border-emerald-200 bg-emerald-50/70 p-3.5 text-xs text-emerald-800 dark:border-emerald-500/30 dark:bg-emerald-500/10 dark:text-emerald-200 flex items-start gap-2.5">
              <app-icon name="check-circle" size="sm"></app-icon>
              <div>
                <p class="font-semibold">Sin dependencias activas en conflicto</p>
                <p class="mt-0.5">
                  @if (imp.action === 'DELETE') {
                    Se archivará preservando SKU y trazabilidad histórica, y podrás restaurarlo luego en estado pausado.
                  } @else {
                    El elemento quedará pausado y oculto para nuevas ventas hasta que decidas reactivarlo.
                  }
                </p>
              </div>
            </div>
          }

          <!-- Estrategia de resolución -->
          @if (imp.canProceed && imp.availableResolutions.length > 0) {
            <div class="space-y-2 pt-1">
              <p class="text-xs font-semibold uppercase tracking-wider text-slate-600 dark:text-slate-400">
                ¿Cómo proceder con los dependientes?
              </p>
              <div class="space-y-2">
                @for (opt of imp.availableResolutions; track opt.strategy) {
                  <label
                    class="flex items-start gap-3 rounded-lg border p-3 cursor-pointer transition-colors"
                    [class.border-primary]="selectedResolution() === opt.strategy"
                    [class.bg-primary/5]="selectedResolution() === opt.strategy"
                    [class.border-slate-200]="selectedResolution() !== opt.strategy"
                    [class.dark:border-slate-700]="selectedResolution() !== opt.strategy"
                  >
                    <input
                      type="radio"
                      name="lifecycleResolution"
                      class="mt-0.5 text-primary focus:ring-primary"
                      [value]="opt.strategy"
                      [checked]="selectedResolution() === opt.strategy"
                      (change)="onResolutionSelected(opt.strategy)"
                    />
                    <div class="flex-1 text-xs">
                      <div class="font-semibold text-slate-900 dark:text-slate-100">{{ opt.label }}</div>
                      <div class="text-slate-600 dark:text-slate-400 mt-0.5">{{ opt.description }}</div>

                      @if (
                        selectedResolution() === opt.strategy &&
                        opt.requiresTargetSelection &&
                        opt.targetEntityType === 'CATEGORY'
                      ) {
                        <div class="mt-2.5">
                          <label for="lifecycleTargetCategory" class="block text-[11px] font-medium text-slate-700 dark:text-slate-300 mb-1">
                            Categoría destino
                          </label>
                          <select
                            id="lifecycleTargetCategory"
                            class="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 dark:border-slate-600 dark:bg-slate-800 dark:text-slate-100"
                            [ngModel]="targetCategoryId()"
                            (ngModelChange)="targetCategoryId.set($event)"
                          >
                            <option value="">Selecciona una categoría...</option>
                            @for (cat of eligibleCategories(); track cat.id) {
                              <option [value]="cat.id">{{ cat.name }}</option>
                            }
                          </select>
                        </div>
                      }

                      @if (
                        selectedResolution() === opt.strategy &&
                        opt.requiresTargetSelection &&
                        opt.targetEntityType === 'INGREDIENT'
                      ) {
                        <div class="mt-2.5">
                          <label for="lifecycleTargetIngredient" class="block text-[11px] font-medium text-slate-700 dark:text-slate-300 mb-1">
                            Insumo destino
                          </label>
                          <select
                            id="lifecycleTargetIngredient"
                            class="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 dark:border-slate-600 dark:bg-slate-800 dark:text-slate-100"
                            [ngModel]="targetIngredientId()"
                            (ngModelChange)="targetIngredientId.set($event)"
                          >
                            <option value="">Selecciona un insumo...</option>
                            @for (ing of eligibleIngredients(); track ing.id) {
                              <option [value]="ing.id">{{ ing.name }}</option>
                            }
                          </select>
                        </div>
                      }

                      @if (
                        selectedResolution() === opt.strategy &&
                        opt.requiresTargetSelection &&
                        opt.targetEntityType === 'ROLE'
                      ) {
                        <div class="mt-2.5">
                          <label for="lifecycleTargetRole" class="block text-[11px] font-medium text-slate-700 dark:text-slate-300 mb-1">
                            Rol destino para reasignación
                          </label>
                          <select
                            id="lifecycleTargetRole"
                            class="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 dark:border-slate-600 dark:bg-slate-800 dark:text-slate-100"
                            [ngModel]="targetRoleId()"
                            (ngModelChange)="targetRoleId.set($event)"
                          >
                            <option value="">Selecciona un rol...</option>
                            @for (r of filteredEligibleRoles(); track r.id) {
                              <option [value]="r.id">{{ r.name }}</option>
                            }
                          </select>
                        </div>
                      }

                      @if (
                        selectedResolution() === opt.strategy &&
                        opt.requiresTargetSelection &&
                        opt.targetEntityType === 'REPORT_TEMPLATE'
                      ) {
                        <div class="mt-2.5">
                          <label for="lifecycleTargetTemplate" class="block text-[11px] font-medium text-slate-700 dark:text-slate-300 mb-1">
                            Plantilla destino
                          </label>
                          <select
                            id="lifecycleTargetTemplate"
                            class="w-full rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-900 dark:border-slate-600 dark:bg-slate-800 dark:text-slate-100"
                            [ngModel]="targetTemplateId()"
                            (ngModelChange)="targetTemplateId.set($event)"
                          >
                            <option value="">Selecciona una plantilla...</option>
                            @for (tpl of filteredEligibleTemplates(); track tpl.id) {
                              <option [value]="tpl.id">{{ tpl.name }}</option>
                            }
                          </select>
                        </div>
                      }
                    </div>
                  </label>
                }
              </div>
            </div>
          }

          <!-- Opt-in para sincronizar hacia el ítem de inventario vinculado -->
          @if (imp.canProceed && imp.hasLinkedInventory) {
            <label class="flex items-start gap-2.5 rounded-lg border border-slate-200 bg-slate-50 px-3 py-2.5 text-xs cursor-pointer dark:border-slate-700 dark:bg-slate-800/50">
              <input
                type="checkbox"
                class="mt-0.5 rounded border-slate-300 text-primary focus:ring-primary"
                [ngModel]="applyToLinkedInventory()"
                (ngModelChange)="applyToLinkedInventory.set($event)"
              />
              <div>
                <span class="font-semibold text-slate-800 dark:text-slate-100">
                  Aplicar también al inventario vinculado
                  @if (imp.linkedInventoryName) {
                    ({{ imp.linkedInventoryName }})
                  }
                </span>
                <p class="text-slate-500 dark:text-slate-400 mt-0.5">
                  Si se omite, el maestro de inventario conservará su estado actual de forma independiente.
                </p>
              </div>
            </label>
          }
        }
      </div>
    </app-modal>
  `,
})
export class LifecycleImpactModalComponent {
  readonly isOpen = input<boolean>(false);
  readonly impact = input<LifecycleImpactDto | null>(null);
  readonly isLoadingImpact = input<boolean>(false);
  readonly isSubmitting = input<boolean>(false);
  readonly reassignCategories = input<CategoryDto[]>([]);
  readonly reassignIngredients = input<IngredientDto[]>([]);
  readonly eligibleRoles = input<{ id: string; name: string }[]>([]);
  readonly eligibleTemplates = input<{ id: string; name: string }[]>([]);
  readonly allowDependentSelection = input<boolean>(false);
  readonly allowPauseFallback = input<boolean>(false);

  readonly confirmExecution = output<LifecycleExecutionRequest>();
  readonly cancelModal = output<void>();
  readonly pauseInstead = output<void>();

  readonly selectedResolution = signal<LifecycleResolutionStrategy | null>(null);
  readonly targetCategoryId = signal<string>('');
  readonly targetIngredientId = signal<string>('');
  readonly targetRoleId = signal<string>('');
  readonly targetTemplateId = signal<string>('');
  readonly applyToLinkedInventory = signal<boolean>(false);
  readonly selectedDependentIds = signal<string[]>([]);

  readonly eligibleCategories = computed(() => {
    const currentId = this.impact()?.entityId;
    return this.reassignCategories().filter((c) => c.id !== currentId);
  });

  readonly eligibleIngredients = computed(() => {
    const currentId = this.impact()?.entityId;
    return this.reassignIngredients().filter((i) => i.id !== currentId);
  });

  readonly filteredEligibleRoles = computed(() => {
    const currentId = this.impact()?.entityId;
    return this.eligibleRoles().filter((r) => r.id !== currentId);
  });

  readonly filteredEligibleTemplates = computed(() => {
    const currentId = this.impact()?.entityId;
    return this.eligibleTemplates().filter((t) => t.id !== currentId);
  });

  readonly modalTitle = computed(() => {
    const imp = this.impact();
    if (!imp) return 'Evaluando impacto';
    return imp.action === 'DELETE'
      ? `Archivar "${imp.entityName}"`
      : `Pausar "${imp.entityName}"`;
  });

  readonly modalSubtitle = computed(() => {
    const imp = this.impact();
    if (!imp) return 'Verificando integridad referencial y dependencias activas';
    return imp.action === 'DELETE'
      ? 'La eliminación suave oculta el registro manteniendo su historial y SKU reservado.'
      : 'La pausa mantiene el registro visible en administración pero fuera de ventas futuras.';
  });

  readonly confirmButtonLabel = computed(() => {
    const imp = this.impact();
    if (!imp) return 'Confirmar';
    return imp.action === 'DELETE' ? 'Confirmar archivo' : 'Confirmar pausa';
  });

  readonly confirmVariant = computed<UiButtonVariant>(() =>
    this.impact()?.action === 'DELETE' ? 'danger' : 'accent'
  );

  readonly selectedOption = computed(() => {
    const imp = this.impact();
    const strategy = this.selectedResolution();
    if (!imp || !strategy) return null;
    return imp.availableResolutions.find((r) => r.strategy === strategy) ?? null;
  });

  readonly isConfirmDisabled = computed(() => {
    if (this.isLoadingImpact() || this.isSubmitting()) return true;
    const imp = this.impact();
    if (!imp || !imp.canProceed) return true;
    const option = this.selectedOption();
    if (option?.requiresTargetSelection) {
      if (option.targetEntityType === 'CATEGORY' && !this.targetCategoryId()) {
        return true;
      }
      if (option.targetEntityType === 'INGREDIENT' && !this.targetIngredientId()) {
        return true;
      }
      if (option.targetEntityType === 'ROLE' && !this.targetRoleId()) {
        return true;
      }
      if (option.targetEntityType === 'REPORT_TEMPLATE' && !this.targetTemplateId()) {
        return true;
      }
    }
    return false;
  });

  constructor() {
    effect(() => {
      const imp = this.impact();
      if (!imp) {
        this.selectedResolution.set(null);
        this.targetCategoryId.set('');
        this.targetIngredientId.set('');
        this.targetRoleId.set('');
        this.targetTemplateId.set('');
        this.applyToLinkedInventory.set(false);
        this.selectedDependentIds.set([]);
        return;
      }
      const firstResolution = imp.availableResolutions?.[0]?.strategy ?? null;
      this.selectedResolution.set(firstResolution);
      const cats = this.reassignCategories().filter((c) => c.id !== imp.entityId);
      this.targetCategoryId.set(cats[0]?.id ?? '');
      const ings = this.reassignIngredients().filter((i) => i.id !== imp.entityId);
      this.targetIngredientId.set(ings[0]?.id ?? '');
      const roles = this.eligibleRoles().filter((r) => r.id !== imp.entityId);
      this.targetRoleId.set(roles[0]?.id ?? '');
      const templates = this.eligibleTemplates().filter((t) => t.id !== imp.entityId);
      this.targetTemplateId.set(templates[0]?.id ?? '');
      this.applyToLinkedInventory.set(false);
      this.selectedDependentIds.set([]);
    });
  }

  onResolutionSelected(strategy: LifecycleResolutionStrategy): void {
    this.selectedResolution.set(strategy);
  }

  isDependentSelected(entityId: string): boolean {
    return this.selectedDependentIds().includes(entityId);
  }

  toggleDependentSelection(entityId: string, checked: boolean): void {
    this.selectedDependentIds.update((list) => {
      if (checked) {
        return list.includes(entityId) ? list : [...list, entityId];
      }
      return list.filter((id) => id !== entityId);
    });
  }

  onPauseInstead(): void {
    this.pauseInstead.emit();
  }

  submitExecution(): void {
    if (this.isConfirmDisabled()) return;
    const option = this.selectedOption();
    this.confirmExecution.emit({
      resolution: this.selectedResolution(),
      targetCategoryId:
        option?.requiresTargetSelection && option.targetEntityType === 'CATEGORY'
          ? this.targetCategoryId() || null
          : null,
      targetIngredientId:
        option?.requiresTargetSelection && option.targetEntityType === 'INGREDIENT'
          ? this.targetIngredientId() || null
          : null,
      applyToLinkedInventory: this.applyToLinkedInventory(),
      ...(this.allowDependentSelection()
        ? { selectedDependentIds: this.selectedDependentIds() }
        : {}),
      ...(option?.requiresTargetSelection && option.targetEntityType === 'ROLE'
        ? { targetRoleId: this.targetRoleId() || null }
        : {}),
      ...(option?.requiresTargetSelection && option.targetEntityType === 'REPORT_TEMPLATE'
        ? { targetTemplateId: this.targetTemplateId() || null }
        : {}),
    });
  }

  onCancel(): void {
    this.cancelModal.emit();
  }

  entityTypeLabel(type: LifecycleEntityType): string {
    switch (type) {
      case 'DISH':
        return 'Vendible';
      case 'COMBO':
        return 'Combo';
      case 'CATEGORY':
        return 'Categoría';
      case 'INGREDIENT':
        return 'Insumo';
      case 'MODIFIER_GROUP':
        return 'Modificador';
      case 'DAILY_MENU':
        return 'Menú';
      case 'INVENTORY_ITEM':
        return 'Inventario';
      case 'MEMBERSHIP_PLAN':
        return 'Plan';
      case 'CUSTOMER':
        return 'Socio';
      case 'STAFF_MEMBER':
        return 'Colaborador';
      case 'DISCIPLINE':
        return 'Disciplina';
      case 'SCHEDULE_SPACE':
        return 'Salón';
      case 'SHIFT_TEMPLATE':
        return 'Plantilla de Turno';
      case 'PRICING_RULE':
        return 'Regla';
      case 'PROMOTION':
        return 'Promoción';
      case 'BRANCH':
        return 'Sucursal';
      case 'USER':
        return 'Usuario';
      case 'ROLE':
        return 'Rol';
      case 'REPORT_TEMPLATE':
        return 'Plantilla';
    }
  }
}

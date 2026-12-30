import { CommonModule } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  BulkOnboardingRowRequest,
  BulkOnboardingRowValidationDto,
  INVENTORY_NATURE_OPTIONS,
} from '../../../core/models/inventory.models';
import { CategoryDto } from '../../../core/models/catalog.models';
import { LocalInventoryDraftRepository } from '../../../core/repositories/local-inventory-draft.repository';
import { InventoryService } from '../../../core/services/inventory.service';
import { BadgeComponent } from '../../../shared/components/ui/badge/badge.component';
import { ButtonComponent } from '../../../shared/components/ui/button/button.component';
import { IconComponent } from '../../../shared/components/ui/icon/icon.component';

export interface BulkGridRow {
  localKey: number;
  barcode: string;
  code: string;
  name: string;
  categoryCode: string;
  itemNature: string;
  unit: string;
  packagingName: string;
  packagingFactor: number | null;
  initialStock: number | null;
  unitCost: number | null;
  lotCode: string;
  expirationDate: string;
  publishToCatalog: boolean;
  catalogCategory: string;
  catalogSalePrice: number | null;
}

@Component({
  selector: 'app-inventory-bulk-onboarding',
  standalone: true,
  imports: [CommonModule, FormsModule, BadgeComponent, ButtonComponent, IconComponent],
  template: `
    <div class="space-y-4">
      <!-- Header & Resilience Bar -->
      <div class="tecton-card p-4 flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div>
          <div class="flex items-center gap-2 flex-wrap">
            <h2 class="text-base font-bold text-link">Alta Inicial y Carga Masiva</h2>
            @if (lastSavedLabel()) {
              <span
                data-testid="bulk-draft-indicator"
                class="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full bg-lightsuccess border border-success/30 text-success text-[11px] font-semibold"
              >
                <span class="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                Borrador guardado en esta PC · {{ rows().length }} filas
              </span>
            }
          </div>
          <p class="text-xs text-bodytext mt-0.5">
            Registra decenas de artículos con teclado, lector de código de barras, pegar desde Excel (Ctrl+V) o plantilla oficial (.xlsx).
          </p>
        </div>

        <div class="flex flex-wrap items-center gap-2">
          <app-button variant="neutral" size="sm" data-testid="bulk-download-template-btn" (btnClick)="downloadTemplate()">
            <app-icon name="download" size="xs" class="mr-1"></app-icon>
            Plantilla Oficial (.xlsx)
          </app-button>
          <label class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-primary/40 bg-lightprimary/40 text-primary text-xs font-bold hover:bg-lightprimary cursor-pointer">
            <app-icon name="upload" size="xs"></app-icon>
            <span>Subir (.xlsx / .csv)</span>
            <input type="file" accept=".xlsx,.csv" class="hidden" (change)="onFileSelected($event)" />
          </label>
        </div>
      </div>

      <!-- Mode Switcher & Live Validation Summary -->
      <div class="tecton-card overflow-hidden">
        <div class="p-3 bg-surface-muted border-b border-border flex flex-wrap items-center justify-between gap-3">
          <div class="flex flex-wrap items-center gap-2">
            <div class="inline-flex p-0.5 rounded-lg bg-surface border border-border text-xs">
              <button
                type="button"
                (click)="scannerMode.set(false)"
                class="px-3 py-1.5 rounded-md font-semibold cursor-pointer"
                [ngClass]="!scannerMode() ? 'bg-lightprimary text-primary' : 'text-bodytext'"
              >
                Cuadrícula Detallada
              </button>
              <button
                type="button"
                (click)="scannerMode.set(true)"
                class="px-3 py-1.5 rounded-md font-semibold cursor-pointer"
                [ngClass]="scannerMode() ? 'bg-lightprimary text-primary' : 'text-bodytext'"
              >
                Modo Ráfaga Escáner
              </button>
            </div>

            <div class="relative">
              <input
                type="text"
                data-testid="bulk-scanner-input"
                [(ngModel)]="scannerCode"
                (keydown.enter)="handleScanSubmit($event)"
                placeholder="Escanear EAN/UPC y presionar Enter..."
                class="form-control text-xs font-mono w-64"
              />
            </div>

            <label class="inline-flex items-center gap-2 px-2.5 py-1.5 rounded-lg border border-primary/30 bg-lightprimary/30 text-xs font-semibold text-primary cursor-pointer select-none">
              <input
                type="checkbox"
                data-testid="bulk-publish-catalog-toggle"
                [ngModel]="showCatalogColumns()"
                (ngModelChange)="toggleCatalogColumns($event)"
                class="w-3.5 h-3.5 rounded text-primary"
              />
              <span>Publicar en Catálogo (POS)</span>
            </label>
          </div>

          <div class="flex flex-wrap items-center gap-1.5 text-[11px]">
            <app-badge color="success" size="sm">{{ validCount() }} Listas</app-badge>
            <app-badge color="warning" size="sm">{{ warningCount() }} Observaciones</app-badge>
            <app-badge color="error" size="sm">{{ errorCount() }} Errores</app-badge>
          </div>
        </div>

        <!-- Excel-like Data Grid (Paste-enabled, NO Publicar POS) -->
        <div class="overflow-x-auto" (paste)="onGridPaste($event)">
          <table class="w-full text-left border-collapse text-xs" data-testid="bulk-onboarding-grid">
            <thead>
              <tr class="bg-surface-muted border-b border-border text-[10px] uppercase tracking-wider text-bodytext">
                <th class="px-2 py-2 border-r border-border text-center w-9">#</th>
                <th class="px-2 py-2 border-r border-border w-24">Estado</th>
                <th class="px-2 py-2 border-r border-border min-w-[130px]">Código Barras</th>
                <th class="px-2 py-2 border-r border-border min-w-[110px]">SKU (Auto)</th>
                <th class="px-2 py-2 border-r border-border min-w-[190px]">Nombre *</th>
                <th class="px-2 py-2 border-r border-border min-w-[130px]">Categoría</th>
                <th class="px-2 py-2 border-r border-border min-w-[120px]">Naturaleza</th>
                <th class="px-2 py-2 border-r border-border w-24">Unidad</th>
                <th class="px-2 py-2 border-r border-border min-w-[100px]">Empaque</th>
                <th class="px-2 py-2 border-r border-border w-20">Factor ×N</th>
                <th class="px-2 py-2 border-r border-border w-24">Stock Init.</th>
                <th class="px-2 py-2 border-r border-border w-24">Costo Unit.</th>
                <th class="px-2 py-2 border-r border-border min-w-[110px]">Lote (Opc.)</th>
                <th class="px-2 py-2 min-w-[125px]" [class.border-r]="showCatalogColumns()" [class.border-border]="showCatalogColumns()">Vence (Opc.)</th>
                @if (showCatalogColumns()) {
                  <th class="px-2 py-2 border-r border-border text-center w-16 bg-lightprimary/20">
                    <label class="inline-flex flex-col items-center gap-0.5 cursor-pointer select-none" title="Seleccionar o deseleccionar todas las filas para publicar en Catálogo">
                      <input
                        type="checkbox"
                        data-testid="bulk-publish-select-all"
                        [checked]="allRowsMarkedForCatalog()"
                        (change)="toggleAllRowsForCatalog($any($event.target).checked)"
                        class="w-3.5 h-3.5 rounded text-primary cursor-pointer"
                      />
                      <span class="text-[9px] text-primary">Todo</span>
                    </label>
                  </th>
                  <th class="px-2 py-2 border-r border-border min-w-[140px] bg-lightprimary/20 text-primary">Categoría POS *</th>
                  <th class="px-2 py-2 border-r border-border min-w-[110px] text-right bg-lightprimary/20 text-primary">Precio Venta *</th>
                }
                <th class="px-2 py-2 w-8"></th>
              </tr>
            </thead>
            <tbody>
              @for (row of rows(); track row.localKey; let idx = $index) {
                @let val = getValidation(idx + 1);
                <tr class="border-b border-border h-11 hover:bg-surface-muted/30">
                  <td class="px-2 border-r border-border text-center font-mono text-bodytext">{{ idx + 1 }}</td>
                  <td class="px-2 border-r border-border whitespace-nowrap">
                    @if (!val) {
                      <app-badge color="neutral" size="sm">Pendiente</app-badge>
                    } @else if (!val.valid) {
                      <app-badge color="error" size="sm" [title]="val.errors.join('; ')">Error</app-badge>
                    } @else if (val.warnings.length > 0) {
                      <app-badge color="warning" size="sm" [title]="val.warnings.join('; ')">SKU Auto</app-badge>
                    } @else {
                      <app-badge color="success" size="sm">Lista</app-badge>
                    }
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="text" [(ngModel)]="row.barcode" (ngModelChange)="scheduleSave()" class="w-full px-1.5 py-1 rounded text-xs font-mono bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="text" [(ngModel)]="row.code" (ngModelChange)="scheduleSave()" placeholder="Auto" class="w-full px-1.5 py-1 rounded text-xs font-mono bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="text" [(ngModel)]="row.name" (ngModelChange)="scheduleSave()" placeholder="Nombre del artículo" class="w-full px-1.5 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border">
                    <select [(ngModel)]="row.categoryCode" (ngModelChange)="scheduleSave()" class="w-full px-1 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none">
                      <option value="">(Default)</option>
                      @for (cat of inventoryService.categories(); track cat.id) {
                        <option [value]="cat.code">{{ cat.code }} · {{ cat.name }}</option>
                      }
                    </select>
                  </td>
                  <td class="p-1 border-r border-border">
                    <select [(ngModel)]="row.itemNature" (ngModelChange)="scheduleSave()" class="w-full px-1 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none">
                      @for (n of natureOptions; track n.value) {
                        <option [value]="n.value">{{ n.shortLabel }}</option>
                      }
                    </select>
                  </td>
                  <td class="p-1 border-r border-border">
                    <select [(ngModel)]="row.unit" (ngModelChange)="scheduleSave()" class="w-full px-1 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none">
                      <option value="UNIT">UND</option>
                      <option value="KG">KG</option>
                      <option value="GRAM">GRAM</option>
                      <option value="LITER">LITER</option>
                      <option value="ML">ML</option>
                    </select>
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="text" [(ngModel)]="row.packagingName" (ngModelChange)="scheduleSave()" placeholder="Ej. Caja" class="w-full px-1.5 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="number" min="1" [(ngModel)]="row.packagingFactor" (ngModelChange)="scheduleSave()" placeholder="24" class="w-full px-1.5 py-1 rounded text-xs font-mono text-right bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="number" min="0" [(ngModel)]="row.initialStock" (ngModelChange)="scheduleSave()" class="w-full px-1.5 py-1 rounded text-xs font-mono text-right bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border" [class.bg-lighterror]="val && !val.valid">
                    <input type="number" min="0" step="0.01" [(ngModel)]="row.unitCost" (ngModelChange)="scheduleSave()" class="w-full px-1.5 py-1 rounded text-xs font-mono text-right bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1 border-r border-border">
                    <input type="text" [(ngModel)]="row.lotCode" (ngModelChange)="scheduleSave()" placeholder="Auto" class="w-full px-1.5 py-1 rounded text-xs font-mono bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  <td class="p-1" [class.border-r]="showCatalogColumns()" [class.border-border]="showCatalogColumns()">
                    <input type="date" [(ngModel)]="row.expirationDate" (ngModelChange)="scheduleSave()" class="w-full px-1 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none" />
                  </td>
                  @if (showCatalogColumns()) {
                    <td class="px-2 border-r border-border text-center bg-lightprimary/10">
                      <input
                        type="checkbox"
                        [attr.data-testid]="'bulk-publish-row-' + idx"
                        [(ngModel)]="row.publishToCatalog"
                        (ngModelChange)="onRowPublishToggle(row, $event)"
                        class="w-4 h-4 rounded text-primary cursor-pointer"
                      />
                    </td>
                    <td class="p-1 border-r border-border bg-lightprimary/10">
                      <select
                        [(ngModel)]="row.catalogCategory"
                        (ngModelChange)="scheduleSave()"
                        [disabled]="!row.publishToCatalog"
                        class="w-full px-1 py-1 rounded text-xs bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none disabled:opacity-40"
                      >
                        @for (cc of sortedCatalogCategories(); track cc.id) {
                          <option [value]="cc.id">{{ cc.name }}</option>
                        }
                      </select>
                    </td>
                    <td class="p-1 border-r border-border bg-lightprimary/10">
                      <input
                        type="number"
                        min="0"
                        step="0.5"
                        [(ngModel)]="row.catalogSalePrice"
                        (ngModelChange)="scheduleSave()"
                        [disabled]="!row.publishToCatalog"
                        placeholder="0.00"
                        [class.border]="row.publishToCatalog && (!row.catalogSalePrice || row.catalogSalePrice <= 0)"
                        [class.border-error]="row.publishToCatalog && (!row.catalogSalePrice || row.catalogSalePrice <= 0)"
                        class="w-full px-1.5 py-1 rounded text-xs font-mono text-right bg-transparent focus:bg-surface focus:ring-1 focus:ring-primary outline-none disabled:opacity-40"
                      />
                    </td>
                  }
                  <td class="px-1 text-center">
                    <button type="button" (click)="removeRow(idx)" class="text-bodytext hover:text-error cursor-pointer" title="Quitar fila">✕</button>
                  </td>
                </tr>
                @if (val && !val.valid) {
                  <tr class="bg-lighterror/60 border-b border-error/20">
                    <td [attr.colspan]="showCatalogColumns() ? 18 : 15" class="px-3 py-1 text-[11px] font-medium text-error">
                      Fila {{ idx + 1 }}: {{ val.errors.join(' · ') }}
                    </td>
                  </tr>
                }
              }
            </tbody>
          </table>
        </div>

        <div class="px-3 py-2 bg-surface-muted/40 border-t border-border flex flex-wrap items-center gap-2 text-xs">
          <button type="button" (click)="addRows(1)" class="text-primary font-semibold hover:underline cursor-pointer">+ Agregar 1 fila</button>
          <button type="button" (click)="addRows(10)" class="text-primary font-semibold hover:underline cursor-pointer">+ Agregar 10 filas</button>
          <button type="button" (click)="cleanEmptyRows()" class="text-bodytext hover:text-link cursor-pointer">Limpiar filas vacías</button>
        </div>
      </div>

      <!-- Sticky Bottom Action Bar -->
      <div class="tecton-card p-3.5 flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-3 text-xs text-bodytext">
          <button type="button" (click)="discardDraft()" class="text-error font-semibold hover:underline cursor-pointer">
            Descartar borrador
          </button>
          <span class="hidden sm:inline">Tab: siguiente celda · Ctrl+V: pegar desde Excel</span>
        </div>
        <div class="flex items-center gap-2">
          <app-button variant="neutral" size="sm" data-testid="bulk-validate-btn" [disabled]="validating()" (btnClick)="validateAll()">
            {{ validating() ? 'Validando...' : 'Pre-validar todo' }}
          </app-button>
          <app-button
            variant="primary"
            size="sm"
            data-testid="bulk-commit-btn"
            [disabled]="committing() || nonEmptyRows().length === 0 || invalidPublishPriceCount() > 0"
            (btnClick)="commit()"
          >
            {{ committing() ? 'Importando...' : ('Confirmar e Importar (' + nonEmptyRows().length + ')') }}
          </app-button>
        </div>
      </div>
    </div>
  `,
})
export class InventoryBulkOnboardingComponent {
  readonly inventoryService = inject(InventoryService);
  private readonly draftRepo = inject(LocalInventoryDraftRepository);

  readonly tenantId = input.required<string>();
  readonly branchId = input.required<string>();
  readonly catalogCategories = input<CategoryDto[]>([]);
  readonly completed = output<void>();

  readonly natureOptions = INVENTORY_NATURE_OPTIONS;
  readonly scannerMode = signal(false);
  readonly showCatalogColumns = signal(false);
  scannerCode = '';
  private nextKey = 1;

  readonly sortedCatalogCategories = computed<CategoryDto[]>(() =>
    [...this.catalogCategories()].sort((a, b) => {
      const orderDiff = (a.sortOrder ?? 0) - (b.sortOrder ?? 0);
      return orderDiff !== 0 ? orderDiff : a.name.localeCompare(b.name);
    })
  );

  readonly defaultCatalogCategoryId = computed<string>(() =>
    this.sortedCatalogCategories()[0]?.id ?? ''
  );

  readonly rows = signal<BulkGridRow[]>([this.createEmptyRow(), this.createEmptyRow(), this.createEmptyRow()]);
  readonly validationMap = signal<Map<number, BulkOnboardingRowValidationDto>>(new Map());
  readonly lastSavedLabel = signal<string | null>(null);
  readonly validating = signal(false);
  readonly committing = signal(false);

  readonly nonEmptyRows = computed(() => this.rows().filter((r) => r.name.trim().length > 0));
  readonly allRowsMarkedForCatalog = computed(() => {
    const list = this.rows();
    return list.length > 0 && list.every((r) => r.publishToCatalog);
  });
  readonly invalidPublishPriceCount = computed(() =>
    this.nonEmptyRows().filter(
      (r) => r.publishToCatalog && (!r.catalogSalePrice || r.catalogSalePrice <= 0)
    ).length
  );
  readonly validCount = computed(() =>
    Array.from(this.validationMap().values()).filter((v) => v.valid && v.warnings.length === 0).length
  );
  readonly warningCount = computed(() =>
    Array.from(this.validationMap().values()).filter((v) => v.valid && v.warnings.length > 0).length
  );
  readonly errorCount = computed(() =>
    Array.from(this.validationMap().values()).filter((v) => !v.valid).length
  );

  constructor() {
    effect(() => {
      const t = this.tenantId();
      const b = this.branchId();
      if (t && b) {
        void this.restoreDraft(t, b);
      }
    });
  }

  private async restoreDraft(tenantId: string, branchId: string): Promise<void> {
    const draft = await this.draftRepo.loadDraft<BulkGridRow[]>(tenantId, branchId, 'BULK_ONBOARDING');
    if (draft && draft.payload.length > 0) {
      this.nextKey = Math.max(...draft.payload.map((r) => r.localKey || 0), 0) + 1;
      this.rows.set(draft.payload);
      this.lastSavedLabel.set(draft.updatedAt);
    }
  }

  scheduleSave(): void {
    const t = this.tenantId();
    const b = this.branchId();
    if (!t || !b) return;
    void this.draftRepo.saveDraft(t, b, 'BULK_ONBOARDING', this.rows(), this.rows().length).then((saved) => {
      this.lastSavedLabel.set(saved.updatedAt);
    });
  }

  addRows(count: number): void {
    const extra = Array.from({ length: count }, () => this.createEmptyRow());
    this.rows.update((list) => [...list, ...extra]);
    this.scheduleSave();
  }

  removeRow(index: number): void {
    this.rows.update((list) => list.filter((_, i) => i !== index));
    this.scheduleSave();
  }

  cleanEmptyRows(): void {
    const kept = this.rows().filter((r) => r.name.trim() || r.barcode.trim() || r.code.trim());
    this.rows.set(kept.length > 0 ? kept : [this.createEmptyRow()]);
    this.scheduleSave();
  }

  handleScanSubmit(event: Event): void {
    event.preventDefault();
    const code = this.scannerCode.trim();
    if (!code) return;
    const existing = this.rows().findIndex((r) => r.barcode === code);
    if (existing >= 0) {
      this.rows.update((list) =>
        list.map((r, i) => (i === existing ? { ...r, initialStock: (r.initialStock ?? 0) + 1 } : r))
      );
    } else {
      const fresh = this.createEmptyRow();
      fresh.barcode = code;
      fresh.initialStock = 1;
      this.rows.update((list) => [...list, fresh]);
    }
    this.scannerCode = '';
    this.scheduleSave();
  }

  onGridPaste(event: ClipboardEvent): void {
    const text = event.clipboardData?.getData('text/plain');
    if (!text || !text.includes('\t')) return;
    event.preventDefault();
    const lines = text.split(/\r?\n/).filter((l) => l.trim().length > 0);
    const parsed: BulkGridRow[] = lines.map((line) => {
      const cols = line.split('\t').map((c) => c.trim());
      const row = this.createEmptyRow();
      row.barcode = cols[0] ?? '';
      row.code = cols[1] ?? '';
      row.name = cols[2] ?? '';
      row.categoryCode = cols[3] ?? '';
      row.itemNature = cols[4] || 'MERCHANDISE';
      row.unit = cols[5] || 'UNIT';
      row.initialStock = cols[6] ? Number(cols[6]) : null;
      row.unitCost = cols[7] ? Number(cols[7]) : null;
      return row;
    });
    this.rows.update((list) => [...list.filter((r) => r.name.trim()), ...parsed]);
    this.scheduleSave();
  }

  downloadTemplate(): void {
    this.inventoryService.downloadBulkTemplate().subscribe({
      next: (blob) => {
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'plantilla_alta_inventario.xlsx';
        a.click();
        URL.revokeObjectURL(url);
      },
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    this.validating.set(true);
    this.inventoryService.validateBulkFile(file, this.branchId()).subscribe({
      next: (res) => {
        this.validating.set(false);
        const map = new Map<number, BulkOnboardingRowValidationDto>();
        for (const r of res.rows) map.set(r.rowNumber, r);
        this.validationMap.set(map);
        if (this.rows().every((r) => !r.name.trim())) {
          this.rows.set(
            res.rows.map((v) => ({
              ...this.createEmptyRow(),
              code: v.code ?? '',
              name: v.name ?? '',
              itemNature: v.resolvedItemNature ?? 'MERCHANDISE',
            }))
          );
        }
      },
      error: () => this.validating.set(false),
    });
    input.value = '';
  }

  validateAll(): void {
    const payload = this.toRequests();
    if (payload.length === 0) return;
    this.validating.set(true);
    this.inventoryService.validateBulkRows(payload, this.branchId()).subscribe({
      next: (res) => {
        this.validating.set(false);
        const map = new Map<number, BulkOnboardingRowValidationDto>();
        for (const r of res.rows) map.set(r.rowNumber, r);
        this.validationMap.set(map);
      },
      error: () => this.validating.set(false),
    });
  }

  commit(): void {
    const payload = this.toRequests();
    if (payload.length === 0) return;
    this.committing.set(true);
    const batchId =
      typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
        ? crypto.randomUUID()
        : `bulk-${Date.now()}`;

    this.inventoryService
      .commitBulkOnboarding({
        clientBatchId: batchId,
        branchId: this.branchId(),
        rows: payload,
      })
      .subscribe({
        next: async () => {
          this.committing.set(false);
          await this.draftRepo.clearDraft(this.tenantId(), this.branchId(), 'BULK_ONBOARDING');
          this.lastSavedLabel.set(null);
          this.validationMap.set(new Map());
          this.rows.set([this.createEmptyRow()]);
          this.completed.emit();
        },
        error: () => this.committing.set(false),
      });
  }

  async discardDraft(): Promise<void> {
    await this.draftRepo.clearDraft(this.tenantId(), this.branchId(), 'BULK_ONBOARDING');
    this.lastSavedLabel.set(null);
    this.validationMap.set(new Map());
    this.rows.set([this.createEmptyRow(), this.createEmptyRow(), this.createEmptyRow()]);
  }

  getValidation(rowNumber: number): BulkOnboardingRowValidationDto | undefined {
    return this.validationMap().get(rowNumber);
  }

  toggleCatalogColumns(enabled: boolean): void {
    this.showCatalogColumns.set(enabled);
    if (!enabled) {
      this.rows.update((list) => list.map((r) => ({ ...r, publishToCatalog: false })));
    } else {
      const defCat = this.defaultCatalogCategoryId();
      if (defCat) {
        this.rows.update((list) =>
          list.map((r) => (r.catalogCategory ? r : { ...r, catalogCategory: defCat }))
        );
      }
    }
    this.scheduleSave();
  }

  toggleAllRowsForCatalog(checked: boolean): void {
    const defCat = this.defaultCatalogCategoryId();
    this.rows.update((list) =>
      list.map((r) => ({
        ...r,
        publishToCatalog: checked,
        catalogCategory: r.catalogCategory || defCat,
      }))
    );
    this.scheduleSave();
  }

  onRowPublishToggle(row: BulkGridRow, checked: boolean): void {
    if (checked && !row.catalogCategory) {
      row.catalogCategory = this.defaultCatalogCategoryId();
    }
    this.scheduleSave();
  }

  private toRequests(): BulkOnboardingRowRequest[] {
    return this.rows()
      .map((r, i) => ({ r, rowNumber: i + 1 }))
      .filter(({ r }) => r.name.trim().length > 0)
      .map(({ r, rowNumber }) => ({
        rowNumber,
        barcode: r.barcode.trim() || null,
        code: r.code.trim() || null,
        name: r.name.trim(),
        categoryCode: r.categoryCode || null,
        itemNature: r.itemNature || null,
        unit: r.unit || 'UNIT',
        trackLots: Boolean(r.lotCode.trim() || r.expirationDate),
        trackExpiration: Boolean(r.expirationDate),
        initialStock: r.initialStock ?? null,
        unitCost: r.unitCost ?? null,
        lotCode: r.lotCode.trim() || null,
        expirationDate: r.expirationDate || null,
        packagingName: r.packagingName.trim() || null,
        packagingFactor: r.packagingFactor ?? null,
        publishToCatalog: Boolean(r.publishToCatalog),
        catalogCategory: r.publishToCatalog ? (r.catalogCategory || this.defaultCatalogCategoryId() || null) : null,
        catalogSalePrice: r.publishToCatalog ? (r.catalogSalePrice ?? null) : null,
      }));
  }

  private createEmptyRow(): BulkGridRow {
    return {
      localKey: this.nextKey++,
      barcode: '',
      code: '',
      name: '',
      categoryCode: '',
      itemNature: 'MERCHANDISE',
      unit: 'UNIT',
      packagingName: '',
      packagingFactor: null,
      initialStock: null,
      unitCost: null,
      lotCode: '',
      expirationDate: '',
      publishToCatalog: false,
      catalogCategory: this.defaultCatalogCategoryId(),
      catalogSalePrice: null,
    };
  }
}

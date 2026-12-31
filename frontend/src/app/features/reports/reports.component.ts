import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ReportsService } from '../../core/services/reports.service';
import { StaffService } from '../../core/services/staff.service';
import { CustomerService } from '../../core/services/customer.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { CompanyService } from '../../core/services/company.service';
import { ReportingService } from '../../core/reporting/reporting.service';
import {
  FALLBACK_ANALYTICS_TABLE_TEMPLATE,
  ReportPrintService,
} from '../../core/reporting/report-print.service';
import { ReportTemplate } from '../../core/reporting/reporting.models';
import {
  AccessReportDto,
  AccessReportFilterParams,
  CoachCommissionsReportDto,
  InventoryLotReportDto,
  InventoryMovementReportDto,
  StockReportDto,
} from '../../core/models/reports.models';
import {
  INVENTORY_NATURE_OPTIONS,
  InventoryCategoryDto,
  InventoryItemNature,
  InventoryLotStatus,
  MOVEMENT_REASON_OPTIONS,
  MovementReason,
} from '../../core/models/inventory.models';
import { InventoryService } from '../../core/services/inventory.service';
import { AccessDecision, CustomerDirectoryItemDto } from '../../core/models/gym.models';
import { StaffMemberDto } from '../../core/models/staff.models';
import {
  BadgeComponent,
  BarChartPoint,
  BarChartSeries,
  ButtonComponent,
  IconComponent,
  InteractiveBarChartComponent,
  PageWrapperComponent,
  SearchableSelectComponent,
  SearchableSelectOption,
  TablePaginationComponent,
  UiBadgeColor,
} from '../../shared/components/ui';

type ReportTabId = 'access' | 'coaches' | 'stock' | 'inventory-lots' | 'inventory-movements';

interface ReportDefinition {
  id: ReportTabId;
  label: string;
  summary: string;
  testId: string;
}

interface ReportModuleGroup {
  id: string;
  moduleLabel: string;
  testId: string;
  reports: ReportDefinition[];
}

const REPORT_MODULES: ReportModuleGroup[] = [
  {
    id: 'gym',
    moduleLabel: 'Gimnasio y Accesos',
    testId: 'reports-module-gym',
    reports: [
      {
        id: 'access',
        label: 'Accesos y Afluencia',
        testId: 'reports-tab-access',
        summary:
          'Muestra el detalle de marcaciones realizadas en recepción o kiosco por día y franja horaria. Sirve para identificar horas pico, auditar ingresos en gracia y detectar socios con accesos denegados.',
      },
    ],
  },
  {
    id: 'coaches',
    moduleLabel: 'Colaboradores y Coaches',
    testId: 'reports-module-coaches',
    reports: [
      {
        id: 'coaches',
        label: 'Comisiones de Coaches',
        testId: 'reports-tab-coaches',
        summary:
          'Resume sesiones, atenciones y ventas generadas por cada entrenador con sus montos pendientes y liquidados. Sirve para preparar pagos de comisiones y evaluar el desempeño del equipo.',
      },
    ],
  },
  {
    id: 'inventory',
    moduleLabel: 'Inventario y Almacén',
    testId: 'reports-module-inventory',
    reports: [
      {
        id: 'stock',
        label: 'Existencias y Valorización',
        testId: 'reports-tab-stock',
        summary:
          'Consulta existencias reales, costo promedio y valorización por categoría y naturaleza (por sucursal o consolidado multi-sucursal). Sirve para anticipar reposiciones y controlar artículos críticos.',
      },
      {
        id: 'inventory-lots',
        label: 'Lotes, Vencimientos y Costos',
        testId: 'reports-tab-inventory-lots',
        summary:
          'Audita lotes activos, fechas de vencimiento con semáforo de 4 estados y comparativa dual entre costo real del lote y costo promedio ponderado (CPP).',
      },
      {
        id: 'inventory-movements',
        label: 'Movimientos y Mermas',
        testId: 'reports-tab-inventory-movements',
        summary:
          'Desglosa compras, ventas POS, consumo operativo interno, mermas/vencimientos y ajustes de conteo físico en un rango de fechas según la zona horaria de la sucursal.',
      },
    ],
  },
];

const HOURS_OF_DAY: number[] = Array.from({ length: 24 }, (_, h) => h);

const DECISION_OPTIONS: { value: AccessDecision; label: string }[] = [
  { value: 'GRANTED', label: 'Permitido' },
  { value: 'GRANTED_GRACE', label: 'En gracia' },
  { value: 'DENIED', label: 'Denegado' },
  { value: 'OFFLINE_OPTIMISTIC', label: 'Offline (Kiosco)' },
];

export interface PrintableReportPayload {
  title: string;
  subtitle: string;
  columns: string[];
  rows: string[][];
}

function escapeHtml(raw: string): string {
  return String(raw ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function buildPrintableReportHtml(payload: PrintableReportPayload): string {
  const headers = payload.columns.map((c) => `<th>${escapeHtml(c)}</th>`).join('');
  const bodyRows = payload.rows
    .map(
      (row) =>
        `<tr>${row.map((cell) => `<td>${escapeHtml(cell)}</td>`).join('')}</tr>`
    )
    .join('');

  return `<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <title>${escapeHtml(payload.title)}</title>
  <style>
    body { font-family: system-ui, -apple-system, sans-serif; color: #0f172a; padding: 24px; }
    h1 { font-size: 18px; margin: 0 0 4px; }
    p { font-size: 12px; color: #475569; margin: 0 0 16px; }
    table { width: 100%; border-collapse: collapse; font-size: 12px; }
    th, td { border: 1px solid #cbd5e1; padding: 6px 8px; text-align: left; }
    th { background: #f1f5f9; font-weight: 700; }
  </style>
</head>
<body>
  <h1>${escapeHtml(payload.title)}</h1>
  <p>${escapeHtml(payload.subtitle)}</p>
  <table>
    <thead><tr>${headers}</tr></thead>
    <tbody>${bodyRows}</tbody>
  </table>
</body>
</html>`;
}

@Component({
  selector: 'app-reports',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    PageWrapperComponent,
    ButtonComponent,
    BadgeComponent,
    IconComponent,
    InteractiveBarChartComponent,
    SearchableSelectComponent,
    TablePaginationComponent,
  ],
  template: `
    <app-page-wrapper
      title="Centro de Reportería Interactiva"
      subtitle="Explora gráficos y datos en pantalla en tiempo real y genera versión imprimible solo cuando la necesites."
    >
      <div pageActions class="flex items-center gap-2">
        <app-button
          variant="neutral"
          size="sm"
          data-testid="reports-refresh-btn"
          (btnClick)="loadActiveTab()"
        >
          Actualizar
        </app-button>
        <app-button
          variant="primary"
          size="md"
          data-testid="reports-print-btn"
          (btnClick)="printActiveReport()"
        >
          <app-icon name="file-text" size="sm" class="mr-1"></app-icon>
          Imprimir Consulta
        </app-button>
      </div>

      <!-- Navegación agrupada por módulo -->
      <section class="grid grid-cols-1 md:grid-cols-3 gap-3 mb-4">
        @for (group of reportModules; track group.id) {
          <div
            [attr.data-testid]="group.testId"
            class="rounded-xl border border-border bg-surface/70 p-2.5 flex flex-col gap-2"
          >
            <span class="text-[10px] font-bold uppercase tracking-wider text-bodytext px-1">
              {{ group.moduleLabel }}
            </span>
            <div class="flex flex-wrap gap-1.5">
              @for (rep of group.reports; track rep.id) {
                <button
                  type="button"
                  [attr.data-testid]="rep.testId"
                  (click)="switchTab(rep.id)"
                  class="w-full text-left px-3 py-2 rounded-lg text-xs font-bold transition-colors cursor-pointer"
                  [class.bg-primary]="activeTab() === rep.id"
                  [class.text-white]="activeTab() === rep.id"
                  [class.shadow-xs]="activeTab() === rep.id"
                  [class.bg-surface-muted]="activeTab() !== rep.id"
                  [class.text-bodytext]="activeTab() !== rep.id"
                  [class.hover:text-link]="activeTab() !== rep.id"
                >
                  {{ rep.label }}
                </button>
              }
            </div>
          </div>
        }
      </section>

      <!-- Explicación del reporte activo -->
      <div
        data-testid="reports-active-description"
        class="mb-4 rounded-xl border border-primary/20 bg-lightprimary/30 px-4 py-3 text-xs text-link flex items-start gap-2.5"
      >
        <app-icon name="info-circle" size="sm" class="text-primary shrink-0 mt-0.5"></app-icon>
        <div>
          <strong class="font-bold">{{ activeReportMeta().label }}:</strong>
          <span class="text-bodytext ml-1">{{ activeReportMeta().summary }}</span>
        </div>
      </div>

      <!-- Barra de Filtros en Vivo -->
      <section class="tecton-card p-3.5 mb-5 flex flex-wrap items-end gap-3 text-xs">
        @if (activeTab() === 'inventory-movements' || activeTab() === 'access' || activeTab() === 'coaches') {
          <div>
            <label for="reports-filter-from" class="font-semibold text-bodytext block mb-1">Desde</label>
            <input
              id="reports-filter-from"
              type="date"
              [ngModel]="fromDate()"
              (ngModelChange)="fromDate.set($event); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            />
          </div>
          <div>
            <label for="reports-filter-to" class="font-semibold text-bodytext block mb-1">Hasta</label>
            <input
              id="reports-filter-to"
              type="date"
              [ngModel]="toDate()"
              (ngModelChange)="toDate.set($event); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            />
          </div>
        }
        @if (activeTab() === 'access') {
          <div class="min-w-[220px] flex-1 max-w-xs">
            <span class="font-semibold text-bodytext block mb-1">Socio / Cliente</span>
            <app-searchable-select
              testId="reports-filter-customer"
              placeholder="Todos los socios"
              searchPlaceholder="Buscar socio por CI o nombre..."
              [compact]="true"
              [options]="customerOptions()"
              [value]="selectedCustomerId()"
              (valueChange)="selectedCustomerId.set($event); loadActiveTab()"
            ></app-searchable-select>
          </div>
          <div>
            <label for="reports-filter-from-hour" class="font-semibold text-bodytext block mb-1">Hora desde</label>
            <select
              id="reports-filter-from-hour"
              data-testid="reports-filter-from-hour"
              [ngModel]="fromHour()"
              (ngModelChange)="fromHour.set($event); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Cualquiera</option>
              @for (h of hoursOfDay; track h) {
                <option [value]="'' + h">{{ formatHour(h) }}</option>
              }
            </select>
          </div>
          <div>
            <label for="reports-filter-to-hour" class="font-semibold text-bodytext block mb-1">Hora hasta</label>
            <select
              id="reports-filter-to-hour"
              data-testid="reports-filter-to-hour"
              [ngModel]="toHour()"
              (ngModelChange)="toHour.set($event); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Cualquiera</option>
              @for (h of hoursOfDay; track h) {
                <option [value]="'' + h">{{ formatHour(h) }}</option>
              }
            </select>
          </div>
          <div>
            <label for="reports-filter-decision" class="font-semibold text-bodytext block mb-1">Estado</label>
            <select
              id="reports-filter-decision"
              data-testid="reports-filter-decision"
              [ngModel]="selectedDecision()"
              (ngModelChange)="selectedDecision.set($event); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todos los estados</option>
              @for (opt of decisionOptions; track opt.value) {
                <option [value]="opt.value">{{ opt.label }}</option>
              }
            </select>
          </div>
          @if (hasActiveAccessFilters()) {
            <button
              type="button"
              data-testid="reports-clear-filters-btn"
              (click)="clearAccessFilters()"
              class="px-3 py-1.5 rounded border border-border bg-surface-muted hover:border-primary text-xs font-semibold text-bodytext hover:text-link cursor-pointer"
            >
              Limpiar filtros
            </button>
          }
          @if (hourRangeError()) {
            <p class="w-full text-xs text-error font-semibold">
              La hora inicial no puede ser mayor que la hora final.
            </p>
          }
        }
        @if (activeTab() === 'coaches') {
          <div>
            <label for="reports-filter-coach" class="font-semibold text-bodytext block mb-1">Colaborador</label>
            <select
              id="reports-filter-coach"
              [ngModel]="selectedCoachId()"
              (ngModelChange)="selectedCoachId.set($event); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todos los colaboradores</option>
              @for (c of coachesList(); track c.id) {
                <option [value]="c.id">{{ c.fullName }}</option>
              }
            </select>
          </div>
        }
        @if (activeTab() === 'stock') {
          <div>
            <label for="rep-stock-cat" class="font-semibold text-bodytext block mb-1">Categoría</label>
            <select
              id="rep-stock-cat"
              data-testid="reports-stock-category"
              [ngModel]="invCategoryId()"
              (ngModelChange)="invCategoryId.set($event); stockPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todas las categorías</option>
              @for (cat of inventoryCategories(); track cat.id) {
                <option [value]="cat.id">{{ cat.code }} · {{ cat.name }}</option>
              }
            </select>
          </div>
          <div>
            <label for="rep-stock-nature" class="font-semibold text-bodytext block mb-1">Naturaleza</label>
            <select
              id="rep-stock-nature"
              data-testid="reports-stock-nature"
              [ngModel]="invNature()"
              (ngModelChange)="invNature.set($event); stockPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todas</option>
              @for (opt of natureOptions; track opt.value) {
                <option [value]="opt.value">{{ opt.label }}</option>
              }
            </select>
          </div>
          <label class="inline-flex items-center gap-2 cursor-pointer py-1.5 font-semibold text-link">
            <input
              type="checkbox"
              data-testid="reports-stock-low-only"
              [ngModel]="lowStockOnly()"
              (ngModelChange)="lowStockOnly.set(!!$event); stockPage.set(0); loadActiveTab()"
            />
            <span>Solo stock bajo o agotado</span>
          </label>
          <label class="inline-flex items-center gap-2 cursor-pointer py-1.5 font-semibold text-link">
            <input
              type="checkbox"
              data-testid="reports-stock-consolidated"
              [ngModel]="stockConsolidated()"
              (ngModelChange)="stockConsolidated.set(!!$event); stockPage.set(0); loadActiveTab()"
            />
            <span>Consolidado multi-sucursal</span>
          </label>
        }
        @if (activeTab() === 'inventory-lots') {
          <div>
            <label for="rep-lot-cat" class="font-semibold text-bodytext block mb-1">Categoría</label>
            <select
              id="rep-lot-cat"
              [ngModel]="invCategoryId()"
              (ngModelChange)="invCategoryId.set($event); lotsPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todas</option>
              @for (cat of inventoryCategories(); track cat.id) {
                <option [value]="cat.id">{{ cat.code }} · {{ cat.name }}</option>
              }
            </select>
          </div>
          <div>
            <label for="rep-lot-nature" class="font-semibold text-bodytext block mb-1">Naturaleza</label>
            <select
              id="rep-lot-nature"
              [ngModel]="invNature()"
              (ngModelChange)="invNature.set($event); lotsPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todas</option>
              @for (opt of natureOptions; track opt.value) {
                <option [value]="opt.value">{{ opt.label }}</option>
              }
            </select>
          </div>
          <div>
            <label for="rep-lot-status" class="font-semibold text-bodytext block mb-1">Estado Lote</label>
            <select
              id="rep-lot-status"
              [ngModel]="lotStatus()"
              (ngModelChange)="lotStatus.set($event); lotsPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todos</option>
              <option value="ACTIVE">Activos</option>
              <option value="EXPIRED">Vencidos</option>
              <option value="EXHAUSTED">Agotados</option>
              <option value="BLOCKED">Bloqueados</option>
            </select>
          </div>
          <div>
            <label for="rep-lot-days" class="font-semibold text-bodytext block mb-1">Por vencer en</label>
            <select
              id="rep-lot-days"
              data-testid="reports-lots-expiring-days"
              [ngModel]="expiringWithinDays()"
              (ngModelChange)="expiringWithinDays.set($event); lotsPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Cualquier fecha</option>
              <option value="30">Próximos 30 días</option>
              <option value="60">Próximos 60 días</option>
              <option value="90">Próximos 90 días</option>
            </select>
          </div>
          <label class="inline-flex items-center gap-2 cursor-pointer py-1.5 font-semibold text-error">
            <input
              type="checkbox"
              data-testid="reports-lots-expired-only"
              [ngModel]="expiredLotsOnly()"
              (ngModelChange)="expiredLotsOnly.set(!!$event); lotsPage.set(0); loadActiveTab()"
            />
            <span>Solo vencidos</span>
          </label>
        }
        @if (activeTab() === 'inventory-movements') {
          <div>
            <label for="rep-mov-cat" class="font-semibold text-bodytext block mb-1">Categoría</label>
            <select
              id="rep-mov-cat"
              [ngModel]="invCategoryId()"
              (ngModelChange)="invCategoryId.set($event); movPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todas</option>
              @for (cat of inventoryCategories(); track cat.id) {
                <option [value]="cat.id">{{ cat.code }} · {{ cat.name }}</option>
              }
            </select>
          </div>
          <div>
            <label for="rep-mov-nature" class="font-semibold text-bodytext block mb-1">Naturaleza</label>
            <select
              id="rep-mov-nature"
              [ngModel]="invNature()"
              (ngModelChange)="invNature.set($event); movPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todas</option>
              @for (opt of natureOptions; track opt.value) {
                <option [value]="opt.value">{{ opt.label }}</option>
              }
            </select>
          </div>
          <div>
            <label for="rep-mov-reason" class="font-semibold text-bodytext block mb-1">Motivo</label>
            <select
              id="rep-mov-reason"
              data-testid="reports-movements-reason"
              [ngModel]="movementReasonFilter()"
              (ngModelChange)="movementReasonFilter.set($event); movPage.set(0); loadActiveTab()"
              class="px-2.5 py-1.5 rounded border border-border bg-surface text-link"
            >
              <option value="">Todos los motivos</option>
              @for (opt of reasonOptions; track opt.value) {
                <option [value]="opt.value">{{ opt.label }}</option>
              }
            </select>
          </div>
        }
      </section>

      <!-- VISTA 1: ACCESOS Y AFLUENCIA -->
      @if (activeTab() === 'access') {
        @if (accessReport(); as r) {
          <section class="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-5">
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Total Marcaciones</span>
              <strong class="text-2xl font-bold text-primary">{{ r.totalCheckIns }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Permitidos / Gracia</span>
              <strong class="text-2xl font-bold text-success">{{ r.grantedCount + r.graceCount }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Denegados</span>
              <strong class="text-2xl font-bold text-error">{{ r.deniedCount }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Socios Únicos</span>
              <strong class="text-2xl font-bold text-link dark:text-white">{{ r.uniqueMembers }}</strong>
            </div>
          </section>

          <div class="grid grid-cols-1 xl:grid-cols-2 gap-5 mb-5">
            <app-interactive-bar-chart
              title="Tendencia Diaria de Accesos"
              [subtitle]="'Zona horaria: ' + r.timezone + ' (' + r.fromDate + ' → ' + r.toDate + ')'"
              [data]="accessChartData()"
              [series]="accessChartSeries"
            ></app-interactive-bar-chart>

            <app-interactive-bar-chart
              data-testid="reports-hourly-chart"
              title="Afluencia por Franja Horaria"
              [subtitle]="'Distribución por hora del día (' + r.timezone + ')'"
              [data]="hourlyChartData()"
              [series]="hourlyChartSeries"
            ></app-interactive-bar-chart>
          </div>

          <section class="tecton-card overflow-hidden">
            <div class="p-3.5 border-b border-border">
              <h3 class="text-sm font-bold text-link dark:text-white">Detalle de Marcaciones</h3>
            </div>
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-xs">
                <thead>
                  <tr class="border-b border-border bg-surface-muted text-[11px] uppercase text-bodytext">
                    <th class="px-3 py-2.5">Fecha / Hora</th>
                    <th class="px-3 py-2.5">Socio</th>
                    <th class="px-3 py-2.5">Credencial</th>
                    <th class="px-3 py-2.5">Decisión</th>
                    <th class="px-3 py-2.5">Observación</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-border">
                  @for (log of r.recentLogs; track log.id) {
                    <tr>
                      <td class="px-3 py-2 font-mono">{{ log.checkedInAt | date:'dd/MM/yyyy HH:mm' }}</td>
                      <td class="px-3 py-2 font-semibold">{{ log.customerName || 'Socio' }}</td>
                      <td class="px-3 py-2">{{ log.credentialTypeLabel || log.credentialType }}</td>
                      <td class="px-3 py-2">
                        <app-badge [color]="log.decision === 'DENIED' ? 'error' : log.decision === 'GRANTED' ? 'success' : 'warning'">
                          {{ log.decisionLabel || log.decision }}
                        </app-badge>
                      </td>
                      <td class="px-3 py-2 text-bodytext">{{ log.denialReasonLabel || log.denialReason || 'Ingreso registrado' }}</td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="5" class="px-4 py-6 text-center text-bodytext">Sin marcaciones en el rango seleccionado.</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </section>
        }
      }

      <!-- VISTA 2: COMISIONES DE COACHES -->
      @if (activeTab() === 'coaches') {
        @if (coachReport(); as c) {
          <section class="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-5">
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Sesiones / Ventas</span>
              <strong class="text-2xl font-bold text-primary">{{ c.totalEntries }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Total Bruto</span>
              <strong class="text-2xl font-bold text-link dark:text-white">Bs. {{ c.totalGrossAmount | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Pendiente por Pagar</span>
              <strong class="text-2xl font-bold text-warning">Bs. {{ c.pendingCommissionAmount | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Ya Liquidado</span>
              <strong class="text-2xl font-bold text-success">Bs. {{ c.paidCommissionAmount | number:'1.2-2' }}</strong>
            </div>
          </section>

          <div class="mb-5">
            <app-interactive-bar-chart
              title="Liquidación por Coach"
              subtitle="Comparativa entre comisiones pendientes y pagadas"
              [data]="coachChartData()"
              [series]="coachChartSeries"
              valuePrefix="Bs. "
              [decimals]="2"
            ></app-interactive-bar-chart>
          </div>

          <section class="tecton-card overflow-hidden">
            <div class="p-3.5 border-b border-border">
              <h3 class="text-sm font-bold text-link dark:text-white">Resumen Consolidado por Coach</h3>
            </div>
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-xs">
                <thead>
                  <tr class="border-b border-border bg-surface-muted text-[11px] uppercase text-bodytext">
                    <th class="px-3 py-2.5">Coach</th>
                    <th class="px-3 py-2.5">Registros</th>
                    <th class="px-3 py-2.5 text-right">Venta Bruta</th>
                    <th class="px-3 py-2.5 text-right">Pendiente</th>
                    <th class="px-3 py-2.5 text-right">Pagado</th>
                    <th class="px-3 py-2.5 text-right">Total Comisión</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-border">
                  @for (row of c.byCoach; track row.coachId) {
                    <tr>
                      <td class="px-3 py-2.5 font-bold">{{ row.coachName }}</td>
                      <td class="px-3 py-2.5">{{ row.entriesCount }}</td>
                      <td class="px-3 py-2.5 text-right font-mono">Bs. {{ row.grossAmount | number:'1.2-2' }}</td>
                      <td class="px-3 py-2.5 text-right font-mono text-warning">Bs. {{ row.pendingCommission | number:'1.2-2' }}</td>
                      <td class="px-3 py-2.5 text-right font-mono text-success">Bs. {{ row.paidCommission | number:'1.2-2' }}</td>
                      <td class="px-3 py-2.5 text-right font-mono font-bold text-primary">Bs. {{ row.totalCommission | number:'1.2-2' }}</td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="6" class="px-4 py-6 text-center text-bodytext">Sin liquidaciones en el período.</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </section>
        }
      }

      <!-- VISTA 3: STOCK DE PRODUCTOS -->
      @if (activeTab() === 'stock') {
        @if (stockReport(); as s) {
          <section class="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-5">
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Ítems en Sucursal</span>
              <strong class="text-2xl font-bold text-primary">{{ s.totalItems }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Stock Saludable</span>
              <strong class="text-2xl font-bold text-success">{{ s.healthyCount }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Stock Bajo / Crítico</span>
              <strong class="text-2xl font-bold text-warning">{{ s.lowStockCount + s.outOfStockCount }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Valorización Total</span>
              <strong class="text-2xl font-bold text-link dark:text-white">Bs. {{ s.totalInventoryValue | number:'1.2-2' }}</strong>
            </div>
          </section>

          <div class="mb-5">
            <app-interactive-bar-chart
              title="Top Ítems de Stock Actual"
              subtitle="Existencia física disponible en almacén"
              [data]="stockChartData()"
              [series]="stockChartSeries"
            ></app-interactive-bar-chart>
          </div>

          <section class="tecton-card overflow-hidden">
            <div class="p-3.5 border-b border-border">
              <h3 class="text-sm font-bold text-link dark:text-white">Existencias de Productos</h3>
            </div>
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-xs">
                <thead>
                  <tr class="border-b border-border bg-surface-muted text-[11px] uppercase text-bodytext">
                    <th class="px-3 py-2.5">Producto / Insumo</th>
                    <th class="px-3 py-2.5 text-right">Stock Actual</th>
                    <th class="px-3 py-2.5 text-right">Mínimo Alerta</th>
                    <th class="px-3 py-2.5 text-right">Valorizado</th>
                    <th class="px-3 py-2.5">Estado</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-border">
                  @for (item of pagedStockItems(); track item.inventoryItemId + (item.id || '')) {
                    <tr>
                      <td class="px-3 py-2.5">
                        <span class="font-mono text-[11px] text-primary block">{{ item.itemCode }}</span>
                        <span class="font-bold">{{ item.itemName }}</span>
                      </td>
                      <td class="px-3 py-2.5 text-right font-mono">{{ item.currentQuantity }} {{ item.unit }}</td>
                      <td class="px-3 py-2.5 text-right font-mono">{{ item.minStock }}</td>
                      <td class="px-3 py-2.5 text-right font-mono">Bs. {{ item.totalValue | number:'1.2-2' }}</td>
                      <td class="px-3 py-2.5">
                        <app-badge [color]="item.currentQuantity <= 0 ? 'error' : item.isLowStock ? 'warning' : 'success'">
                          {{ item.currentQuantity <= 0 ? 'Agotado' : item.isLowStock ? 'Stock Bajo' : 'Normal' }}
                        </app-badge>
                      </td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="5" class="px-4 py-6 text-center text-bodytext">No hay ítems coincidentes con el filtro actual.</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <div class="p-3 border-t border-border">
              <app-table-pagination
                [totalItems]="s.items.length"
                [page]="stockPage()"
                [pageSize]="reportPageSize()"
                testId="reports-stock-pagination"
                (pageChange)="stockPage.set($event)"
                (pageSizeChange)="reportPageSize.set($event); stockPage.set(0)"
              />
            </div>
          </section>
        }
      }

      <!-- VISTA 4: LOTES, VENCIMIENTOS Y COSTOS DUALES (PB-100 / ADR-0044) -->
      @if (activeTab() === 'inventory-lots') {
        @if (lotsReport(); as lr) {
          <section class="grid grid-cols-2 lg:grid-cols-4 gap-3 mb-5">
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Lotes Activos</span>
              <strong class="text-2xl font-bold text-primary">{{ lr.totalActiveLots }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Vencidos ({{ lr.expiredLotsCount }})</span>
              <strong class="text-2xl font-bold text-error">Bs. {{ lr.expiredValue | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Por Vencer ({{ lr.expiringSoonCount }})</span>
              <strong class="text-2xl font-bold text-warning">Bs. {{ lr.expiringSoonValue | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Val. Lote vs CPP</span>
              <strong class="text-lg font-bold text-link dark:text-white block">Bs. {{ lr.totalLotValuation | number:'1.2-2' }}</strong>
              <span class="text-[11px] text-bodytext">CPP: Bs. {{ lr.totalWacValuation | number:'1.2-2' }}</span>
            </div>
          </section>

          <section class="tecton-card overflow-hidden">
            <div class="p-3.5 border-b border-border">
              <h3 class="text-sm font-bold text-link dark:text-white">Comparativa Dual de Costos por Lote (Lote vs CPP)</h3>
            </div>
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-xs" data-testid="reports-lots-table">
                <thead>
                  <tr class="border-b border-border bg-surface-muted text-[11px] uppercase text-bodytext">
                    <th class="px-3 py-2.5">Artículo / Lote</th>
                    <th class="px-3 py-2.5">Vencimiento</th>
                    <th class="px-3 py-2.5 text-right">Stock</th>
                    <th class="px-3 py-2.5 text-right">Costo Lote</th>
                    <th class="px-3 py-2.5 text-right">Costo CPP</th>
                    <th class="px-3 py-2.5 text-right">Delta (Bs.)</th>
                    <th class="px-3 py-2.5">Semáforo</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-border">
                  @for (row of pagedLotRows(); track row.lotId) {
                    <tr>
                      <td class="px-3 py-2.5">
                        <span class="font-bold block">{{ row.itemCode }} · {{ row.itemName }}</span>
                        <span class="font-mono text-[11px] text-bodytext">Lote: {{ row.lotCode }}</span>
                      </td>
                      <td class="px-3 py-2.5 font-mono">
                        {{ row.expirationDate || 'Sin venc.' }}
                        @if (row.daysToExpiration !== undefined && row.daysToExpiration !== null) {
                          <span class="block text-[10px] text-bodytext">({{ row.daysToExpiration }} d)</span>
                        }
                      </td>
                      <td class="px-3 py-2.5 text-right font-mono">{{ row.currentQuantity }} {{ row.unit }}</td>
                      <td class="px-3 py-2.5 text-right font-mono font-semibold">Bs. {{ row.lotUnitCost | number:'1.2-2' }}</td>
                      <td class="px-3 py-2.5 text-right font-mono text-bodytext">Bs. {{ row.wacUnitCost | number:'1.2-2' }}</td>
                      <td
                        class="px-3 py-2.5 text-right font-mono font-bold"
                        [ngClass]="(row.lotTotalValue - row.wacTotalValue) >= 0 ? 'text-primary' : 'text-warning'"
                      >
                        {{ (row.lotTotalValue - row.wacTotalValue) >= 0 ? '+' : '' }}{{ (row.lotTotalValue - row.wacTotalValue) | number:'1.2-2' }}
                      </td>
                      <td class="px-3 py-2.5">
                        <app-badge [color]="getExpiryBadgeColor(row.expirySemaphore)">
                          {{ getExpiryLabel(row.expirySemaphore) }}
                        </app-badge>
                      </td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="7" class="px-4 py-6 text-center text-bodytext">No se encontraron lotes con los filtros actuales.</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <div class="p-3 border-t border-border">
              <app-table-pagination
                [totalItems]="lr.lots.length"
                [page]="lotsPage()"
                [pageSize]="reportPageSize()"
                testId="reports-lots-pagination"
                (pageChange)="lotsPage.set($event)"
                (pageSizeChange)="reportPageSize.set($event); lotsPage.set(0)"
              />
            </div>
          </section>
        }
      }

      <!-- VISTA 5: MOVIMIENTOS Y MERMAS (PB-100 / ADR-0044) -->
      @if (activeTab() === 'inventory-movements') {
        @if (movementsReport(); as mr) {
          <section class="grid grid-cols-2 lg:grid-cols-5 gap-3 mb-5">
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Compras</span>
              <strong class="text-lg font-bold text-success">Bs. {{ mr.purchasesTotalValue | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Ventas POS</span>
              <strong class="text-lg font-bold text-primary">Bs. {{ mr.posSalesTotalValue | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Consumo Operativo</span>
              <strong class="text-lg font-bold text-link dark:text-white">Bs. {{ mr.operationalConsumptionTotalValue | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Mermas / Vencidos</span>
              <strong class="text-lg font-bold text-error">Bs. {{ mr.wasteAndExpiredTotalValue | number:'1.2-2' }}</strong>
            </div>
            <div class="tecton-card p-3.5">
              <span class="text-[11px] uppercase font-semibold text-bodytext block">Ajustes Conteo</span>
              <strong class="text-lg font-bold text-warning">Bs. {{ mr.countAdjustmentNetValue | number:'1.2-2' }}</strong>
            </div>
          </section>

          <div class="mb-5">
            <app-interactive-bar-chart
              title="Desglose Valorizado de Movimientos"
              subtitle="Totales en Bs. según categoría operativa en el período"
              [data]="movementsChartData()"
              [series]="movementsChartSeries"
              valuePrefix="Bs. "
              [decimals]="2"
            ></app-interactive-bar-chart>
          </div>

          <section class="tecton-card overflow-hidden">
            <div class="p-3.5 border-b border-border">
              <h3 class="text-sm font-bold text-link dark:text-white">Detalle de Movimientos Valorizados</h3>
            </div>
            <div class="overflow-x-auto">
              <table class="w-full text-left border-collapse text-xs" data-testid="reports-movements-table">
                <thead>
                  <tr class="border-b border-border bg-surface-muted text-[11px] uppercase text-bodytext">
                    <th class="px-3 py-2.5">Fecha</th>
                    <th class="px-3 py-2.5">Artículo</th>
                    <th class="px-3 py-2.5">Tipo / Motivo</th>
                    <th class="px-3 py-2.5 text-right">Cantidad</th>
                    <th class="px-3 py-2.5 text-right">Valor (Bs.)</th>
                    <th class="px-3 py-2.5">Notas</th>
                  </tr>
                </thead>
                <tbody class="divide-y divide-border">
                  @for (row of pagedMovementRows(); track row.movementId) {
                    <tr>
                      <td class="px-3 py-2.5 font-mono whitespace-nowrap">{{ row.movementDate | date:'dd/MM/yyyy HH:mm' }}</td>
                      <td class="px-3 py-2.5">
                        <span class="font-bold block">{{ row.itemCode }} · {{ row.itemName }}</span>
                        @if (row.lotCode) {
                          <span class="text-[10px] font-mono text-bodytext">Lote: {{ row.lotCode }}</span>
                        }
                      </td>
                      <td class="px-3 py-2.5">
                        <span class="font-semibold block">{{ row.movementType }}</span>
                        @if (row.movementReason) {
                          <span class="text-[10px] text-bodytext">{{ row.movementReason }}</span>
                        }
                      </td>
                      <td class="px-3 py-2.5 text-right font-mono">{{ row.quantity }} {{ row.unit }}</td>
                      <td class="px-3 py-2.5 text-right font-mono font-semibold">Bs. {{ row.totalCost | number:'1.2-2' }}</td>
                      <td class="px-3 py-2.5 text-bodytext">{{ row.notes || '—' }}</td>
                    </tr>
                  } @empty {
                    <tr>
                      <td colspan="6" class="px-4 py-6 text-center text-bodytext">Sin movimientos en el período seleccionado.</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
            <div class="p-3 border-t border-border">
              <app-table-pagination
                [totalItems]="mr.movements.length"
                [page]="movPage()"
                [pageSize]="reportPageSize()"
                testId="reports-movements-pagination"
                (pageChange)="movPage.set($event)"
                (pageSizeChange)="reportPageSize.set($event); movPage.set(0)"
              />
            </div>
          </section>
        }
      }
    </app-page-wrapper>
  `,
})
export class ReportsComponent implements OnInit {
  private readonly reportsService = inject(ReportsService);
  private readonly staffService = inject(StaffService);
  private readonly inventoryService = inject(InventoryService, { optional: true });
  private readonly customerService = inject(CustomerService, { optional: true });
  private readonly branchContextService = inject(BranchContextService);
  private readonly companyService = inject(CompanyService, { optional: true });
  private readonly reportingService = inject(ReportingService, { optional: true });
  private readonly reportPrintService = inject(ReportPrintService, { optional: true });

  readonly reportModules = REPORT_MODULES;
  readonly hoursOfDay = HOURS_OF_DAY;
  readonly decisionOptions = DECISION_OPTIONS;
  readonly natureOptions = INVENTORY_NATURE_OPTIONS;
  readonly reasonOptions = MOVEMENT_REASON_OPTIONS;

  readonly activeTab = signal<ReportTabId>('access');
  readonly fromDate = signal<string>(new Date(Date.now() - 13 * 86400000).toISOString().slice(0, 10));
  readonly toDate = signal<string>(new Date().toISOString().slice(0, 10));
  readonly selectedCustomerId = signal<string>('');
  readonly fromHour = signal<string>('');
  readonly toHour = signal<string>('');
  readonly selectedDecision = signal<AccessDecision | ''>('');
  readonly selectedCoachId = signal<string>('');
  readonly lowStockOnly = signal<boolean>(false);
  readonly stockConsolidated = signal<boolean>(false);
  readonly invCategoryId = signal<string>('');
  readonly invNature = signal<InventoryItemNature | ''>('');
  readonly lotStatus = signal<InventoryLotStatus | ''>('');
  readonly expiringWithinDays = signal<string>('');
  readonly expiredLotsOnly = signal<boolean>(false);
  readonly movementReasonFilter = signal<MovementReason | ''>('');
  readonly reportPageSize = signal<number>(20);
  readonly stockPage = signal<number>(0);
  readonly lotsPage = signal<number>(0);
  readonly movPage = signal<number>(0);

  readonly coachesList = signal<StaffMemberDto[]>([]);
  readonly inventoryCategories = signal<InventoryCategoryDto[]>([]);
  readonly customersDirectory = signal<CustomerDirectoryItemDto[]>([]);
  readonly accessReport = signal<AccessReportDto | null>(null);
  readonly coachReport = signal<CoachCommissionsReportDto | null>(null);
  readonly stockReport = signal<StockReportDto | null>(null);
  readonly lotsReport = signal<InventoryLotReportDto | null>(null);
  readonly movementsReport = signal<InventoryMovementReportDto | null>(null);

  readonly pagedStockItems = computed(() => {
    const items = this.stockReport()?.items ?? [];
    const start = this.stockPage() * this.reportPageSize();
    return items.slice(start, start + this.reportPageSize());
  });
  readonly pagedLotRows = computed(() => {
    const rows = this.lotsReport()?.lots ?? [];
    const start = this.lotsPage() * this.reportPageSize();
    return rows.slice(start, start + this.reportPageSize());
  });
  readonly pagedMovementRows = computed(() => {
    const rows = this.movementsReport()?.movements ?? [];
    const start = this.movPage() * this.reportPageSize();
    return rows.slice(start, start + this.reportPageSize());
  });

  readonly activeReportMeta = computed<ReportDefinition>(() => {
    const tab = this.activeTab();
    for (const mod of this.reportModules) {
      const found = mod.reports.find((r) => r.id === tab);
      if (found) return found;
    }
    return this.reportModules[0].reports[0];
  });

  readonly customerOptions = computed<SearchableSelectOption[]>(() =>
    this.customersDirectory().map((c) => ({
      value: c.id,
      label: c.fullName,
      code: c.documentNumber || undefined,
    }))
  );

  readonly hourRangeError = computed<boolean>(() => {
    const f = this.fromHour();
    const t = this.toHour();
    return f !== '' && t !== '' && Number(f) > Number(t);
  });

  readonly hasActiveAccessFilters = computed<boolean>(
    () =>
      Boolean(this.selectedCustomerId()) ||
      this.fromHour() !== '' ||
      this.toHour() !== '' ||
      Boolean(this.selectedDecision())
  );

  readonly accessChartSeries: BarChartSeries[] = [
    { key: 'granted', label: 'Permitidos', colorClass: 'fill-emerald-500', dotClass: 'bg-emerald-500' },
    { key: 'denied', label: 'Denegados', colorClass: 'fill-rose-500', dotClass: 'bg-rose-500' },
  ];
  readonly hourlyChartSeries: BarChartSeries[] = [
    { key: 'count', label: 'Marcaciones', colorClass: 'fill-primary', dotClass: 'bg-primary' },
  ];
  readonly coachChartSeries: BarChartSeries[] = [
    { key: 'pending', label: 'Pendiente', colorClass: 'fill-amber-500', dotClass: 'bg-amber-500' },
    { key: 'paid', label: 'Pagado', colorClass: 'fill-emerald-500', dotClass: 'bg-emerald-500' },
  ];
  readonly stockChartSeries: BarChartSeries[] = [
    { key: 'qty', label: 'Cantidad Disponible', colorClass: 'fill-primary', dotClass: 'bg-primary' },
  ];
  readonly movementsChartSeries: BarChartSeries[] = [
    { key: 'amount', label: 'Valor (Bs.)', colorClass: 'fill-primary', dotClass: 'bg-primary' },
  ];

  readonly movementsChartData = computed<BarChartPoint[]>(() => {
    const mr = this.movementsReport();
    if (!mr) return [];
    return [
      { label: 'Compras', values: { amount: mr.purchasesTotalValue } },
      { label: 'Ventas POS', values: { amount: mr.posSalesTotalValue } },
      { label: 'Consumo', values: { amount: mr.operationalConsumptionTotalValue } },
      { label: 'Mermas', values: { amount: mr.wasteAndExpiredTotalValue } },
      { label: 'Conteo', values: { amount: Math.abs(mr.countAdjustmentNetValue) } },
    ];
  });

  readonly accessChartData = computed<BarChartPoint[]>(() =>
    (this.accessReport()?.dailySeries ?? []).map((d) => ({
      label: d.date.slice(5),
      values: { granted: d.granted + d.grace, denied: d.denied },
    }))
  );

  readonly hourlyChartData = computed<BarChartPoint[]>(() =>
    (this.accessReport()?.hourlyDistribution ?? []).map((h) => ({
      label: `${String(h.hour).padStart(2, '0')}h`,
      values: { count: h.count },
    }))
  );

  readonly coachChartData = computed<BarChartPoint[]>(() =>
    (this.coachReport()?.byCoach ?? []).map((c) => ({
      label: c.coachName.split(' ').slice(0, 2).join(' '),
      values: { pending: c.pendingCommission, paid: c.paidCommission },
    }))
  );

  readonly stockChartData = computed<BarChartPoint[]>(() =>
    (this.stockReport()?.items ?? []).slice(0, 10).map((s) => ({
      label: s.itemName.slice(0, 12),
      values: { qty: s.currentQuantity },
    }))
  );

  ngOnInit(): void {
    const branchId = this.branchContextService.activeBranchId() || null;
    this.staffService.listStaff({ branchId }).subscribe({
      next: (list) => this.coachesList.set(list ?? []),
      error: () => undefined,
    });
    this.customerService?.loadDirectory?.()?.subscribe({
      next: (list) => this.customersDirectory.set(list ?? []),
      error: () => undefined,
    });
    this.inventoryService?.loadCategories?.(true)?.subscribe({
      next: (cats) => this.inventoryCategories.set(cats ?? []),
      error: () => undefined,
    });
    this.loadActiveTab();
  }

  getExpiryBadgeColor(semaphore: string): UiBadgeColor {
    switch (semaphore) {
      case 'EXPIRED':
        return 'error';
      case 'WARNING':
        return 'warning';
      case 'OK':
        return 'success';
      default:
        return 'neutral';
    }
  }

  getExpiryLabel(semaphore: string): string {
    switch (semaphore) {
      case 'EXPIRED':
        return 'Vencido';
      case 'WARNING':
        return 'Por vencer';
      case 'OK':
        return 'Vigente';
      default:
        return 'Sin vencimiento';
    }
  }

  formatHour(hour: number): string {
    return `${String(hour).padStart(2, '0')}:00`;
  }

  clearAccessFilters(): void {
    this.selectedCustomerId.set('');
    this.fromHour.set('');
    this.toHour.set('');
    this.selectedDecision.set('');
    this.loadActiveTab();
  }

  switchTab(tab: ReportTabId): void {
    this.activeTab.set(tab);
    this.loadActiveTab();
  }

  loadActiveTab(): void {
    const branchId = this.branchContextService.activeBranchId() || null;
    const tab = this.activeTab();
    if (tab === 'access') {
      if (this.hourRangeError()) {
        return;
      }
      const filters: AccessReportFilterParams = {};
      if (this.selectedCustomerId()) filters.customerId = this.selectedCustomerId();
      if (this.fromHour() !== '') filters.fromHour = Number(this.fromHour());
      if (this.toHour() !== '') filters.toHour = Number(this.toHour());
      if (this.selectedDecision()) filters.decision = this.selectedDecision() as AccessDecision;
      const hasFilters = Object.keys(filters).length > 0;
      const call$ = hasFilters
        ? this.reportsService.getAccessReport(branchId, this.fromDate(), this.toDate(), filters)
        : this.reportsService.getAccessReport(branchId, this.fromDate(), this.toDate());
      call$.subscribe({
        next: (res) => this.accessReport.set(res),
      });
      return;
    }
    if (tab === 'coaches') {
      this.reportsService
        .getCoachCommissionsReport(
          branchId,
          this.selectedCoachId() || null,
          this.fromDate(),
          this.toDate()
        )
        .subscribe({
          next: (res) => this.coachReport.set(res),
        });
      return;
    }
    if (tab === 'inventory-lots') {
      this.reportsService
        .getInventoryLotsReport({
          branchId,
          categoryId: this.invCategoryId() || null,
          itemNature: this.invNature() || null,
          status: this.lotStatus() || null,
          expiringWithinDays: this.expiringWithinDays() ? Number(this.expiringWithinDays()) : null,
          expiredOnly: this.expiredLotsOnly(),
        })
        .subscribe({
          next: (res) => this.lotsReport.set(res),
        });
      return;
    }
    if (tab === 'inventory-movements') {
      this.reportsService
        .getInventoryMovementsReport({
          branchId,
          from: this.fromDate(),
          to: this.toDate(),
          categoryId: this.invCategoryId() || null,
          itemNature: this.invNature() || null,
          movementReason: this.movementReasonFilter() || null,
        })
        .subscribe({
          next: (res) => this.movementsReport.set(res),
        });
      return;
    }
    const hasExtraStockFilters =
      Boolean(this.invCategoryId()) || Boolean(this.invNature()) || this.stockConsolidated();
    const stock$ = hasExtraStockFilters
      ? this.reportsService.getStockReport({
          branchId,
          categoryId: this.invCategoryId() || null,
          itemNature: this.invNature() || null,
          lowStockOnly: this.lowStockOnly(),
          consolidated: this.stockConsolidated(),
        })
      : this.reportsService.getStockReport(branchId, this.lowStockOnly());
    stock$.subscribe({
      next: (res) => this.stockReport.set(res),
    });
  }

  printActiveReport(): void {
    if (typeof window === 'undefined') return;
    const branch =
      typeof this.branchContextService.activeBranch === 'function'
        ? this.branchContextService.activeBranch()
        : null;
    const branchId = this.branchContextService.activeBranchId?.() || branch?.id || undefined;
    const branchName = branch?.name || 'Sucursal activa';
    const tab = this.activeTab();
    let payload: PrintableReportPayload;
    let kpis: { label: string; value: string }[] = [];

    if (tab === 'access') {
      const r = this.accessReport();
      kpis = [
        { label: 'Check-Ins', value: String(r?.totalCheckIns ?? 0) },
        { label: 'Permitidos', value: String(r?.grantedCount ?? 0) },
        { label: 'En Gracia', value: String(r?.graceCount ?? 0) },
        { label: 'Denegados', value: String(r?.deniedCount ?? 0) },
      ];
      payload = {
        title: 'Reporte de Accesos y Afluencia',
        subtitle: `${branchName} · Rango ${this.fromDate()} a ${this.toDate()}`,
        columns: ['Fecha / Hora', 'Socio', 'Credencial', 'Decisión', 'Detalle'],
        rows: (r?.recentLogs ?? []).map((l) => [
          l.checkedInAt,
          l.customerName || 'Socio',
          l.credentialTypeLabel || l.credentialType,
          l.decisionLabel || l.decision,
          l.denialReasonLabel || l.denialReason || 'Ingreso registrado',
        ]),
      };
    } else if (tab === 'coaches') {
      const c = this.coachReport();
      kpis = [
        { label: 'Registros', value: String(c?.totalEntries ?? 0) },
        { label: 'Venta Bruta', value: `Bs. ${(c?.totalGrossAmount ?? 0).toFixed(2)}` },
        { label: 'Comisión Total', value: `Bs. ${(c?.totalCommissionAmount ?? 0).toFixed(2)}` },
        { label: 'Pendiente Pago', value: `Bs. ${(c?.pendingCommissionAmount ?? 0).toFixed(2)}` },
      ];
      payload = {
        title: 'Liquidación de Comisiones por Coach',
        subtitle: `${branchName} · Rango ${this.fromDate()} a ${this.toDate()}`,
        columns: ['Coach', 'Registros', 'Bruto (Bs.)', 'Pendiente (Bs.)', 'Pagado (Bs.)', 'Total (Bs.)'],
        rows: (c?.byCoach ?? []).map((row) => [
          row.coachName,
          String(row.entriesCount),
          row.grossAmount.toFixed(2),
          row.pendingCommission.toFixed(2),
          row.paidCommission.toFixed(2),
          row.totalCommission.toFixed(2),
        ]),
      };
    } else if (tab === 'inventory-lots') {
      const lr = this.lotsReport();
      kpis = [
        { label: 'Lotes Activos', value: String(lr?.totalActiveLots ?? 0) },
        { label: 'Vencidos (Bs.)', value: (lr?.expiredValue ?? 0).toFixed(2) },
        { label: 'Por Vencer (Bs.)', value: (lr?.expiringSoonValue ?? 0).toFixed(2) },
        { label: 'Val. Lote / CPP', value: `${(lr?.totalLotValuation ?? 0).toFixed(2)} / ${(lr?.totalWacValuation ?? 0).toFixed(2)}` },
      ];
      payload = {
        title: 'Reporte de Lotes, Vencimientos y Costos Duales',
        subtitle: branchName,
        columns: ['Artículo', 'Lote', 'Vencimiento', 'Cantidad', 'Costo Lote', 'Costo CPP', 'Estado'],
        rows: (lr?.lots ?? []).map((row) => [
          `${row.itemCode} · ${row.itemName}`,
          row.lotCode,
          row.expirationDate || 'Sin venc.',
          `${row.currentQuantity} ${row.unit}`,
          row.lotUnitCost.toFixed(2),
          row.wacUnitCost.toFixed(2),
          this.getExpiryLabel(row.expirySemaphore),
        ]),
      };
    } else if (tab === 'inventory-movements') {
      const mr = this.movementsReport();
      kpis = [
        { label: 'Compras (Bs.)', value: (mr?.purchasesTotalValue ?? 0).toFixed(2) },
        { label: 'Ventas POS (Bs.)', value: (mr?.posSalesTotalValue ?? 0).toFixed(2) },
        { label: 'Consumo Op. (Bs.)', value: (mr?.operationalConsumptionTotalValue ?? 0).toFixed(2) },
        { label: 'Mermas (Bs.)', value: (mr?.wasteAndExpiredTotalValue ?? 0).toFixed(2) },
      ];
      payload = {
        title: 'Reporte de Movimientos y Mermas de Inventario',
        subtitle: `${branchName} · Rango ${this.fromDate()} a ${this.toDate()}`,
        columns: ['Fecha', 'Artículo', 'Tipo', 'Motivo', 'Cantidad', 'Valor (Bs.)'],
        rows: (mr?.movements ?? []).map((row) => [
          row.movementDate,
          `${row.itemCode} · ${row.itemName}`,
          row.movementType,
          row.movementReason || '—',
          `${row.quantity} ${row.unit}`,
          row.totalCost.toFixed(2),
        ]),
      };
    } else {
      const s = this.stockReport();
      kpis = [
        { label: 'Total Ítems', value: String(s?.totalItems ?? 0) },
        { label: 'Saludable', value: String(s?.healthyCount ?? 0) },
        { label: 'Stock Bajo', value: String(s?.lowStockCount ?? 0) },
        { label: 'Valorizado', value: `Bs. ${(s?.totalInventoryValue ?? 0).toFixed(2)}` },
      ];
      payload = {
        title: 'Reporte de Existencias y Valorización de Inventario',
        subtitle: `${this.stockConsolidated() ? 'Consolidado Multi-Sucursal' : branchName}${this.lowStockOnly() ? ' · Solo stock bajo/agotado' : ''}`,
        columns: ['Código', 'Artículo', 'Cantidad', 'Unidad', 'Mínimo', 'Valor (Bs.)'],
        rows: (s?.items ?? []).map((i) => [
          i.itemCode,
          i.itemName,
          String(i.currentQuantity),
          i.unit,
          String(i.minStock),
          i.totalValue.toFixed(2),
        ]),
      };
    }

    if (
      this.reportPrintService &&
      typeof this.reportPrintService.printDocument === 'function' &&
      typeof this.reportPrintService.buildAnalyticsTableData === 'function'
    ) {
      const runPrint = (tpl: ReportTemplate) => {
        const company = this.companyService?.printableCompany?.() ?? null;
        const data = this.reportPrintService!.buildAnalyticsTableData({
          reportTitle: payload.title,
          reportSubtitle: payload.subtitle,
          columns: payload.columns,
          rows: payload.rows,
          kpis,
          company,
          branch,
        });
        void this.reportPrintService!.printDocument(
          tpl,
          data as unknown as Record<string, unknown>,
          payload.title
        );
      };

      if (this.reportingService && typeof this.reportingService.resolveTemplate === 'function') {
        this.reportingService.resolveTemplate('REPORTS', 'ANALYTICS_TABLE', branchId).subscribe({
          next: (tpl) => runPrint(tpl || FALLBACK_ANALYTICS_TABLE_TEMPLATE),
          error: () => runPrint(FALLBACK_ANALYTICS_TABLE_TEMPLATE),
        });
      } else {
        runPrint(FALLBACK_ANALYTICS_TABLE_TEMPLATE);
      }
      return;
    }

    const html = buildPrintableReportHtml(payload);
    const win = window.open('', '_blank', 'width=960,height=720');
    if (!win) {
      window.print();
      return;
    }
    win.document.open();
    win.document.write(html);
    win.document.close();
    win.focus();
    win.print();
  }
}

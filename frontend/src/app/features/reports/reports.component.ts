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
  StockReportDto,
} from '../../core/models/reports.models';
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
} from '../../shared/components/ui';

type ReportTabId = 'access' | 'coaches' | 'stock';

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
        label: 'Stock Actual de Inventario',
        testId: 'reports-tab-stock',
        summary:
          'Consulta existencias reales, costos promedio y valorización de almacén e inventario por sucursal (independiente del catálogo comercial de venta). Sirve para anticipar reposiciones y controlar insumos con stock mínimo o agotado.',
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
        @if (activeTab() !== 'stock') {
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
          <label class="inline-flex items-center gap-2 cursor-pointer py-1.5 font-semibold text-link">
            <input
              type="checkbox"
              [ngModel]="lowStockOnly()"
              (ngModelChange)="lowStockOnly.set(!!$event); loadActiveTab()"
            />
            <span>Mostrar solo stock bajo o agotado</span>
          </label>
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
                  @for (item of s.items; track item.id) {
                    <tr>
                      <td class="px-3 py-2.5 font-bold">{{ item.ingredientName }}</td>
                      <td class="px-3 py-2.5 text-right font-mono">{{ item.currentQuantity }} {{ item.unitOfMeasure }}</td>
                      <td class="px-3 py-2.5 text-right font-mono">{{ item.minStockAlert }}</td>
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
          </section>
        }
      }
    </app-page-wrapper>
  `,
})
export class ReportsComponent implements OnInit {
  private readonly reportsService = inject(ReportsService);
  private readonly staffService = inject(StaffService);
  private readonly customerService = inject(CustomerService, { optional: true });
  private readonly branchContextService = inject(BranchContextService);
  private readonly companyService = inject(CompanyService, { optional: true });
  private readonly reportingService = inject(ReportingService, { optional: true });
  private readonly reportPrintService = inject(ReportPrintService, { optional: true });

  readonly reportModules = REPORT_MODULES;
  readonly hoursOfDay = HOURS_OF_DAY;
  readonly decisionOptions = DECISION_OPTIONS;

  readonly activeTab = signal<ReportTabId>('access');
  readonly fromDate = signal<string>(new Date(Date.now() - 13 * 86400000).toISOString().slice(0, 10));
  readonly toDate = signal<string>(new Date().toISOString().slice(0, 10));
  readonly selectedCustomerId = signal<string>('');
  readonly fromHour = signal<string>('');
  readonly toHour = signal<string>('');
  readonly selectedDecision = signal<AccessDecision | ''>('');
  readonly selectedCoachId = signal<string>('');
  readonly lowStockOnly = signal<boolean>(false);

  readonly coachesList = signal<StaffMemberDto[]>([]);
  readonly customersDirectory = signal<CustomerDirectoryItemDto[]>([]);
  readonly accessReport = signal<AccessReportDto | null>(null);
  readonly coachReport = signal<CoachCommissionsReportDto | null>(null);
  readonly stockReport = signal<StockReportDto | null>(null);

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
      label: s.ingredientName.slice(0, 12),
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
    this.loadActiveTab();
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
    this.reportsService.getStockReport(branchId, this.lowStockOnly()).subscribe({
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
    } else {
      const s = this.stockReport();
      kpis = [
        { label: 'Total Ítems', value: String(s?.totalItems ?? 0) },
        { label: 'Saludable', value: String(s?.healthyCount ?? 0) },
        { label: 'Stock Bajo', value: String(s?.lowStockCount ?? 0) },
        { label: 'Valorizado', value: `Bs. ${(s?.totalInventoryValue ?? 0).toFixed(2)}` },
      ];
      payload = {
        title: 'Reporte de Stock Actual de Inventario',
        subtitle: `${branchName}${this.lowStockOnly() ? ' · Solo stock bajo/agotado' : ''}`,
        columns: ['Ítem', 'Cantidad', 'Unidad', 'Mínimo Alerta', 'Valor (Bs.)'],
        rows: (s?.items ?? []).map((i) => [
          i.ingredientName,
          String(i.currentQuantity),
          i.unitOfMeasure,
          String(i.minStockAlert),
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
        const company = this.companyService?.currentCompany?.() ?? null;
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

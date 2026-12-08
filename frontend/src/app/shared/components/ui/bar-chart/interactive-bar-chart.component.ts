import { CommonModule } from '@angular/common';
import { Component, computed, input, signal } from '@angular/core';

export interface BarChartSeries {
  key: string;
  label: string;
  colorClass: string;
  dotClass: string;
}

export interface BarChartPoint {
  label: string;
  values: Record<string, number>;
}

@Component({
  selector: 'app-interactive-bar-chart',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="tecton-card p-4 space-y-3 print:shadow-none print:border-slate-300">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div>
          @if (title()) {
            <h3 class="text-sm font-bold text-link dark:text-white">{{ title() }}</h3>
          }
          @if (subtitle()) {
            <p class="text-[11px] text-bodytext dark:text-darklink">{{ subtitle() }}</p>
          }
        </div>
        @if (series().length > 0) {
          <div class="flex flex-wrap items-center gap-3 text-[11px]">
            @for (s of series(); track s.key) {
              <span class="inline-flex items-center gap-1.5 text-bodytext dark:text-darklink font-medium">
                <span class="w-2.5 h-2.5 rounded-xs" [class]="s.dotClass"></span>
                <span>{{ s.label }}</span>
              </span>
            }
          </div>
        }
      </div>

      @if (data().length === 0 || series().length === 0) {
        <div
          data-testid="interactive-chart-empty"
          class="py-8 text-center text-xs text-bodytext dark:text-darklink bg-surface-muted/50 rounded-lg border border-dashed border-border"
        >
          Sin datos suficientes para graficar en el rango seleccionado.
        </div>
      } @else {
        <div class="relative">
          <svg
            [attr.viewBox]="'0 0 ' + viewBoxWidth() + ' ' + svgHeight"
            class="w-full h-56 overflow-visible select-none"
            role="img"
            [attr.aria-label]="title() || 'Gráfico de barras'"
          >
            <!-- Líneas guía horizontales -->
            @for (grid of gridLines(); track grid.y) {
              <g>
                <line
                  [attr.x1]="padLeft"
                  [attr.y1]="grid.y"
                  [attr.x2]="viewBoxWidth() - padRight"
                  [attr.y2]="grid.y"
                  class="stroke-border/60 dark:stroke-darkborder"
                  stroke-dasharray="3 3"
                  stroke-width="1"
                />
                <text
                  [attr.x]="padLeft - 6"
                  [attr.y]="grid.y + 3"
                  text-anchor="end"
                  class="fill-bodytext dark:fill-darklink text-[10px]"
                >
                  {{ grid.valueLabel }}
                </text>
              </g>
            }

            <!-- Grupos de barras -->
            @for (group of layoutGroups(); track group.index) {
              <g
                [attr.data-testid]="'chart-group-' + group.index"
                tabindex="0"
                class="cursor-pointer focus:outline-none"
                (mouseenter)="activeIndex.set(group.index)"
                (focus)="activeIndex.set(group.index)"
                (click)="activeIndex.set(group.index)"
              >
                <rect
                  [attr.x]="group.x"
                  [attr.y]="padTop"
                  [attr.width]="group.width"
                  [attr.height]="plotHeight"
                  rx="4"
                  [class]="activeIndex() === group.index ? 'fill-primary/10' : 'fill-transparent'"
                />

                @for (bar of group.bars; track bar.seriesKey) {
                  <rect
                    [attr.x]="bar.x"
                    [attr.y]="bar.y"
                    [attr.width]="bar.width"
                    [attr.height]="bar.height"
                    rx="3"
                    [class]="bar.colorClass + ' transition-opacity duration-150'"
                    [class.opacity-95]="activeIndex() === null || activeIndex() === group.index"
                    [class.opacity-50]="activeIndex() !== null && activeIndex() !== group.index"
                  />
                }

                <text
                  [attr.x]="group.x + group.width / 2"
                  [attr.y]="svgHeight - 8"
                  text-anchor="middle"
                  class="fill-bodytext dark:fill-darklink text-[10px] font-medium"
                >
                  {{ group.label }}
                </text>
              </g>
            }
          </svg>

          @if (activePoint(); as active) {
            <div
              data-testid="chart-active-tooltip"
              class="mt-2 p-2.5 rounded-lg bg-surface-muted border border-border flex flex-wrap items-center justify-between gap-2 text-xs"
            >
              <strong class="text-link dark:text-white">{{ active.label }}</strong>
              <div class="flex flex-wrap items-center gap-3">
                @for (s of series(); track s.key) {
                  <span class="inline-flex items-center gap-1.5">
                    <span class="w-2 h-2 rounded-xs" [class]="s.dotClass"></span>
                    <span class="text-bodytext dark:text-darklink">{{ s.label }}:</span>
                    <strong class="font-mono text-link dark:text-white">
                      {{ formatValue(active.values[s.key] || 0) }}
                    </strong>
                  </span>
                }
              </div>
            </div>
          }
        </div>
      }
    </div>
  `,
})
export class InteractiveBarChartComponent {
  readonly title = input<string>('');
  readonly subtitle = input<string>('');
  readonly data = input<BarChartPoint[]>([]);
  readonly series = input<BarChartSeries[]>([]);
  readonly valuePrefix = input<string>('');
  readonly decimals = input<number>(0);

  readonly activeIndex = signal<number | null>(null);

  readonly svgHeight = 220;
  readonly padTop = 14;
  readonly padBottom = 26;
  readonly padLeft = 42;
  readonly padRight = 14;
  readonly plotHeight = this.svgHeight - this.padTop - this.padBottom;

  readonly maxValue = computed<number>(() => {
    let max = 0;
    const pts = this.data();
    const sers = this.series();
    for (const pt of pts) {
      for (const s of sers) {
        const val = Number(pt.values[s.key] ?? 0);
        if (Number.isFinite(val) && val > max) {
          max = val;
        }
      }
    }
    return max > 0 ? max : 10;
  });

  readonly viewBoxWidth = computed<number>(() => {
    return Math.max(460, this.data().length * 64 + this.padLeft + this.padRight);
  });

  readonly gridLines = computed(() => {
    const max = this.maxValue();
    return [0, 0.25, 0.5, 0.75, 1].map((ratio) => {
      const value = max * ratio;
      const y = this.padTop + this.plotHeight * (1 - ratio);
      return {
        y,
        valueLabel: this.formatShort(value),
      };
    });
  });

  readonly layoutGroups = computed(() => {
    const pts = this.data();
    const sers = this.series();
    const totalWidth = this.viewBoxWidth() - this.padLeft - this.padRight;
    const groupWidth = pts.length > 0 ? totalWidth / pts.length : totalWidth;
    const innerPad = Math.min(10, groupWidth * 0.16);
    const usableGroupWidth = Math.max(12, groupWidth - innerPad * 2);
    const seriesCount = Math.max(1, sers.length);
    const barGap = seriesCount > 1 ? 3 : 0;
    const barWidth = Math.max(
      6,
      (usableGroupWidth - barGap * (seriesCount - 1)) / seriesCount
    );
    const max = this.maxValue();

    return pts.map((pt, index) => {
      const x = this.padLeft + index * groupWidth;
      const bars = sers.map((s, sIdx) => {
        const rawVal = Math.max(0, Number(pt.values[s.key] ?? 0));
        const height = rawVal > 0 ? Math.max(3, (rawVal / max) * this.plotHeight) : 2;
        const barX = x + innerPad + sIdx * (barWidth + barGap);
        const barY = this.padTop + this.plotHeight - height;
        return {
          seriesKey: s.key,
          colorClass: s.colorClass,
          x: barX,
          y: barY,
          width: barWidth,
          height,
        };
      });

      return {
        index,
        label: pt.label,
        x,
        width: groupWidth,
        bars,
      };
    });
  });

  readonly activePoint = computed<BarChartPoint | null>(() => {
    const idx = this.activeIndex();
    const pts = this.data();
    if (idx === null || idx < 0 || idx >= pts.length) {
      return pts.length > 0 ? pts[0] : null;
    }
    return pts[idx];
  });

  formatValue(val: number): string {
    const num = Number.isFinite(val) ? val : 0;
    const fixed = this.decimals() > 0 ? num.toFixed(this.decimals()) : String(Math.round(num));
    return `${this.valuePrefix()}${fixed}`;
  }

  private formatShort(val: number): string {
    if (val >= 1000) {
      return `${(val / 1000).toFixed(1)}k`;
    }
    return this.decimals() > 0 && val < 10 ? val.toFixed(1) : String(Math.round(val));
  }
}

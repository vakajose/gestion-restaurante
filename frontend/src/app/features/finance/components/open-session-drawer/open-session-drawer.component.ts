import { NgClass } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CatalogService } from '../../../../core/services/catalog.service';
import { ReplenishmentService } from '../../../../core/services/replenishment.service';
import { ReplenishmentPreviewDto } from '../../../../core/models/replenishment.models';
import { ReplenishmentPlanComponent } from '../replenishment-plan/replenishment-plan.component';
import { ComboDto, DailyMenuDto, ServiceSessionMenuMode } from '../../../../core/models/catalog.models';
import { ServiceSessionOverviewDto } from '../../../../core/models/finance.models';
import { BadgeComponent, ButtonComponent, DrawerComponent } from '../../../../shared/components/ui';

export interface SessionSelection {
  menuMode: ServiceSessionMenuMode;
  dailyMenuId: string | null;
  menuIds: string[];
  notes: string | null;
  replenishment?: 'CONFIRM' | 'SKIP';
}

/** Abre la jornada, o cambia la lista de ventas de la abierta (TASK-812). */
@Component({
  selector: 'app-open-session-drawer',
  standalone: true,
  imports: [NgClass, FormsModule, RouterLink, BadgeComponent, ButtonComponent, DrawerComponent, ReplenishmentPlanComponent],
  host: { class: 'contents' },
  templateUrl: './open-session-drawer.component.html',
})
export class OpenSessionDrawerComponent {
  private readonly catalogService = inject(CatalogService);
  private readonly replenishmentService = inject(ReplenishmentService);

  readonly isOpen = input(false);
  readonly active = input<ServiceSessionOverviewDto | null>(null);
  readonly branchId = input<string | undefined>();
  readonly submitting = input(false);
  /** Solo reponer una jornada ya abierta que quedó sin reposición. */
  readonly onlyReplenish = input(false);

  readonly closed = output<void>();
  readonly confirmed = output<SessionSelection>();
  readonly replenishConfirmed = output<void>();
  readonly adjustRequested = output<string>();

  readonly preview = signal<ReplenishmentPreviewDto | null>(null);
  readonly step = signal<'list' | 'replenish'>('list');
  /** Reponer es un paso de abrir la jornada, no de cambiar su lista. */
  readonly hasPlan = computed(
    () => (!this.active() || this.onlyReplenish()) && (this.preview()?.counters.length ?? 0) > 0,
  );
  readonly listLabel = computed(() => {
    if (this.mode() === 'FULL_CATALOG') return 'Catálogo Completo';
    return this.selectedIds()
      .map((id) => this.menus().find((m) => m.id === id)?.name)
      .filter(Boolean)
      .join(' + ');
  });

  readonly menus = signal<DailyMenuDto[]>([]);
  readonly combos = signal<ComboDto[]>([]);
  readonly suggestedMenuId = signal<string | null>(null);
  readonly mode = signal<ServiceSessionMenuMode>('DAILY_MENU');
  readonly selectedIds = signal<string[]>([]);
  readonly notes = signal('');

  readonly selectableMenus = computed(() => this.menus().filter((m) => m.isActive && !m.isFullCatalog));

  /** Platos y combos repetidos entre las listas elegidas. */
  readonly overlaps = computed<string[]>(() => {
    if (this.mode() !== 'DAILY_MENU') return [];
    const chosen = this.selectedIds()
      .map((id) => this.menus().find((m) => m.id === id))
      .filter((m): m is DailyMenuDto => Boolean(m));

    const dishOwners = new Map<string, string>();
    const comboOwners = new Map<string, string>();
    const conflicts: string[] = [];
    for (const menu of chosen) {
      for (const item of menu.items || []) {
        const owner = dishOwners.get(item.dishId);
        if (owner) conflicts.push(`Ítem "${item.dishName}" (${owner} y ${menu.name})`);
        else dishOwners.set(item.dishId, menu.name);
      }
      for (const comboId of menu.comboIds || []) {
        const owner = comboOwners.get(comboId);
        if (owner) {
          const name = this.combos().find((c) => c.id === comboId)?.name || comboId;
          conflicts.push(`Combo "${name}" (${owner} y ${menu.name})`);
        } else {
          comboOwners.set(comboId, menu.name);
        }
      }
    }
    return conflicts;
  });

  readonly canConfirm = computed(
    () =>
      !this.submitting() &&
      (this.mode() !== 'DAILY_MENU' || (this.selectedIds().length > 0 && this.overlaps().length === 0))
  );

  constructor() {
    effect(() => {
      if (!this.isOpen()) return;
      untracked(() => {
        this.preselect();
        this.load();
      });
    });
  }

  private load(): void {
    const branchId = this.branchId();
    this.step.set(this.onlyReplenish() ? 'replenish' : 'list');
    this.preview.set(null);
    if (branchId && (!this.active() || this.onlyReplenish())) {
      this.replenishmentService.preview(branchId).subscribe({
        next: (preview) => this.preview.set(preview),
        error: () => this.preview.set(null),
      });
    }
    if (this.onlyReplenish()) return;
    this.catalogService.getCombos(branchId).subscribe({
      next: (combos) => this.combos.set(combos || []),
      error: () => this.combos.set([]),
    });
    this.catalogService.getDailyMenus(branchId, false).subscribe({
      next: (menus) => {
        this.menus.set(menus || []);
        this.catalogService.getSuggestedMenu(branchId).subscribe({
          next: (res) => this.suggest(res?.suggestedMenu?.id ?? null),
          error: () => this.suggest(null),
        });
      },
      error: () => this.menus.set([]),
    });
  }

  private preselect(): void {
    const session = this.active()?.session;
    this.notes.set(session?.notes || '');
    if (!session) {
      this.mode.set('DAILY_MENU');
      this.selectedIds.set([]);
      return;
    }
    const mode: ServiceSessionMenuMode = session.menuMode === 'FULL_CATALOG' ? 'FULL_CATALOG' : 'DAILY_MENU';
    const ids = session.menuIds?.length ? session.menuIds : session.dailyMenuId ? [session.dailyMenuId] : [];
    this.mode.set(mode);
    this.selectedIds.set(mode === 'DAILY_MENU' ? ids : []);
  }

  /** Sin jornada abierta propone la lista de hoy; si no hay listas, el catálogo completo. */
  private suggest(suggestedId: string | null): void {
    this.suggestedMenuId.set(suggestedId);
    if (this.active()) return;
    const menus = this.selectableMenus();
    const chosen = suggestedId || menus.find((m) => m.isDefaultForToday)?.id || menus[0]?.id || null;
    this.mode.set(chosen ? 'DAILY_MENU' : 'FULL_CATALOG');
    this.selectedIds.set(chosen ? [chosen] : []);
  }

  isSelected(menuId: string): boolean {
    return this.selectedIds().includes(menuId);
  }

  toggle(menuId: string): void {
    this.selectedIds.update((ids) => (ids.includes(menuId) ? ids.filter((id) => id !== menuId) : [...ids, menuId]));
  }

  continueToReplenishment(): void {
    if (this.canConfirm()) this.step.set('replenish');
  }

  confirm(replenishment?: 'CONFIRM' | 'SKIP'): void {
    if (!this.canConfirm()) return;
    const daily = this.mode() === 'DAILY_MENU';
    this.confirmed.emit({
      menuMode: this.mode(),
      dailyMenuId: daily ? this.selectedIds()[0] : null,
      menuIds: daily ? this.selectedIds() : [],
      notes: this.notes().trim() || null,
      ...(replenishment ? { replenishment } : {}),
    });
  }
}

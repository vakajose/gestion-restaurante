import { Injectable, computed, inject, signal } from '@angular/core';
import { AuthService } from './auth.service';
import { BranchContextService } from './branch-context.service';
import { OrderType } from '../models/pos.models';

export type HeldCartSource = 'POS' | 'CUSTOMERS' | 'SUBSCRIPTIONS';

export interface HeldCartCustomer {
  id: string;
  fullName: string;
  documentNumber?: string | null;
  phone?: string | null;
}

export interface HeldCartItem {
  dishId: string;
  code?: string;
  name: string;
  unitPrice: number;
  quantity: number;
  isCombo?: boolean;
  comboId?: string | null;
  notes?: string;
  itemType?: 'PHYSICAL_PRODUCT' | 'SERVICE';
}

export interface HeldCartPayload {
  label: string;
  source: HeldCartSource;
  customer?: HeldCartCustomer | null;
  items: HeldCartItem[];
  notes?: string;
  orderType?: OrderType;
  pendingSubscriptionHint?: {
    planId: string;
    planName: string;
  } | null;
}

export interface HeldCartEntry extends HeldCartPayload {
  id: string;
  createdAt: string;
}

const HELD_CARTS_PREFIX = 'pos_held_carts_v1';
const IMMEDIATE_CHECKOUT_PREFIX = 'pos_immediate_checkout_v1';
const MAX_HELD_CARTS = 25;

@Injectable({
  providedIn: 'root',
})
export class PosHeldCartsService {
  private readonly authService = inject(AuthService, { optional: true });
  private readonly branchContextService = inject(BranchContextService, { optional: true });

  private explicitScope: { tenantId: string; branchId: string; userId: string } | null = null;
  readonly heldCarts = signal<HeldCartEntry[]>([]);
  readonly heldCount = computed(() => this.heldCarts().length);

  setContext(
    tenantId?: string | null,
    branchId?: string | null,
    userId?: string | null
  ): void {
    const cleanUser = (userId || '').trim();
    if (!cleanUser) {
      this.explicitScope = null;
      this.heldCarts.set([]);
      return;
    }

    this.explicitScope = {
      tenantId: (tenantId || 'default').trim(),
      branchId: (branchId || 'default').trim(),
      userId: cleanUser,
    };
    this.heldCarts.set(this.readHeldList(this.buildStorageKey(HELD_CARTS_PREFIX)));
  }

  parkCart(payload: HeldCartPayload): HeldCartEntry {
    const entry: HeldCartEntry = {
      ...payload,
      id: this.generateId(),
      createdAt: new Date().toISOString(),
    };
    const key = this.resolveActiveKey(HELD_CARTS_PREFIX);
    const current = key ? this.readHeldList(key) : [];
    const updated = [entry, ...current].slice(0, MAX_HELD_CARTS);
    if (key) {
      this.writeJson(key, updated);
    }
    this.heldCarts.set(updated);
    return entry;
  }

  removeCart(id: string): void {
    const key = this.resolveActiveKey(HELD_CARTS_PREFIX);
    const current = key ? this.readHeldList(key) : this.heldCarts();
    const updated = current.filter((c) => c.id !== id);
    if (key) {
      this.writeJson(key, updated);
    }
    this.heldCarts.set(updated);
  }

  stageImmediateCheckout(payload: HeldCartPayload): HeldCartEntry {
    const entry: HeldCartEntry = {
      ...payload,
      id: this.generateId(),
      createdAt: new Date().toISOString(),
    };
    const key = this.resolveActiveKey(IMMEDIATE_CHECKOUT_PREFIX);
    if (key) {
      this.writeJson(key, entry);
    }
    return entry;
  }

  peekImmediateCheckout(): HeldCartEntry | null {
    const key = this.resolveActiveKey(IMMEDIATE_CHECKOUT_PREFIX);
    if (!key || typeof localStorage === 'undefined') {
      return null;
    }
    try {
      const raw = localStorage.getItem(key);
      if (!raw) {
        return null;
      }
      const parsed = JSON.parse(raw) as HeldCartEntry;
      if (!parsed || !Array.isArray(parsed.items)) {
        return null;
      }
      return parsed;
    } catch {
      return null;
    }
  }

  consumeImmediateCheckout(): HeldCartEntry | null {
    const key = this.resolveActiveKey(IMMEDIATE_CHECKOUT_PREFIX);
    const staged = this.peekImmediateCheckout();
    if (key && typeof localStorage !== 'undefined') {
      try {
        localStorage.removeItem(key);
      } catch {
        // Ignorar error de almacenamiento
      }
    }
    return staged;
  }

  buildSubscriptionCartPayload(params: {
    source: 'CUSTOMERS' | 'SUBSCRIPTIONS';
    customer: HeldCartCustomer;
    plan: {
      id: string;
      name: string;
      triggers?: {
        isActive: boolean;
        triggerSource: string;
        catalogItemId?: string | null;
        catalogItemKind?: 'DISH' | 'COMBO' | null;
        quantityMultiplier?: number | null;
      }[];
    };
    dishes: { dishId: string; code?: string; name: string; effectivePrice?: number; basePrice?: number }[];
    combos: { id: string; code?: string; name: string; basePrice?: number }[];
  }): HeldCartPayload | null {
    const tr = (params.plan.triggers ?? []).find(
      (t) => t.isActive && t.triggerSource === 'CATALOG_ITEM' && !!t.catalogItemId
    );
    if (!tr || !tr.catalogItemId) {
      return null;
    }

    const quantity = tr.quantityMultiplier || 1;
    let item: HeldCartItem;
    if (tr.catalogItemKind === 'COMBO') {
      const combo = params.combos.find((c) => c.id === tr.catalogItemId);
      item = {
        dishId: tr.catalogItemId,
        code: combo?.code,
        name: combo?.name || params.plan.name,
        unitPrice: combo?.basePrice ?? 0,
        quantity,
        isCombo: true,
        comboId: combo?.id || tr.catalogItemId,
        itemType: 'SERVICE',
      };
    } else {
      const dish = params.dishes.find((d) => d.dishId === tr.catalogItemId);
      item = {
        dishId: tr.catalogItemId,
        code: dish?.code,
        name: dish?.name || params.plan.name,
        unitPrice: dish?.effectivePrice ?? dish?.basePrice ?? 0,
        quantity,
        itemType: 'SERVICE',
      };
    }

    return {
      label: `${params.customer.fullName} · ${params.plan.name}`,
      source: params.source,
      customer: params.customer,
      items: [item],
      pendingSubscriptionHint: {
        planId: params.plan.id,
        planName: params.plan.name,
      },
    };
  }

  private resolveActiveKey(prefix: string): string | null {
    if (this.explicitScope) {
      return `${prefix}:${this.explicitScope.tenantId}:${this.explicitScope.branchId}:${this.explicitScope.userId}`;
    }
    const user = this.authService?.currentUser?.();
    const activeBranch =
      (typeof this.branchContextService?.activeBranchId === 'function'
        ? this.branchContextService.activeBranchId()
        : null) ||
      user?.branchId ||
      'default';
    const userId = user?.id || user?.username || '';
    if (!userId) {
      return `${prefix}:${user?.tenantId || 'default'}:${activeBranch}:anonymous`;
    }
    return `${prefix}:${user?.tenantId || 'default'}:${activeBranch}:${userId}`;
  }

  private buildStorageKey(prefix: string): string {
    return this.resolveActiveKey(prefix) || `${prefix}:default:default:anonymous`;
  }

  private readHeldList(key: string): HeldCartEntry[] {
    if (typeof localStorage === 'undefined') {
      return [];
    }
    try {
      const raw = localStorage.getItem(key);
      if (!raw) {
        return [];
      }
      const parsed = JSON.parse(raw);
      if (!Array.isArray(parsed)) {
        return [];
      }
      return parsed.filter(
        (item): item is HeldCartEntry =>
          Boolean(item) &&
          typeof item.id === 'string' &&
          Array.isArray(item.items)
      );
    } catch {
      return [];
    }
  }

  private writeJson(key: string, value: unknown): void {
    if (typeof localStorage === 'undefined') {
      return;
    }
    try {
      localStorage.setItem(key, JSON.stringify(value));
    } catch {
      // Ignorar cuota de almacenamiento agotada
    }
  }

  private generateId(): string {
    if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
      return crypto.randomUUID();
    }
    return `held-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  }
}

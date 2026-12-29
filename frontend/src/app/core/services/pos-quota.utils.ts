import { ShiftMenuDto } from '../models/catalog.models';
import {
  CachedProduct,
  CartItem,
  OrderItemSelectionRequest,
} from '../models/pos.models';

export type QuotaValidationResult =
  | { ok: true }
  | {
      ok: false;
      dishId: string;
      dishName: string;
      maxQuota: number;
      currentInCart: number;
      requestedTotal: number;
      message: string;
    };

/**
 * Calcula la demanda de unidades por dishId para una línea de combo (o ítem individual),
 * replicando exactamente la lógica de expansión de componentes en OrderServiceImpl.
 */
export function buildComboDishDemand(
  defaultDishId: string,
  quantity: number,
  selections?: readonly OrderItemSelectionRequest[] | null,
  componentDishIds?: readonly string[] | null
): Map<string, number> {
  const demand = new Map<string, number>();
  const qty = Math.max(0, quantity);
  if (qty <= 0) return demand;

  if (selections && selections.length > 0) {
    for (const sel of selections) {
      if (sel.selectedDishId) {
        const add = Math.max(1, sel.quantity || 1) * qty;
        demand.set(sel.selectedDishId, (demand.get(sel.selectedDishId) ?? 0) + add);
      }
    }
    return demand;
  }

  if (componentDishIds && componentDishIds.length > 0) {
    for (const compId of componentDishIds) {
      if (compId) {
        demand.set(compId, (demand.get(compId) ?? 0) + qty);
      }
    }
    return demand;
  }

  if (defaultDishId) {
    demand.set(defaultDishId, qty);
  }
  return demand;
}

/**
 * Calcula la demanda por dishId de una línea del carrito para una cantidad dada.
 */
export function computeLineDishDemand(
  item: Pick<CartItem, 'dishId' | 'isCombo' | 'selections' | 'componentDishIds'>,
  quantity: number
): Map<string, number> {
  if (item.isCombo) {
    return buildComboDishDemand(
      item.dishId,
      quantity,
      item.selections,
      item.componentDishIds
    );
  }
  const demand = new Map<string, number>();
  if (item.dishId && quantity > 0) {
    demand.set(item.dishId, quantity);
  }
  return demand;
}

/**
 * Suma la demanda total por dishId de todo el carrito actual (incluyendo combos y modificadores).
 */
export function computeCartDishDemand(cartItems: readonly CartItem[]): Map<string, number> {
  const totals = new Map<string, number>();
  for (const item of cartItems) {
    const lineDemand = computeLineDishDemand(item, item.quantity);
    for (const [dishId, qty] of lineDemand.entries()) {
      totals.set(dishId, (totals.get(dishId) ?? 0) + qty);
    }
  }
  return totals;
}

/**
 * Resuelve el límite de cupo parametrizado para un ítem (null si es ilimitado o sin cupo definido).
 */
export function resolveParameterizedQuota(
  dishId: string,
  shiftMenu: ShiftMenuDto | null | undefined,
  products?: readonly CachedProduct[],
  fallbackProduct?: CachedProduct | null
): { maxQuota: number; dishName: string } | null {
  const shiftItem = shiftMenu?.items?.find((i) => i.dishId === dishId);
  if (shiftItem) {
    if (shiftItem.isUnlimited) {
      return null;
    }
    const effectiveMax = shiftItem.isSoldOut ? 0 : Math.max(0, shiftItem.currentQuota);
    return {
      maxQuota: effectiveMax,
      dishName: shiftItem.dishName || fallbackProduct?.name || 'Ítem',
    };
  }

  const prod = fallbackProduct ?? products?.find((p) => p.id === dishId) ?? null;
  if (prod && !prod.isUnlimited && prod.quota !== undefined && prod.quota !== null) {
    const effectiveMax = prod.isSoldOut ? 0 : Math.max(0, prod.quota);
    return {
      maxQuota: effectiveMax,
      dishName: prod.name || 'Ítem',
    };
  }

  return null;
}

/**
 * Valida si agregar `additions` (mapa dishId -> cantidad adicional) sobre `cartItems`
 * respeta los cupos parametrizados en `shiftMenu` / `products`.
 */
export function validateDishQuotaAddition(
  cartItems: readonly CartItem[],
  additions: ReadonlyMap<string, number>,
  shiftMenu: ShiftMenuDto | null | undefined,
  products?: readonly CachedProduct[]
): QuotaValidationResult {
  if (additions.size === 0) {
    return { ok: true };
  }

  const currentDemand = computeCartDishDemand(cartItems);
  for (const [dishId, addQty] of additions.entries()) {
    if (addQty <= 0) continue;
    const quotaInfo = resolveParameterizedQuota(dishId, shiftMenu, products);
    if (!quotaInfo) continue;

    const currentInCart = currentDemand.get(dishId) ?? 0;
    const requestedTotal = currentInCart + addQty;
    if (requestedTotal > quotaInfo.maxQuota) {
      const message =
        quotaInfo.maxQuota <= 0
          ? `El ítem "${quotaInfo.dishName}" está AGOTADO en este turno`
          : `Cupo máximo alcanzado para "${quotaInfo.dishName}" (disponible: ${quotaInfo.maxQuota}, en pedido: ${currentInCart}).`;
      return {
        ok: false,
        dishId,
        dishName: quotaInfo.dishName,
        maxQuota: quotaInfo.maxQuota,
        currentInCart,
        requestedTotal,
        message,
      };
    }
  }

  return { ok: true };
}

/**
 * Valida si la demanda total actual de `cartItems` excede algún cupo parametrizado.
 */
export function validateCartTotalQuotas(
  cartItems: readonly CartItem[],
  shiftMenu: ShiftMenuDto | null | undefined,
  products?: readonly CachedProduct[]
): QuotaValidationResult {
  const demand = computeCartDishDemand(cartItems);
  return validateDishQuotaAddition([], demand, shiftMenu, products);
}

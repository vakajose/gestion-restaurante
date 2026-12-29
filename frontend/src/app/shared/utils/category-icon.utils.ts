export const DEFAULT_CATEGORY_EMOJI = '🍽️';

const LEGACY_CATEGORY_ICON_MAP: Record<string, string> = {
  burger: '🍔',
  hamburger: '🍔',
  hamburguesa: '🍔',
  hamburguesas: '🍔',
  fries: '🍟',
  papas: '🍟',
  cup: '🥤',
  'cup-soda': '🥤',
  'glass-water': '🥤',
  drink: '🥤',
  bebida: '🥤',
  bebidas: '🥤',
  beer: '🍺',
  cerveza: '🍺',
  wine: '🍷',
  pizza: '🍕',
  bowl: '🍝',
  pasta: '🍝',
  salad: '🥗',
  ensalada: '🥗',
  cake: '🍰',
  dessert: '🍰',
  postre: '🍰',
  postres: '🍰',
  icecream: '🍨',
  helado: '🍨',
  coffee: '☕',
  cafe: '☕',
  chicken: '🍗',
  pollo: '🍗',
  meat: '🥩',
  carne: '🥩',
  taco: '🌮',
  sandwich: '🥪',
  soup: '🍲',
  sopa: '🍲',
  package: '🎁',
  gift: '🎁',
  combos: '🎁',
  'box-minimalistic': '🎁',
  utensils: '🍴',
  dish: '🍽️',
  dumbbell: '💪',
  fitness: '💪',
  store: '🏪',
};

const ASCII_SLUG_PATTERN = /^[a-z0-9_-]+$/i;

/**
 * Normaliza `categories.icon` a un emoji Unicode listo para renderizar.
 * Evita que slugs legacy (`dumbbell`, `box-minimalistic`, `cup`, etc.)
 * aparezcan como texto crudo y se desborden de los contenedores de icono.
 */
export function resolveCategoryEmoji(rawIcon?: string | null): string {
  const trimmed = rawIcon?.trim();
  if (!trimmed) {
    return DEFAULT_CATEGORY_EMOJI;
  }

  const mapped = LEGACY_CATEGORY_ICON_MAP[trimmed.toLowerCase()];
  if (mapped) {
    return mapped;
  }

  if (ASCII_SLUG_PATTERN.test(trimmed)) {
    return DEFAULT_CATEGORY_EMOJI;
  }

  return trimmed;
}

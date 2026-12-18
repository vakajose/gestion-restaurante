-- BUG-1018: Normaliza slugs legacy en categories.icon a emojis Unicode estandar (idempotente).
UPDATE categories
SET icon = CASE LOWER(BTRIM(icon))
    WHEN 'burger' THEN '🍔'
    WHEN 'hamburger' THEN '🍔'
    WHEN 'hamburguesa' THEN '🍔'
    WHEN 'hamburguesas' THEN '🍔'
    WHEN 'fries' THEN '🍟'
    WHEN 'papas' THEN '🍟'
    WHEN 'cup' THEN '🥤'
    WHEN 'cup-soda' THEN '🥤'
    WHEN 'glass-water' THEN '🥤'
    WHEN 'drink' THEN '🥤'
    WHEN 'bebida' THEN '🥤'
    WHEN 'bebidas' THEN '🥤'
    WHEN 'beer' THEN '🍺'
    WHEN 'cerveza' THEN '🍺'
    WHEN 'wine' THEN '🍷'
    WHEN 'pizza' THEN '🍕'
    WHEN 'bowl' THEN '🍝'
    WHEN 'pasta' THEN '🍝'
    WHEN 'salad' THEN '🥗'
    WHEN 'ensalada' THEN '🥗'
    WHEN 'cake' THEN '🍰'
    WHEN 'dessert' THEN '🍰'
    WHEN 'postre' THEN '🍰'
    WHEN 'postres' THEN '🍰'
    WHEN 'icecream' THEN '🍨'
    WHEN 'helado' THEN '🍨'
    WHEN 'coffee' THEN '☕'
    WHEN 'cafe' THEN '☕'
    WHEN 'chicken' THEN '🍗'
    WHEN 'pollo' THEN '🍗'
    WHEN 'meat' THEN '🥩'
    WHEN 'carne' THEN '🥩'
    WHEN 'taco' THEN '🌮'
    WHEN 'sandwich' THEN '🥪'
    WHEN 'soup' THEN '🍲'
    WHEN 'sopa' THEN '🍲'
    WHEN 'package' THEN '🎁'
    WHEN 'gift' THEN '🎁'
    WHEN 'combos' THEN '🎁'
    WHEN 'box-minimalistic' THEN '🎁'
    WHEN 'utensils' THEN '🍴'
    WHEN 'dish' THEN '🍽️'
    WHEN 'dumbbell' THEN '💪'
    WHEN 'fitness' THEN '💪'
    WHEN 'store' THEN '🏪'
    ELSE icon
END
WHERE icon IS NOT NULL
  AND LOWER(BTRIM(icon)) IN (
    'burger', 'hamburger', 'hamburguesa', 'hamburguesas',
    'fries', 'papas',
    'cup', 'cup-soda', 'glass-water', 'drink', 'bebida', 'bebidas',
    'beer', 'cerveza', 'wine', 'pizza', 'bowl', 'pasta',
    'salad', 'ensalada', 'cake', 'dessert', 'postre', 'postres',
    'icecream', 'helado', 'coffee', 'cafe', 'chicken', 'pollo',
    'meat', 'carne', 'taco', 'sandwich', 'soup', 'sopa',
    'package', 'gift', 'combos', 'box-minimalistic',
    'utensils', 'dish', 'dumbbell', 'fitness', 'store'
  );

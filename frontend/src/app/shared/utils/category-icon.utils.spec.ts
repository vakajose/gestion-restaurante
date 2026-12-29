import { describe, expect, it } from 'vitest';
import { DEFAULT_CATEGORY_EMOJI, resolveCategoryEmoji } from './category-icon.utils';

describe('resolveCategoryEmoji', () => {
  it('devuelve el emoji por defecto para valores vacíos o nulos', () => {
    expect(resolveCategoryEmoji(null)).toBe(DEFAULT_CATEGORY_EMOJI);
    expect(resolveCategoryEmoji(undefined)).toBe(DEFAULT_CATEGORY_EMOJI);
    expect(resolveCategoryEmoji('')).toBe(DEFAULT_CATEGORY_EMOJI);
    expect(resolveCategoryEmoji('   ')).toBe(DEFAULT_CATEGORY_EMOJI);
  });

  it('conserva emojis Unicode válidos sin alterarlos', () => {
    expect(resolveCategoryEmoji('🍕')).toBe('🍕');
    expect(resolveCategoryEmoji('💪')).toBe('💪');
    expect(resolveCategoryEmoji('🍽️')).toBe('🍽️');
    expect(resolveCategoryEmoji('  🥤  ')).toBe('🥤');
  });

  it('traduce todos los slugs legacy sembrados por backend y scripts SQL', () => {
    expect(resolveCategoryEmoji('burger')).toBe('🍔');
    expect(resolveCategoryEmoji('hamburger')).toBe('🍔');
    expect(resolveCategoryEmoji('fries')).toBe('🍟');
    expect(resolveCategoryEmoji('cup')).toBe('🥤');
    expect(resolveCategoryEmoji('cup-soda')).toBe('🥤');
    expect(resolveCategoryEmoji('glass-water')).toBe('🥤');
    expect(resolveCategoryEmoji('soup')).toBe('🍲');
    expect(resolveCategoryEmoji('utensils')).toBe('🍴');
    expect(resolveCategoryEmoji('cake')).toBe('🍰');
    expect(resolveCategoryEmoji('coffee')).toBe('☕');
    expect(resolveCategoryEmoji('sandwich')).toBe('🥪');
    expect(resolveCategoryEmoji('pizza')).toBe('🍕');
    expect(resolveCategoryEmoji('bowl')).toBe('🍝');
    expect(resolveCategoryEmoji('wine')).toBe('🍷');
    expect(resolveCategoryEmoji('dumbbell')).toBe('💪');
    expect(resolveCategoryEmoji('fitness')).toBe('💪');
    expect(resolveCategoryEmoji('box-minimalistic')).toBe('🎁');
    expect(resolveCategoryEmoji('store')).toBe('🏪');
    expect(resolveCategoryEmoji('DUMBBELL')).toBe('💪');
  });

  it('usa el emoji por defecto ante slugs desconocidos largos para evitar texto desbordado', () => {
    expect(resolveCategoryEmoji('unknown-icon-slug')).toBe(DEFAULT_CATEGORY_EMOJI);
  });
});

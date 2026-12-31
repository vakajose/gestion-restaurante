import { todayInTimezone } from './business-date.utils';

describe('todayInTimezone (ADR-0006)', () => {
  it('de noche en Bolivia sigue siendo el mismo día aunque en UTC ya sea mañana', () => {
    const lateEvening = new Date('2026-11-21T01:30:00Z');
    expect(todayInTimezone('America/La_Paz', lateEvening)).toBe('2026-11-20');
    expect(todayInTimezone(null, lateEvening)).toBe('2026-11-20');
    expect(todayInTimezone('UTC', lateEvening)).toBe('2026-11-21');
  });
});

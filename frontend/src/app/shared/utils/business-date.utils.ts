const DEFAULT_TIMEZONE = 'America/La_Paz';

/** Fecha calendario actual (YYYY-MM-DD) en la zona horaria de la sucursal (ADR-0006). */
export function todayInTimezone(timezone?: string | null, now: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: timezone || DEFAULT_TIMEZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now);
}

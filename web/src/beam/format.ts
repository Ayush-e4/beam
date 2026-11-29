const UNITS = ['B', 'KB', 'MB', 'GB', 'TB'] as const;

/** A size in bytes for people: "300 KB", "1.3 GB". Decimal units, as phones and Finder show. */
export function formatBytes(bytes: number): string {
  let value = Math.max(0, bytes);
  let unit = 0;
  while (value >= 1000 && unit < UNITS.length - 1) {
    value /= 1000;
    unit += 1;
  }
  const tenths = Math.round(value * 10) / 10;
  const whole = unit === 0 || value >= 10 || Number.isInteger(tenths);
  const shown = whole ? Math.round(value).toString() : tenths.toFixed(1);
  return `${shown} ${UNITS[unit] ?? 'B'}`;
}

/**
 * When something happened, as short as it can be: "Just now", "4 min ago", "10:46" earlier
 * today, then the date.
 */
export function formatWhen(at: number, now: number, locale?: string): string {
  const seconds = Math.round((now - at) / 1000);
  if (seconds < 60) {
    return 'Just now';
  }
  if (seconds < 3600) {
    return `${String(Math.floor(seconds / 60))} min ago`;
  }
  const then = new Date(at);
  if (then.toDateString() === new Date(now).toDateString()) {
    return new Intl.DateTimeFormat(locale, { hour: '2-digit', minute: '2-digit' }).format(then);
  }
  return new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'short' }).format(then);
}

/** Splits a code into easy-to-read groups: "482913" → ["482", "913"], "12345678" → ["1234", "5678"]. */
export function codeGroups(code: string): string[] {
  const size = code.length % 3 === 0 ? 3 : code.length % 4 === 0 ? 4 : code.length;
  const groups: string[] = [];
  for (let start = 0; start < code.length; start += size) {
    groups.push(code.slice(start, start + size));
  }
  return groups;
}

/** Time left for people: "4 s", "2 min", "1 h 5 min". */
export function formatDuration(seconds: number): string {
  const whole = Math.max(1, Math.round(seconds));
  if (whole < 60) {
    return `${String(whole)} s`;
  }
  const minutes = Math.round(whole / 60);
  if (minutes < 60) {
    return `${String(minutes)} min`;
  }
  const rest = minutes % 60;
  return rest === 0
    ? `${String(Math.floor(minutes / 60))} h`
    : `${String(Math.floor(minutes / 60))} h ${String(rest)} min`;
}

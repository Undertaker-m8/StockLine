export type ReportKind = 'weekly' | 'monthly';

function iso(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** Monday of the last finished week, moved by a number of weeks. */
export function weekStart(today: Date, offset: number): string {
  const daysSinceMonday = (today.getDay() + 6) % 7;
  return iso(
    new Date(today.getFullYear(), today.getMonth(), today.getDate() - daysSinceMonday - 7 + offset * 7),
  );
}

/** Last finished month (yyyy-MM), moved by a number of months. */
export function monthOf(today: Date, offset: number): string {
  return iso(new Date(today.getFullYear(), today.getMonth() - 1 + offset, 1)).slice(0, 7);
}

/** Query parameter that designates the period for the API. */
export function periodParam(kind: ReportKind, today: Date, offset: number): Record<string, string> {
  return kind === 'weekly' ? { weekStart: weekStart(today, offset) } : { month: monthOf(today, offset) };
}

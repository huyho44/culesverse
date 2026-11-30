/** A PostgreSQL DATE comes back as midnight UTC; the API returns it as "YYYY-MM-DD". */
export function toDateOnly(date: Date): string;
export function toDateOnly(date: Date | null): string | null;
export function toDateOnly(date: Date | null): string | null {
  return date ? date.toISOString().slice(0, 10) : null;
}

/** Today's calendar date in Vietnam (UTC+7), as midnight UTC so it can be compared with DATE columns. */
export function vietnamToday(now: Date = new Date()): Date {
  const vn = new Date(now.getTime() + 7 * 60 * 60 * 1000);
  return new Date(
    Date.UTC(vn.getUTCFullYear(), vn.getUTCMonth(), vn.getUTCDate()),
  );
}

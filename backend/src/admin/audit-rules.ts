/**
 * What the audit log (A-21) records for one successful write under /admin or /moderation.
 * Pure function, unit tested in audit-rules.spec.ts; AuditInterceptor calls it after the handler
 * succeeded, so a refused request (400, 403, 409...) is never logged.
 */

export type AuditArea = 'ADMIN' | 'MODERATION';

export interface AuditEntry {
  area: AuditArea;
  action: string;
  targetType: string;
  targetId: string | null;
  summary: string | null;
}

export interface AuditRequest {
  method: string;
  /** The path after the global prefix, e.g. "admin/news/1b9d…" or "moderation/reports/…/decision". */
  path: string;
  body: unknown;
  response: unknown;
}

const WRITE_METHODS = new Set(['POST', 'PATCH', 'PUT', 'DELETE']);
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const SUMMARY_MAX = 300;

const record = (value: unknown): Record<string, unknown> =>
  value !== null && typeof value === 'object'
    ? (value as Record<string, unknown>)
    : {};

/** The readable name of what was changed, from the answer of the endpoint. */
function nameOf(response: Record<string, unknown>): string | null {
  for (const key of ['title', 'question', 'prompt', 'name', 'displayName']) {
    const v = response[key];
    if (typeof v === 'string' && v.trim()) return v;
  }
  return null;
}

const clip = (text: string | null) =>
  text === null
    ? null
    : text.length > SUMMARY_MAX
      ? text.slice(0, SUMMARY_MAX - 1) + '…'
      : text;

/** The action of a PATCH: the new status or role when one is sent, otherwise UPDATE. */
function patchAction(body: Record<string, unknown>): string {
  if (typeof body.role === 'string') return `ROLE_${body.role}`;
  if (typeof body.status === 'string') return body.status;
  if (typeof body.isActive === 'boolean') {
    return body.isActive ? 'ACTIVATED' : 'DEACTIVATED';
  }
  return 'UPDATE';
}

export function auditEntry(req: AuditRequest): AuditEntry | null {
  const method = req.method.toUpperCase();
  if (!WRITE_METHODS.has(method)) return null;

  const segments = req.path
    .split('?')[0]
    .split('/')
    .filter((s) => s.length > 0);
  const [root, type, third, fourth] = segments;
  if (root !== 'admin' && root !== 'moderation') return null;
  if (!type) return null;

  const area: AuditArea = root === 'admin' ? 'ADMIN' : 'MODERATION';
  const body = record(req.body);
  const response = record(req.response);
  const pathId = third && UUID.test(third) ? third : null;
  const responseId =
    typeof response.id === 'string' && UUID.test(response.id)
      ? response.id
      : null;
  const entry = (
    action: string,
    targetType = type,
    targetId: string | null = pathId ?? responseId,
    summary: string | null = nameOf(response),
  ): AuditEntry => ({
    area,
    action,
    targetType,
    targetId,
    summary: clip(summary),
  });

  // Data jobs: their answer is a set of counts, kept as the summary.
  const counts = () => clip(JSON.stringify(req.response ?? null));
  if (type === 'sync') {
    // POST admin/sync/matches/:matchId syncs one match
    const matchId = fourth && UUID.test(fourth) ? fourth : null;
    const job = matchId ? 'MATCH' : (third ?? '').toUpperCase();
    return entry(`SYNC_${job}`, 'sync', matchId, counts());
  }
  if (type === 'news-import')
    return entry('IMPORT_NEWS', 'news', null, counts());
  if (type === 'highlight-import') {
    return entry('IMPORT_HIGHLIGHTS', 'highlights', null, counts());
  }
  if (type === 'polls' && third === 'auto') {
    return entry('AUTO_POLLS', 'polls', null, counts());
  }

  // Moderation
  if (type === 'reports' && fourth === 'decision') {
    const action = typeof body.action === 'string' ? body.action : 'DECISION';
    return entry(action, 'reports', pathId, null);
  }
  if (type === 'users' && fourth === 'avatar' && method === 'DELETE') {
    return entry('REMOVE_AVATAR', 'users', pathId, null);
  }

  // Venue photo (A-15)
  if (fourth === 'photo') {
    return entry(method === 'DELETE' ? 'REMOVE_PHOTO' : 'UPLOAD_PHOTO');
  }

  if (method === 'POST') return entry('CREATE');
  if (method === 'PATCH') return entry(patchAction(body));
  return entry(method === 'DELETE' ? 'DELETE' : 'UPDATE');
}

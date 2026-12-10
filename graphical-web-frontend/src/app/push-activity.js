const uuid = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/u;
const oid = /^[0-9a-f]{40}$/u;
const refName = /^refs\/(?:heads|tags)\/[^\u0000-\u001f\u007f]+$/u;
export const ABSENT_OBJECT = '0'.repeat(40);

export function pushActivityPage(page, route) {
  if (page?.repositoryId !== route.repositoryId || page.before !== route.before
    || !Array.isArray(page.entries) || page.entries.length > 16) return null;
  if (page.status === 'EXPIRED') {
    return route.before && page.entries.length === 0 && page.nextBefore == null ? page : null;
  }
  if (page.status !== 'READY') return null;
  const seen = new Set();
  for (const push of page.entries) {
    if (typeof push?.id !== 'string' || !uuid.test(push.id) || seen.has(push.id) || push.id === route.before
      || typeof push.ref !== 'string' || push.ref.length > 1_024 || !refName.test(push.ref)
      || typeof push.oldObjectId !== 'string' || !oid.test(push.oldObjectId)
      || typeof push.newObjectId !== 'string' || !oid.test(push.newObjectId) || push.oldObjectId === push.newObjectId
      || typeof push.recordedAt !== 'string' || !Number.isFinite(Date.parse(push.recordedAt))) return null;
    const kind = push.oldObjectId === ABSENT_OBJECT ? 'CREATED' : push.newObjectId === ABSENT_OBJECT ? 'DELETED' : 'UPDATED';
    if (push.kind !== kind) return null;
    seen.add(push.id);
  }
  if (page.nextBefore != null && (page.entries.length !== 16 || page.entries.at(-1).id !== page.nextBefore)) return null;
  return page;
}

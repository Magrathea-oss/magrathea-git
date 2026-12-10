const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const OBJECT_ID = /^[0-9a-f]{40}$/;
const ABSENT = '0'.repeat(40);
const OPERATIONS = ['CREATE_LIGHTWEIGHT', 'CREATE_ANNOTATED', 'DELETE'];
const REJECTIONS = ['CONFLICT', 'TARGET_UNAVAILABLE'];

const canonicalId = (pattern, value) => typeof value === 'string' && pattern.test(value);
const validTime = value => typeof value === 'string' && Number.isFinite(Date.parse(value));

function validEntry(entry) {
  if (!canonicalId(UUID, entry?.id) || !canonicalId(UUID, entry.principalId)
    || !OPERATIONS.includes(entry.operation) || typeof entry.ref !== 'string'
    || !entry.ref.startsWith('refs/tags/') || entry.ref.length <= 10
    || !canonicalId(OBJECT_ID, entry.expectedObjectId) || !canonicalId(OBJECT_ID, entry.replacementObjectId)
    || !validTime(entry.requestedAt)) return false;
  if (entry.operation === 'DELETE' ? entry.expectedObjectId === ABSENT || entry.replacementObjectId !== ABSENT
    : entry.expectedObjectId !== ABSENT) return false;
  switch (entry.status) {
    case 'PENDING': return entry.finishedAt === undefined && entry.rejection === undefined;
    case 'APPLIED': return validTime(entry.finishedAt) && entry.rejection === undefined
      && entry.expectedObjectId !== entry.replacementObjectId;
    case 'REJECTED': return validTime(entry.finishedAt) && REJECTIONS.includes(entry.rejection);
    default: return false;
  }
}

export function validateTagAudit(page, repositoryId, before) {
  if (page?.repositoryId !== repositoryId || page.before !== before
    || !Array.isArray(page.entries) || page.entries.length > 16 || !page.entries.every(validEntry)) {
    throw new Error('Invalid tag audit window');
  }
  const visited = new Set(page.entries.map(entry => entry.id));
  if (visited.size !== page.entries.length || visited.has(before)
    || (page.nextBefore !== undefined && (page.entries.length !== 16 || page.nextBefore !== page.entries.at(-1).id))) {
    throw new Error('Invalid tag audit continuation');
  }
  return page;
}

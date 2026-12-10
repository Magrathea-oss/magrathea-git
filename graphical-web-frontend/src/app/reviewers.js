import { conversationResource } from './review-conversation.js';

const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/u;

export function reviewersResource(detail, collection) {
  const conversation = conversationResource(detail, collection);
  const link = detail?._links?.['urn:magrathea-git:rel:reviewers']?.href;
  if (!conversation || typeof link !== 'string' || !link) return null;
  try {
    const resource = new URL('reviewers', conversation);
    return new URL(link, conversation).href === resource.href ? resource : null;
  } catch { return null; }
}

export function reviewersPage(body, route, searching) {
  if (body?.repositoryId !== route.repositoryId || body?.pullRequestId !== route.pullRequestId) return null;
  const rows = searching ? body.matches : body.reviewers;
  if (!Array.isArray(rows) || rows.length > 20 || !rows.every(row => typeof row?.principal === 'string'
      && uuid.test(row.principal) && ((typeof row.subject === 'string' && typeof row.issuer === 'string')
        || (!searching && row.subject == null && row.issuer == null)))) return null;
  if (searching) {
    if (!rows.every(person => typeof person.requested === 'boolean') || typeof body.canNarrowByIssuer !== 'boolean' || (body.canNarrowByIssuer && rows.length)) return null;
  } else if (body.next != null && (rows.length !== 20 || body.next !== rows.at(-1).principal)) return null;
  return body;
}

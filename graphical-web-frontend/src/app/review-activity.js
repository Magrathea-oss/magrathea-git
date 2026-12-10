import { format, isReviewActivityCursor } from './route-codec.js';
import { isCommentId } from './review-conversation.js';

const REVIEW_KEY_PREFIX = { OPENED: 'o.', CLOSED: 'x.', MERGED: 'm.' };

export function reviewActivityPage(page, route) {
  if (page?.repositoryId !== route.repositoryId || page.before !== route.before
    || !Array.isArray(page.entries) || page.entries.length > 16) return null;
  if (page.status === 'EXPIRED' || page.status === 'LIMIT_REACHED') {
    return (page.status !== 'EXPIRED' || route.before) && page.entries.length === 0 && page.nextBefore == null
      ? page : null;
  }
  if (page.status !== 'READY'
    || (page.nextBefore != null && (page.entries.length !== 16 || page.entries.at(-1)?.key !== page.nextBefore))) return null;

  const seen = new Set();
  const entries = [];
  for (const entry of page.entries) {
    if (!isReviewActivityCursor(entry?.key) || seen.has(entry.key) || entry.key === route.before
      || typeof entry.title !== 'string' || typeof entry.occurredAt !== 'string'
      || !Number.isFinite(Date.parse(entry.occurredAt))) return null;
    const location = { repositoryId: route.repositoryId, pullRequestId: entry.pullRequestId };
    if (Object.hasOwn(REVIEW_KEY_PREFIX, entry.kind)
      && entry.key.startsWith(REVIEW_KEY_PREFIX[entry.kind]) && entry.conversationAfter == null) {
      location.kind = 'repository-pull-request';
    } else if (entry.kind === 'COMMENTED' && entry.key.startsWith('c.')) {
      location.kind = 'repository-review-conversation';
      if (entry.conversationAfter != null) {
        if (!isCommentId(entry.conversationAfter) || BigInt(entry.conversationAfter) >= BigInt(entry.key.slice(2))) return null;
        location.after = entry.conversationAfter;
      }
    } else {
      return null;
    }
    try {
      entries.push({ ...entry, href: format(location) });
    } catch {
      return null;
    }
    seen.add(entry.key);
  }
  return { ...page, entries };
}

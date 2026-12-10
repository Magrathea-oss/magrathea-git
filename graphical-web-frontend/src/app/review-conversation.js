import { isRecordedCommit } from './review-opening.js';

const REL = 'urn:magrathea-git:rel:conversation';
const MAX_COMMENT_ID = '9223372036854775807';

export function isCommentId(value) {
  return typeof value === 'string' && /^[1-9][0-9]{0,18}$/u.test(value)
    && (value.length < MAX_COMMENT_ID.length || value <= MAX_COMMENT_ID);
}

export function conversationResource(detail, collection) {
  const advertised = detail?._links?.[REL]?.href;
  if (typeof advertised !== 'string' || !advertised || typeof collection !== 'string') return null;
  try {
    const base = new URL(collection, globalThis.location?.origin ?? 'http://localhost');
    const url = new URL(advertised, base);
    const parts = url.pathname.split('/');
    if (url.origin !== base.origin || url.username || url.password || url.search || url.hash
        || parts.pop() !== 'conversation' || decodeURIComponent(parts.pop()) !== detail.pullRequestId
        || parts.join('/') !== base.pathname) return null;
    return url;
  } catch {
    return null;
  }
}

export function commentSubmissionResource(detail, collection) {
  const resource = conversationResource(detail, collection);
  const href = detail?._links?.['urn:magrathea-git:rel:add-comment']?.href;
  if (!resource || typeof href !== 'string' || !href.trim()) return null;
  try { return new URL(href, resource).href === resource.href ? resource.href : null; }
  catch { return null; }
}

export function validLineAnchor(anchor) {
  return isRecordedCommit(anchor?.target) && isRecordedCommit(anchor.base) && isRecordedCommit(anchor.head)
    && typeof anchor.path === 'string' && anchor.path.length > 0
    && ['LEFT', 'RIGHT'].includes(anchor.side) && Number.isSafeInteger(anchor.line) && anchor.line > 0;
}

export function sameLine(a, b) {
  return validLineAnchor(a) && validLineAnchor(b)
    && ['target', 'base', 'head', 'path', 'side', 'line'].every(key => a[key] === b[key]);
}

export function matchesSubmittedComment(receipt, route, body, anchor) {
  return receipt?.repositoryId === route.repositoryId && receipt.pullRequestId === route.pullRequestId
    && (anchor === undefined ? receipt.anchor === undefined : sameLine(receipt.anchor, anchor))
    && receipt.body === body && typeof receipt.authorId === 'string' && receipt.authorId.length > 0
    && typeof receipt.createdAt === 'string' && Number.isFinite(Date.parse(receipt.createdAt))
    && isCommentId(receipt.id) && (receipt.after === undefined
      || isCommentId(receipt.after) && BigInt(receipt.after) < BigInt(receipt.id));
}

export function isReviewComment(comment) {
  return isCommentId(comment?.id) && typeof comment.authorId === 'string'
    && (comment.anchor === undefined || validLineAnchor(comment.anchor))
    && typeof comment.body === 'string' && typeof comment.createdAt === 'string'
    && Number.isFinite(Date.parse(comment.createdAt));
}

export function conversationPage(page, route, resource) {
  if (page?.repositoryId !== route.repositoryId || page.pullRequestId !== route.pullRequestId
      || page.after !== route.after || !Array.isArray(page.comments) || page.comments.length > 25) return null;
  let previous = BigInt(route.after ?? 0);
  for (const comment of page.comments) {
    if (!isReviewComment(comment) || BigInt(comment.id) <= previous) return null;
    previous = BigInt(comment.id);
  }
  const link = page._links?.next;
  if (link == null) return { comments: page.comments };
  if (page.comments.length !== 25 || typeof link.href !== 'string') return null;
  try {
    const url = new URL(link.href, resource);
    const after = page.comments.at(-1).id;
    const expected = new URL(resource);
    expected.searchParams.set('after', after);
    if (url.origin !== resource.origin || url.pathname !== resource.pathname || url.hash || url.username || url.password
        || url.searchParams.size !== expected.searchParams.size
        || [...expected.searchParams].some(([name, value]) => url.searchParams.get(name) !== value)) return null;
    return { comments: page.comments, nextAfter: after };
  } catch {
    return null;
  }
}

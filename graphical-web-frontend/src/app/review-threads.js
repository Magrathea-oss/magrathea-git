import { conversationPage, isCommentId, validLineAnchor } from './review-conversation.js';

const validVersion = v => v === '0' || isCommentId(v);
const UPDATE = 'urn:magrathea-git:rel:update-thread';

export function threadResource(comment, conversation) {
  const root = comment?.threadRootId ?? (validLineAnchor(comment?.anchor) ? comment.id : null);
  const link = comment?._links?.['urn:magrathea-git:rel:review-thread']?.href;
  if (!isCommentId(root) || !conversation || typeof link !== 'string') return null;
  try {
    const expected = new URL('threads/' + root, conversation);
    return new URL(link, conversation).href === expected.href ? { root, href: expected.href } : null;
  } catch { return null; }
}

export function threadPage(page, route, resource, after) {
  if (page?.rootId !== resource.root || !['OPEN', 'RESOLVED'].includes(page.status) || !validVersion(page.version)
      || !validLineAnchor(page.opening?.anchor) || page.opening.id !== resource.root
      || typeof page.opening.body !== 'string' || typeof page.opening.authorId !== 'string') return null;
  const result = conversationPage(page, { ...route, after }, new URL(resource.href));
  if (!result || result.comments.some(comment => comment.threadRootId !== resource.root || comment.anchor !== undefined)) return null;
  const expected = new URL(resource.href);
  if (after) expected.searchParams.set('after', after);
  const writable = page._links?.[UPDATE];
  if (page._links?.self?.href !== expected.href || (writable !== undefined && writable?.href !== resource.href)) return null;
  return { ...result, opening: page.opening, status: page.status, version: page.version, writable: Boolean(writable) };
}

export function matchesThreadResult(receipt, route, resource, command) {
  if (receipt?.repositoryId !== route.repositoryId || receipt.pullRequestId !== route.pullRequestId
      || receipt.rootId !== resource.root || receipt.operation !== command.operation || receipt.expectedVersion !== command.expectedVersion
      || !validVersion(command.expectedVersion) || !isCommentId(receipt.version)
      || BigInt(receipt.version) !== BigInt(command.expectedVersion) + 1n) return false;
  if (receipt.status !== (command.operation === 'RESOLVE' ? 'RESOLVED' : 'OPEN')) return false;
  if (command.operation === 'REPLY') return receipt.body === command.body && isCommentId(receipt.replyId)
    && (receipt.after === undefined || isCommentId(receipt.after) && BigInt(receipt.after) < BigInt(receipt.replyId));
  return ['RESOLVE', 'REOPEN'].includes(command.operation) && receipt.body === undefined && receipt.replyId === undefined && receipt.after === undefined;
}

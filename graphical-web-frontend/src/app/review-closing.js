import { conversationResource } from './review-conversation.js';

export function closeReviewResource(detail, collection) {
  const href = detail?._links?.['urn:magrathea-git:rel:close-pull-request']?.href;
  if (detail?.status !== 'OPEN' || typeof href !== 'string' || !href.trim()) return null;
  const conversation = conversationResource(detail, collection);
  if (!conversation) return null;
  try {
    const target = new URL('close', conversation);
    return new URL(href, conversation).href === target.href ? target : null;
  } catch {
    return null;
  }
}

export function matchesCloseReceipt(receipt, route, targetRef) {
  return receipt?.repositoryId === route.repositoryId && receipt.pullRequestId === route.pullRequestId
    && receipt.targetRef === targetRef && receipt.status === 'CLOSED';
}

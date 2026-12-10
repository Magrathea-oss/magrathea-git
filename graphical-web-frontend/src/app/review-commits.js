import { conversationResource } from './review-conversation.js';
import { isRecordedCommit } from './review-opening.js';

const pageSize = 32;
const lastPage = 64;

export function isReviewCommitPage(number) {
  return Number.isInteger(number) && number >= 1 && number <= lastPage;
}

export function reviewCommitsUrl(resource, number) {
  const url = new URL(resource);
  if (number > 1) url.searchParams.set('commitPage', String(number));
  return url;
}

export function reviewCommitsResource(detail, collection) {
  const conversation = conversationResource(detail, collection);
  if (!conversation || !isRecordedCommit(detail.sourceTip) || !isRecordedCommit(detail.targetTip)) return null;
  const resource = new URL('commits', conversation);
  return matchesLink(detail._links?.['urn:magrathea-git:rel:review-commits'], resource) ? resource : null;
}

function matchesLink(link, expected) {
  if (typeof link?.href !== 'string' || !link.href.trim()) return false;
  try { return new URL(link.href, expected).href === expected.href; }
  catch { return false; }
}

export function reviewCommitsPage(body, route, resource, detail) {
  const number = route.commitPage;
  if (!isReviewCommitPage(number) || body?.commitPage !== number || body.repositoryId !== route.repositoryId
    || body.pullRequestId !== route.pullRequestId || body.target !== detail.targetTip || body.head !== detail.sourceTip
    || !Array.isArray(body.commits)) return null;
  const offset = (number - 1) * pageSize;
  const total = body.total;
  if (total === undefined ? number !== 1 || body.commits.length !== 0
    : !Number.isSafeInteger(total) || total < offset || body.commits.length !== Math.min(pageSize, total - offset)
      || (number > 1 && body.commits.length === 0)) return null;
  const ids = new Set();
  for (const commit of body.commits) {
    if (!isRecordedCommit(commit?.objectId) || ids.has(commit.objectId)
      || ![commit.title, commit.author, commit.authoredAt].every(value => typeof value === 'string')) return null;
    ids.add(commit.objectId);
  }
  const links = body._links;
  const previous = number > 1 ? number - 1 : null;
  const next = number < lastPage && total > offset + body.commits.length ? number + 1 : null;
  if (!matchesLink(links?.self, reviewCommitsUrl(resource, number))
    || (previous ? !matchesLink(links?.prev, reviewCommitsUrl(resource, previous)) : links?.prev != null)
    || (next ? !matchesLink(links?.next, reviewCommitsUrl(resource, next)) : links?.next != null)) return null;
  return { number, total, commits: body.commits, previous, next };
}

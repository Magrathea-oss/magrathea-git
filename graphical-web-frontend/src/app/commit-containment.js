import { sameOriginReviewUrl } from './review-page-links.js';
import { format } from './route-codec.js';

export function commitContainmentLink(detail, kind) {
  const resource = 'commit-containing-' + kind;
  const link = detail?._links?.['urn:magrathea-git:rel:' + resource];
  const url = containmentUrl(link, detail, kind);
  return url?.searchParams.size === 1 ? url.href : null;
}

function containmentUrl(link, detail, kind) {
  const url = sameOriginReviewUrl(link?.href);
  return url && link.templated !== true && url.pathname === `/api/repositories/${detail.repositoryId}/commit-containing-${kind}`
    && url.searchParams.getAll('commitId').length === 1 && url.searchParams.get('commitId') === detail.objectId ? url : null;
}

function cursorFrom(url) {
  if (!url || url.searchParams.size !== 2) return null;
  const match = /^v1-(0|[1-9][0-9]{0,3})-([0-9a-f]{64})$/u.exec(url.searchParams.get('cursor') ?? '');
  return match && Number(match[1]) < 1024 ? { index: Number(match[1]), generation: match[2] } : null;
}

export function commitContainmentPage(response, detail, kind, requestedHref) {
  const page = response?.[kind];
  const requested = cursorFrom(sameOriginReviewUrl(requestedHref));
  const pageIndex = requested?.index ?? 0;
  if (response?.repositoryId !== detail.repositoryId || response.commitId !== detail.objectId
      || response.page !== pageIndex + 1
      || !Array.isArray(page?.items) || !Number.isInteger(page.limit) || page.limit < 1 || page.limit > 16
      || typeof page.hasMore !== 'boolean' || page.items.length > page.limit || (page.hasMore && page.items.length !== page.limit)
      || (pageIndex > 0 && page.items.length === 0)) return null;
  const next = containmentUrl(response._links?.next, detail, kind);
  const previous = containmentUrl(response._links?.prev, detail, kind);
  const nextCursor = cursorFrom(next);
  const previousCursor = cursorFrom(previous);
  if (page.hasMore ? nextCursor?.index !== pageIndex + 1 : response._links?.next != null) return null;
  if (pageIndex > 0 ? previousCursor?.index !== pageIndex - 1 : response._links?.prev != null) return null;
  if (requested && [nextCursor, previousCursor].some(cursor => cursor && cursor.generation !== requested.generation)) return null;
  const seen = new Set();
  const entries = [];
  const prefix = kind === 'tags' ? 'refs/tags/' : 'refs/heads/';
  for (const entry of page.items) {
    if (typeof entry?.shortName !== 'string' || !entry.shortName || entry.fullRefName !== prefix + entry.shortName
        || seen.has(entry.fullRefName)) return null;
    seen.add(entry.fullRefName);
    const commitId = kind === 'tags' ? tagCommit(entry) : entry.fullCommitOid;
    if (!commitId) return null;
    try {
      entries.push({ name: entry.shortName, ref: entry.fullRefName,
        href: format({ kind: 'repository-revision-code', repositoryId: detail.repositoryId, commitId }) });
    } catch {
      return null;
    }
  }
  return { entries, hasMore: page.hasMore, page: pageIndex + 1, next: next?.href, prev: previous?.href };
}

function tagCommit(entry) {
  if (entry.peeledType !== 'commit' || typeof entry.fullDirectOid !== 'string'
      || !/^[0-9a-f]{40}$/u.test(entry.fullDirectOid)) return undefined;
  if (entry.form === 'annotated' || (entry.form === 'lightweight' && entry.fullDirectOid === entry.fullPeeledOid)) {
    return entry.fullPeeledOid;
  }
  return undefined;
}

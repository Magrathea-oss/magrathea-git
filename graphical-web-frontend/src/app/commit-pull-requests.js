import { reviewDetailRoute, sameOriginReviewUrl } from './review-page-links.js';

const COMMIT_REVIEWS_REL = 'urn:magrathea-git:rel:commit-pull-requests';
const PAGE_LIMIT = 50;
const ASSOCIATIONS = ['recorded-source', 'integrated-source', 'merge-result'];
const STATUSES = ['OPEN', 'CLOSED', 'MERGED'];

function scopedLink(href, detail, after) {
  const url = sameOriginReviewUrl(href);
  return url?.pathname === `/api/repositories/${detail.repositoryId}/commit-pull-requests`
    && url.searchParams.size === (after == null ? 1 : 2)
    && url.searchParams.get('commitId') === detail.objectId
    && url.searchParams.get('after') === after;
}

export function commitReviewLink(detail) {
  const link = detail?._links?.[COMMIT_REVIEWS_REL];
  return link && link.templated !== true && scopedLink(link.href, detail, null) ? link.href : null;
}

export function commitReviewPage(representation, detail, after) {
  const rows = representation?.pullRequests;
  if (representation?.repositoryId !== detail.repositoryId || representation?.canonicalPath !== detail.canonicalPath
      || representation?.commitId !== detail.objectId || representation?.page?.limit !== PAGE_LIMIT
      || (representation.page.after ?? null) !== after || !Array.isArray(rows) || rows.length > PAGE_LIMIT) return null;

  const entries = [];
  const seen = new Set(after == null ? [] : [after]);
  for (const row of rows) {
    const id = row?.pullRequestId;
    const roles = row?.associations;
    if (typeof id !== 'string' || !id || seen.has(id) || typeof row.title !== 'string' || !STATUSES.includes(row.status)
        || !Array.isArray(roles) || !roles.length || new Set(roles).size !== roles.length
        || roles.some(role => !ASSOCIATIONS.includes(role) || (row.status !== 'MERGED' && role !== 'recorded-source'))) return null;
    const href = reviewDetailRoute(detail.repositoryId, id, row._links?.self?.href);
    if (!href) return null;
    seen.add(id);
    entries.push({ id, href, title: row.title || id, status: row.status, roles });
  }
  const next = representation._links?.next?.href;
  const last = entries.at(-1)?.id;
  if (next != null && (rows.length !== PAGE_LIMIT || !scopedLink(next, detail, last))) return null;
  return { entries, next: next == null ? null : { href: next, after: last } };
}

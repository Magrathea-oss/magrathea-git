import { reviewDetailRoute, sameOriginReviewUrl } from './review-page-links.js';

const BRANCH_REVIEWS_REL = 'urn:magrathea-git:rel:branch-pull-requests';
const TEMPLATE_SUFFIX = '{?sourceRef,sourceTip,after}';
const PAGE_LIMIT = 50;

export function branchReviewTemplate(inventory) {
  const link = inventory?._links?.[BRANCH_REVIEWS_REL];
  if (link?.templated !== true || typeof link.href !== 'string' || !link.href.endsWith(TEMPLATE_SUFFIX)) return null;
  const url = sameOriginReviewUrl(link.href.slice(0, -TEMPLATE_SUFFIX.length));
  return url?.pathname === `/api/repositories/${inventory.repositoryId}/branch-pull-requests` && !url.search
    ? link.href : null;
}

export function branchReviewPage(representation, repository, branch, after) {
  const { repositoryId, canonicalPath } = repository;
  const { ref, commitId } = branch;
  const rows = representation?.pullRequests;
  if (representation?.repositoryId !== repositoryId || representation?.canonicalPath !== canonicalPath
    || representation?.sourceRef !== ref || representation?.sourceTip !== commitId
    || representation?.page?.limit !== PAGE_LIMIT || (representation.page.after ?? null) !== after
    || !Array.isArray(rows) || rows.length > PAGE_LIMIT) return null;

  const entries = [];
  const seen = new Set(after == null ? [] : [after]);
  for (const row of rows) {
    const id = row?.pullRequestId;
    if (typeof id !== 'string' || !id || seen.has(id) || typeof row.title !== 'string') return null;
    const href = reviewDetailRoute(repositoryId, id, row._links?.self?.href);
    if (!href) return null;
    entries.push({ id, href, title: row.title || id });
    seen.add(id);
  }

  const nextHref = representation._links?.next?.href;
  const last = entries.at(-1)?.id;
  const next = sameOriginReviewUrl(nextHref);
  if (nextHref != null && (rows.length !== PAGE_LIMIT || !next
    || next.pathname !== `/api/repositories/${repositoryId}/branch-pull-requests`
    || next.searchParams.size !== 3 || next.searchParams.get('after') !== last
    || next.searchParams.get('sourceRef') !== ref || next.searchParams.get('sourceTip') !== commitId)) return null;
  return { entries, next: next ? { href: nextHref, after: last } : null };
}

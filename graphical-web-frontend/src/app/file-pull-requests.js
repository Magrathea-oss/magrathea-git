import { reviewDetailRoute, sameOriginReviewUrl } from './review-page-links.js';

const REL = 'urn:magrathea-git:rel:file-pull-requests';
const TEMPLATE = '{&targetRef,after}';
const LIMIT = 16;

function scopedFileUrl(href, file) {
  const url = sameOriginReviewUrl(href);
  return url?.pathname === `/api/repositories/${file.repositoryId}/file-pull-requests`
    && url.searchParams.get('commitId') === file.commitId && url.searchParams.get('path') === file.path ? url : null;
}

export function fileReviewLink(file, route) {
  const link = file?._links?.[REL];
  if (route?.kind !== 'repository-blob' || file?.repositoryId !== route.repositoryId || file.commitId !== route.commitId
      || file.path !== route.pathSegments.join('/') || link?.templated !== true || typeof link.href !== 'string'
      || !link.href.endsWith(TEMPLATE)) return null;
  const url = scopedFileUrl(link.href.slice(0, -TEMPLATE.length), file);
  return url?.searchParams.size === 2 ? url : null;
}

export function fileReviewRequest(resource, target) {
  const url = new URL(resource.href);
  url.searchParams.set('targetRef', target);
  return url.href;
}

export function fileReviewPage(value, file, target, after) {
  const page = value?.page;
  const rows = value?.pullRequests;
  if (value?.repositoryId !== file.repositoryId || value.commitId !== file.commitId || value.path !== file.path
      || value.targetRef !== target || page?.limit !== LIMIT || (page.after ?? null) !== after
      || !Number.isInteger(page.scanned) || page.scanned < 0 || page.scanned > LIMIT || typeof page.partial !== 'boolean'
      || !Array.isArray(rows) || rows.length > page.scanned) return null;
  const entries = [];
  const seen = new Set();
  for (const row of rows) {
    const id = row?.pullRequestId;
    if (typeof id !== 'string' || !id || typeof row.title !== 'string' || seen.has(id)) return null;
    const href = reviewDetailRoute(file.repositoryId, id, row._links?.self?.href);
    if (!href) return null;
    entries.push({ id, title: row.title || id, href });
    seen.add(id);
  }
  const nextLink = value._links?.next?.href;
  let next = null;
  if (nextLink != null) {
    const url = scopedFileUrl(nextLink, file);
    const cursor = url?.searchParams.get('after');
    if (url?.searchParams.size !== 4 || url.searchParams.get('targetRef') !== target || page.scanned !== LIMIT
        || !cursor || cursor === after || !/^[0-9a-f]{64}\.[A-Za-z0-9_-]+$/u.test(cursor)) return null;
    next = { href: url.href, after: cursor };
  }
  return { entries, partial: page.partial, next };
}

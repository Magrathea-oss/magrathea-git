import { format } from './route-codec.js';

export function sameOriginReviewUrl(href) {
  if (typeof href !== 'string' || !href) return null;
  const origin = globalThis.location?.origin ?? 'http://localhost';
  try {
    const url = new URL(href, origin);
    return url.origin === origin && !url.username && !url.password && !url.hash ? url : null;
  } catch {
    return null;
  }
}

export function reviewDetailRoute(repositoryId, id, advertisedHref) {
  const link = sameOriginReviewUrl(advertisedHref);
  const detailPath = `/api/repositories/${repositoryId}/pull-requests/`;
  try {
    if (!link?.pathname.startsWith(detailPath) || link.search
        || decodeURIComponent(link.pathname.slice(detailPath.length)) !== id) return null;
    return format({ kind: 'repository-pull-request', repositoryId, pullRequestId: id });
  } catch {
    return null;
  }
}

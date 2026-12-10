import { sameOriginReviewUrl } from './review-page-links.js';

const RELATION = 'urn:magrathea-git:rel:commit-merge-diff';

export function mergeCombinedDiffLink(detail) {
  if (!Array.isArray(detail?.parents) || detail.parents.length < 2 || detail.parents.length > 16) return null;
  const link = detail._links?.[RELATION];
  const url = sameOriginReviewUrl(link?.href);
  return url && link.templated !== true && url.pathname === `/api/repositories/${detail.repositoryId}/commit-merge-diff`
    && url.searchParams.size === 1 && url.searchParams.get('commitId') === detail.objectId ? url.href : null;
}

export function mergeCombinedDiffResult(response, detail) {
  if (response?.repositoryId !== detail.repositoryId || response.commitId !== detail.objectId
      || !Array.isArray(response.parents) || response.parents.length !== detail.parents.length
      || response.parents.some((parent, index) => parent !== detail.parents[index])
      || typeof response.content !== 'string' || response.content.includes('\0')
      || new TextEncoder().encode(response.content).length > 128 * 1024) return null;
  return { content: response.content };
}

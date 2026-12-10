export const isRecordedCommit = value => typeof value === 'string' && /^[0-9a-f]{40}$/u.test(value) && !/^0+$/u.test(value);

export function recordedComparison(review) {
  if (!isRecordedCommit(review?.sourceTip) || !isRecordedCommit(review?.targetTip)) return null;
  return { base: review.targetTip, head: review.sourceTip, method: 'merge-base' };
}

export function reviewOpeningHref(listing, collection, repositoryId) {
  const advertised = listing?._links?.['urn:magrathea-git:rel:open-pull-request']?.href;
  if (listing?.repositoryId !== repositoryId || typeof advertised !== 'string' || !advertised.trim()
      || typeof collection !== 'string' || !collection.trim()) return null;
  try {
    const base = new URL(collection, globalThis.location?.origin ?? 'http://localhost');
    const target = new URL(advertised, base);
    if (base.pathname !== '/api/repositories/' + repositoryId + '/pull-requests' || base.search || base.hash
        || base.username || base.password || target.href !== base.href) return null;
    return target.href;
  } catch { return null; }
}

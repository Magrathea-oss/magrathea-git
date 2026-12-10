const SEARCH_SUFFIX = '{?state,q,cursor}';

export function isReviewTitleQuery(value) {
  return typeof value === 'string' && Boolean(value.trim()) && [...value].length <= 128
    && !/[\u0000-\u001f\u007f-\u009f]/u.test(value);
}

export function reviewCollectionHref(code, route) {
  const state = route?.reviewState ?? 'open';
  const collectionHref = { open: code?.pullRequests, closed: code?.closedPullRequests, merged: code?.mergedPullRequests }[state];
  const title = route?.reviewQuery;
  if (title == null) return collectionHref;
  if (state === 'merged' && !collectionHref) return null;
  if (!code?.reviewSearch?.endsWith(SEARCH_SUFFIX) || typeof code.pullRequests !== 'string' || !isReviewTitleQuery(title)) return null;
  try {
    const origin = globalThis.location?.origin ?? 'http://localhost';
    const collection = new URL(code.pullRequests, origin);
    const advertised = new URL(code.reviewSearch.slice(0, -SEARCH_SUFFIX.length), origin);
    if (collection.href !== advertised.href || collection.search || collection.hash || collection.username || collection.password) return null;
    return collection.href + '?state=' + state + '&q=' + encodeURIComponent(title);
  } catch {
    return null;
  }
}

// A continuation belongs to the same repository collection and its last visible review.
export function nextReviewPage(listing, collection, repositoryId) {
  const href = listing?._links?.next?.href;
  const state = listing?.state ?? 'open';
  const terminal = state === 'closed' || state === 'merged';
  const last = Array.isArray(listing?.pullRequests) ? listing.pullRequests.at(-1) : null;
  const searched = typeof listing?.q === 'string';
  const after = terminal || searched ? last?.pullRequestId : last;
  if (listing?.repositoryId !== repositoryId || listing?.page?.truncated !== true
    || typeof collection !== 'string' || typeof href !== 'string' || typeof after !== 'string' || !after) return null;
  try {
    const base = new URL(collection, globalThis.location?.origin ?? 'http://localhost');
    const target = new URL(href, base);
    if (target.origin !== base.origin || target.pathname !== base.pathname || target.hash || target.username || target.password) return null;
    const scope = searched ? { state, q: listing.q } : terminal ? { state } : {};
    const keys = Object.keys(scope);
    const cursor = terminal || searched ? 'cursor' : 'after';
    if (base.searchParams.size !== keys.length || target.searchParams.size !== keys.length + 1
      || target.searchParams.get(cursor) !== after
      || keys.some(key => base.searchParams.get(key) !== scope[key] || target.searchParams.get(key) !== scope[key])) return null;
    return { after, href };
  } catch {
    return null;
  }
}

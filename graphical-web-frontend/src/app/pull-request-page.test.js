import { describe, expect, it } from 'vitest';
import { nextReviewPage, reviewCollectionHref } from './pull-request-page.js';
import { format, parse } from './route-codec.js';

const id = '11111111-2222-4333-8444-555555555555';
const collection = `https://example.test/api/repositories/${id}/pull-requests`;
const after = '050 +&';
const href = collection + '?after=050%20%2B%26';
const listing = { repositoryId: id, page: { truncated: true }, pullRequests: ['042', after], _links: { next: { href } } };

describe('open review pages', () => {
  it('round trips the repository-local anchor independently of a detail route', () => {
    const descriptor = { kind: 'repository-pull-requests', repositoryId: id, after };
    expect(parse(format(descriptor))).toEqual(descriptor);
    expect(parse(`#/repositories/${id}/pull-requests/after`).pullRequestId).toBe('after');
    expect(nextReviewPage(listing, collection, id)).toEqual({ after, href });
  });

  it('requires a same-collection next link for the displayed last row', () => {
    for (const candidate of [href.replace('example.test', 'other.test'), href.replace('/pull-requests', '/commits'),
      href + '&after=042', href + '#fragment', collection + '?after=042', 'https://[']) {
      expect(nextReviewPage({ ...listing, _links: { next: { href: candidate } } }, collection, id)).toBeNull();
    }
    for (const changes of [{ repositoryId: 'other' }, { page: { truncated: false } }, { pullRequests: [] }, { _links: {} }]) {
      expect(nextReviewPage({ ...listing, ...changes }, collection, id)).toBeNull();
    }
  });
});

describe('closed review pages', () => {
  const closedCollection = collection + '?state=closed';
  const closedHref = closedCollection + '&cursor=050%20%2B%26';
  const closedListing = {
    ...listing,
    state: 'closed',
    pullRequests: [{ pullRequestId: after, title: 'Archived review', status: 'MERGED' }],
    _links: { next: { href: closedHref } },
  };

  it('keeps the closed cursor in a route distinct from a review named closed', () => {
    const descriptor = { kind: 'repository-pull-requests', repositoryId: id, reviewState: 'closed', after };
    expect(format(descriptor)).toBe(`#/repositories/${id}/pull-requests/list/closed/after/050%20%2B%26`);
    expect(parse(format(descriptor))).toEqual(descriptor);
    expect(parse(`#/repositories/${id}/pull-requests/closed`).pullRequestId).toBe('closed');
    expect(nextReviewPage(closedListing, closedCollection, id)).toEqual({ after, href: closedHref });
  });

  it('requires the closed collection and the exact visible cursor', () => {
    expect(nextReviewPage(closedListing, collection, id)).toBeNull();
    for (const candidate of [href, closedHref + '&state=closed', closedCollection + '&cursor=042']) {
      expect(nextReviewPage({ ...closedListing, _links: { next: { href: candidate } } }, closedCollection, id)).toBeNull();
    }
  });
});

describe('review title pages', () => {
  it('round trips literal query text and expands only the advertised collection', () => {
    const query = 'Édition %_/draft? #7';
    const route = { kind: 'repository-pull-requests', repositoryId: id, reviewQuery: query, after };
    expect(parse(format(route))).toEqual(route);
    expect(format(route)).toContain('/list/open/search/%C3%89dition%20%25_%2Fdraft%3F%20%237/after/');
    const code = { pullRequests: collection, reviewSearch: collection + '{?state,q,cursor}' };
    expect(reviewCollectionHref(code, route)).toBe(collection + '?state=open&q=' + encodeURIComponent(query));
    expect(reviewCollectionHref({ ...code, reviewSearch: code.reviewSearch.replace('example.test', 'foreign.test') }, route)).toBeNull();
  });

  it('accepts only a continuation for the displayed search and its final visible result', () => {
    const base = collection + '?state=open&q=%C3%A9dition%20%25_';
    const next = base + '&cursor=050%20%2B%26';
    const searched = { ...listing, state: 'open', q: 'édition %_', pullRequests: [{ pullRequestId: after }],
      _links: { next: { href: next } } };
    expect(nextReviewPage(searched, base, id)).toEqual({ after, href: next });
    for (const href of [next.replace('state=open', 'state=closed'), next.replace('%25_', 'other'), next + '&q=again']) {
      expect(nextReviewPage({ ...searched, _links: { next: { href } } }, base, id)).toBeNull();
    }
  });
});

import { describe, expect, it } from 'vitest';
import { format, parse } from './route-codec.js';
import { reviewCommitsPage, reviewCommitsResource, reviewCommitsUrl } from './review-commits.js';

const route = { kind: 'repository-pull-request', repositoryId: '11111111-2222-4333-8444-555555555555',
  pullRequestId: 'review & code', commitPage: 2 };
const collection = 'https://example.test/api/repositories/' + route.repositoryId + '/pull-requests';
const child = collection + '/' + encodeURIComponent(route.pullRequestId);
const resource = new URL(child + '/commits');
const relation = 'urn:magrathea-git:rel:review-commits';
const detail = { pullRequestId: route.pullRequestId, targetTip: 'a'.repeat(40), sourceTip: 'b'.repeat(40), _links: {
  [relation]: { href: resource.href }, 'urn:magrathea-git:rel:conversation': { href: child + '/conversation' },
} };
const commit = { objectId: 'c'.repeat(40), title: 'Recorded change', author: 'Operator', authoredAt: '2026-11-21T21:50:00Z' };
const page = { repositoryId: route.repositoryId, pullRequestId: route.pullRequestId, commitPage: 2,
  target: detail.targetTip, head: detail.sourceTip, total: 33, commits: [commit], _links: {
    self: { href: reviewCommitsUrl(resource, 2).href }, prev: { href: resource.href },
  } };

describe('recorded review commits', () => {
  it('accepts only the authorized commits child of the exact review', () => {
    expect(reviewCommitsResource(detail, collection).href).toBe(resource.href);
    for (const href of [child + '/files', resource.href + '?commitPage=2', resource.href.replace('example.test', 'elsewhere.test')]) {
      expect(reviewCommitsResource({ ...detail, _links: { ...detail._links, [relation]: { href } } }, collection)).toBeNull();
    }
  });

  it('pins the pair and validates the page position, rows and adjacent link', () => {
    expect(reviewCommitsPage(page, route, resource, detail)).toMatchObject({ previous: 1, next: null, commits: [commit] });
    for (const change of [{ head: detail.targetTip }, { pullRequestId: 'other' }, { commitPage: 3 }, { total: 34 },
      { total: 34, commits: [commit, commit] }, { _links: { ...page._links, prev: { href: child + '/files' } } }]) {
      expect(reviewCommitsPage({ ...page, ...change }, route, resource, detail)).toBeNull();
    }
  });

  it('keeps an unavailable graph distinct from an observed empty range', () => {
    const first = { ...page, commitPage: 1, total: undefined, commits: [], _links: { self: { href: resource.href } } };
    const primary = { ...route, commitPage: 1 };
    expect(reviewCommitsPage(first, primary, resource, detail)?.total).toBeUndefined();
    expect(reviewCommitsPage({ ...first, total: 0 }, primary, resource, detail)?.total).toBe(0);
  });

  it('round trips an exact review commit page and rejects ambiguous or noncanonical routes', () => {
    const href = format(route);
    expect(parse(href)).toEqual(route);
    for (const invalid of ['0', '02', '65', '2e0']) expect(() => parse(href.replace(/2$/u, invalid))).toThrow();
    expect(() => format({ ...route, filePage: 2 })).toThrow();
  });
});

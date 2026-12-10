import { describe, expect, it } from 'vitest';
import { reviewersPage, reviewersResource } from './reviewers.js';

const collection = 'https://example.test/api/repositories/r/pull-requests';
const route = { repositoryId: 'r', pullRequestId: 'review ?' };
const url = collection + '/review%20%3F/reviewers';
const person = { principal: '142563b0-de95-4b76-8827-bc55d3034bf4', subject: 'Alex', issuer: 'https://identity.example', requested: false };

describe('Reviewers', () => {
  it('scopes an advertised panel to the exact review and collection', () => {
    const detail = href => ({ ...route, _links: {
      'urn:magrathea-git:rel:conversation': { href: url.replace('/reviewers', '/conversation') },
      'urn:magrathea-git:rel:reviewers': { href },
    } });
    expect(reviewersResource(detail(url), collection).href).toBe(url);
    for (const href of [undefined, url + '?actor=x', url + '#x', url.replace('example.test', 'other.test'),
      url.replace('review%20%3F', 'sibling')]) expect(reviewersResource(detail(href), collection)).toBeNull();
  });
  it('requires a scoped, bounded page and complete identities in search results', () => {
    const response = { ...route, matches: [person], canNarrowByIssuer: false };
    expect(reviewersPage(response, route, true)).toBe(response);
    for (const change of [{ repositoryId: 'other' }, { pullRequestId: 'other' }, { matches: Array(21).fill(person) },
      { matches: [{ ...person, subject: null }] }, { canNarrowByIssuer: true }]) {
      expect(reviewersPage({ ...response, ...change }, route, true)).toBeNull();
    }
    expect(reviewersPage({ ...route, reviewers: [{ ...person, subject: null, issuer: null }] }, route, false)).toBeTruthy();
    expect(reviewersPage({ ...route, reviewers: [person], next: person.principal }, route, false)).toBeNull();
  });
});

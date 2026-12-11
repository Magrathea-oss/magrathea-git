import { describe, expect, it } from 'vitest';
import { recoverableReviewCollection, recoverableReviewSearch } from './router.js';

const id = '11111111-2222-3333-4444-555555555555';
const path = `/api/repositories/${id}/pull-requests`;
const origin = globalThis.location?.origin ?? 'http://localhost';
const base = new URL(path, origin).href;
const collection = 'urn:magrathea-git:rel:recover-pull-requests';
const search = 'urn:magrathea-git:rel:recover-search-pull-requests';
const repo = (first, second) => ({ repositoryId: id, _links: { [collection]: first, [search]: second } });

describe('temporary review recovery relations', () => {
  it('accepts only scoped, separately advertised recovery links', () => {
    const value = repo({ href: path, templated: false }, { href: path + '{?state,q,cursor}', templated: true });
    expect(recoverableReviewCollection(value)).toBe(base);
    expect(recoverableReviewSearch(value, base)).toBe(path + '{?state,q,cursor}');
  });

  it('rejects foreign, sibling and ambiguous targets', () => {
    for (const href of [`https://foreign.invalid${path}`, path.replace(id, '22222222-2222-3333-4444-555555555555'),
      `${path}?state=closed`, `${path}#x`]) {
      expect(recoverableReviewCollection(repo({ href, templated: false }))).toBeNull();
    }
    for (const href of [`https://foreign.invalid${path}{?state,q,cursor}`, `${path}{?q,state,cursor}`,
      `${path}?other=x{?state,q,cursor}`]) {
      expect(recoverableReviewSearch(repo(null, { href, templated: true }), base)).toBeNull();
    }
    expect(recoverableReviewCollection(repo({ href: path, templated: true }))).toBeNull();
  });
});

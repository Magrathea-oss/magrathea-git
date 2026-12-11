import { describe, expect, it } from 'vitest';
import { individualReviewBase } from './router.js';

const id = '11111111-2222-3333-4444-555555555555';
const base = `/api/repositories/${id}/pull-requests`;
const rel = 'urn:magrathea-git:rel:pull-request-detail';
const repository = link => ({ repositoryId: id, _links: { [rel]: link } });

describe('individual review template boundary', () => {
  it('accepts a same-origin path template without a list link', () => {
    expect(individualReviewBase(repository({ href: `${base}{/pullRequestId}`, templated: true })))
      .toBe(new URL(base, globalThis.location?.origin ?? 'http://localhost').href);
  });

  it('rejects foreign, sibling, ambiguous and non-template links', () => {
    for (const href of [
      `https://foreign.invalid${base}{/pullRequestId}`,
      `${base.replace(id, '22222222-2222-3333-4444-555555555555')}{/pullRequestId}`,
      `${base}?state=open{/pullRequestId}`,
      `${base}#fragment{/pullRequestId}`,
      `${base}{/other}`,
      `${base}/child{/pullRequestId}`,
    ]) expect(individualReviewBase(repository({ href, templated: true }))).toBeNull();
    expect(individualReviewBase(repository({ href: `${base}{/pullRequestId}`, templated: false }))).toBeNull();
  });
});

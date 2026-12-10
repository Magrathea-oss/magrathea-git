import { describe, expect, it } from 'vitest';
import { closeReviewResource, matchesCloseReceipt } from './review-closing.js';

const repositoryId = '11111111-2222-4333-8444-555555555555';
const pullRequestId = 'review 42';
const collection = `https://forge.test/api/repositories/${repositoryId}/pull-requests`;
const review = collection + '/review%2042';
const rel = 'urn:magrathea-git:rel:close-pull-request';
const detail = { repositoryId, pullRequestId, status: 'OPEN', _links: {
  'urn:magrathea-git:rel:conversation': { href: review + '/conversation' },
  [rel]: { href: review + '/close' },
} };

describe('review closure protocol', () => {
  it('requires the advertised same-origin close relation for the exact open review', () => {
    expect(closeReviewResource(detail, collection)?.href).toBe(review + '/close');
    expect(closeReviewResource({ ...detail, status: 'CLOSED' }, collection)).toBeNull();
    for (const href of [review + '/close?review=other', collection + '/another/close', 'https://other.test/close']) {
      const links = { ...detail._links, [rel]: { href } };
      expect(closeReviewResource({ ...detail, _links: links }, collection)).toBeNull();
    }
  });

  it('confirms only a closed result for the exact repository, review and target', () => {
    const targetRef = 'refs/heads/main';
    const receipt = { repositoryId, pullRequestId, targetRef, status: 'CLOSED' };
    expect(matchesCloseReceipt(receipt, detail, targetRef)).toBe(true);
    for (const change of [{ status: 'MERGED' }, { repositoryId: 'another' },
      { pullRequestId: 'different-review' }, { targetRef: 'refs/heads/next' }]) {
      expect(matchesCloseReceipt({ ...receipt, ...change }, detail, targetRef)).toBe(false);
    }
  });
});

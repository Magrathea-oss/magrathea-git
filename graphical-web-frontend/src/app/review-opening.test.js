import { describe, expect, it } from 'vitest';
import { recordedComparison, reviewOpeningHref } from './review-opening.js';

const repositoryId = 'b4f11fcb-2a24-4908-aef2-efff72c04ddb';
const collection = 'https://example.test/api/repositories/' + repositoryId + '/pull-requests';
const link = href => ({ repositoryId, _links: { 'urn:magrathea-git:rel:open-pull-request': { href } } });

describe('open a review', () => {
  it('requires an advertised action for the exact repository collection', () => {
    expect(reviewOpeningHref(link(collection), collection, repositoryId)).toBe(collection);
    for (const href of ['', ' ', collection + '?after=42', collection + '/42', collection.replace('example.test', 'other.test')]) {
      expect(reviewOpeningHref(link(href), collection, repositoryId)).toBeNull();
    }
    expect(reviewOpeningHref(link(collection), collection, 'other')).toBeNull();
    expect(reviewOpeningHref(link(collection + '/42'), collection + '/42', repositoryId)).toBeNull();
  });

  it('compares the stored target to the stored source and omits unknown historical commits', () => {
    const pair = { sourceTip: 'a'.repeat(40), targetTip: 'b'.repeat(40) };
    expect(recordedComparison(pair)).toEqual({ base: pair.targetTip, head: pair.sourceTip, method: 'merge-base' });
    for (const tip of [null, '', '0'.repeat(40), 'HEAD', 'bad', 'A'.repeat(40)]) {
      expect(recordedComparison({ ...pair, sourceTip: tip })).toBeNull();
      expect(recordedComparison({ ...pair, targetTip: tip })).toBeNull();
    }
  });
});

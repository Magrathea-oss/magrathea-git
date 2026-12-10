import { describe, expect, it } from 'vitest';
import { repositoryRevisions } from './repository-revisions.js';

const repository = { repositoryId: 'repository-one', canonicalPath: 'team/project' };
const oid = '1234567890123456789012345678901234567890';
function source() {
  return { representation: {
    ...repository,
    branches: { limit: 64, hasMore: true, items: [
      { fullRefName: 'refs/heads/topic/name', shortName: 'topic/name', fullCommitOid: oid },
    ] },
    tags: { limit: 64, hasMore: false, items: [
      { fullRefName: 'refs/tags/release', shortName: 'release', form: 'annotated', peeledType: 'commit', fullPeeledOid: oid },
      { fullRefName: 'refs/tags/document', shortName: 'document', form: 'lightweight', peeledType: 'blob', fullPeeledOid: oid },
    ] },
  } };
}

describe('revision discovery projection admission', () => {
  it('retains the bounded window and typed eligibility without treating a ref name as snapshot identity', () => {
    const groups = repositoryRevisions(repository, source());
    expect(groups[0].truncated).toBe(true);
    expect(groups[0].options[0]).toMatchObject({ commitId: oid, ref: 'refs/heads/topic/name', selectable: true });
    expect(groups[1].options.map(option => option.selectable)).toEqual([true, false]);
  });

  it('conceals stale, failed, and differently identified ref responses', () => {
    for (const overrides of [{ offline: true }, { loading: true }]) {
      expect(repositoryRevisions(repository, { ...source(), ...overrides })).toBeNull();
    }
    for (const key of ['repositoryId', 'canonicalPath']) {
      const input = source();
      input.representation[key] = 'different';
      expect(repositoryRevisions(repository, input)).toBeNull();
    }
  });

  it('rejects duplicate refs and malformed object identity without publishing partial choices', () => {
    const duplicate = source();
    duplicate.representation.branches.items.push(duplicate.representation.branches.items[0]);
    expect(repositoryRevisions(repository, duplicate)).toBeNull();
    const malformed = source();
    malformed.representation.tags.items[0].fullPeeledOid = 'HEAD~1';
    expect(repositoryRevisions(repository, malformed)).toBeNull();
  });

  it('rejects an oversized or unbounded ref window', () => {
    for (const limit of [0, 65, undefined]) {
      const input = source();
      input.representation.branches.limit = limit;
      expect(repositoryRevisions(repository, input)).toBeNull();
    }
    const input = source();
    input.representation.tags.limit = 1;
    expect(repositoryRevisions(repository, input)).toBeNull();
  });
});

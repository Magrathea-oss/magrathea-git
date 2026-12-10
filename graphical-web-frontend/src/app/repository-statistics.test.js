import { describe, expect, it } from 'vitest';
import { hostedStorageMeasurement, repositoryStatistics } from './repository-statistics.js';
import { createRouter } from './router.js';

const id = '11111111-1111-4111-8111-111111111111';
const otherId = '22222222-2222-4222-8222-222222222222';
const snapshot = {
  repositoryId: id, branch: 'refs/heads/main', commitId: 'b'.repeat(40), observedAt: '2026-11-19T05:00:00.123456789Z',
  branches: { status: 'exact', count: 3 }, tags: { status: 'exact', count: 0 }, defaultHistory: { status: 'exact', count: 4 },
};

describe('repository statistics', () => {
  it('keeps dated 64-bit byte totals exact and rejects malformed or partial sizes independently', () => {
    for (const bytes of ['0', '9007199254740993', '9223372036854775807']) {
      const metric = { status: 'measured', bytes, observedAt: snapshot.observedAt };
      expect(hostedStorageMeasurement(metric)).toBe(metric);
    }
    for (const fields of [{ bytes: 10 }, { bytes: '-1' }, { bytes: '01' }, { bytes: '9223372036854775808' },
      { observedAt: 'yesterday' }, { status: 'limit-reached' }, { status: 'unavailable' }]) {
      const metric = { status: 'measured', bytes: '42', observedAt: snapshot.observedAt, ...fields };
      expect(hostedStorageMeasurement(metric)).toBeNull();
      const report = { ...snapshot, hostedStorage: metric };
      expect(repositoryStatistics(report, id)).toBe(report);
    }
    expect(hostedStorageMeasurement({ status: 'limit-reached' })?.status).toBe('limit-reached');
    expect(hostedStorageMeasurement(undefined)).toBeNull();
  });

  it('keeps exact counts and independently limited values', () => {
    expect(repositoryStatistics(snapshot, id)).toBe(snapshot);
    const limited = { ...snapshot, branches: { status: 'limit-reached' } };
    expect(repositoryStatistics(limited, id)).toBe(limited);
  });

  it('accepts an unborn default even with other local branches', () => {
    const { commitId, ...unborn } = { ...snapshot, defaultHistory: { status: 'unborn' } };
    expect(repositoryStatistics(unborn, id)).toBe(unborn);
    expect(repositoryStatistics({ ...unborn, commitId }, id)).toBeNull();
  });

  it('rejects foreign identity, invalid provenance, partial counts and impossible metrics', () => {
    for (const fields of [{ repositoryId: otherId }, { observedAt: '4' }, { branch: 'refs/tags/x' },
      { commitId: 'main' }, { tags: { status: 'unborn' } }, { branches: { status: 'limit-reached', count: 1024 } },
      { tags: { status: 'exact', count: -1 } }, { defaultHistory: { status: 'exact', count: 0 } }]) {
      expect(repositoryStatistics({ ...snapshot, ...fields }, id)).toBeNull();
    }
  });

  it('reads on opening and ignores replies after closing or leaving the repository', async () => {
    function detail(repositoryId, name) {
      return { repositoryId, name, canonicalPath: name, _links: {
        self: { href: `/api/repositories/${repositoryId}` },
        'urn:magrathea-git:rel:statistics': { href: `/api/repositories/${repositoryId}/statistics` },
      } };
    }
    const first = detail(id, 'first');
    const second = detail(otherId, 'second');
    const pending = [];
    let state;
    const router = createRouter({ render: next => { state = next; }, halClient: {
      fetchHref: async href => {
        if (href.endsWith('/statistics')) return new Promise(resolve => pending.push(resolve));
        return href === first._links.self.href ? first : second;
      },
    } });
    await router.goRepository(first);
    expect(pending).toHaveLength(0);
    const closed = router.toggleStatistics();
    await router.toggleStatistics();
    pending[0](snapshot);
    await closed;
    expect(state.statistics).toBeUndefined();
    const late = router.toggleStatistics();
    await router.goRepository(second);
    pending[1](snapshot);
    await late;
    expect(state.representation).toBe(second);
    expect(state.statistics).toBeUndefined();
  });
});

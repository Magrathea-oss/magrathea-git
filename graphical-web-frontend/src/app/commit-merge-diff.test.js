import { describe, expect, it } from 'vitest';
import { mergeCombinedDiffLink, mergeCombinedDiffResult } from './commit-merge-diff.js';

const repositoryId = '12345678-1234-4234-8234-123456789abc';
const objectId = 'a'.repeat(40);
const parents = ['b'.repeat(40), 'c'.repeat(40), 'd'.repeat(40)];
const relation = 'urn:magrathea-git:rel:commit-merge-diff';
const href = `/api/repositories/${repositoryId}/commit-merge-diff?commitId=${objectId}`;
const detail = { repositoryId, objectId, parents, _links: { [relation]: { href } } };
const diff = { repositoryId, commitId: objectId, parents, content: 'diff --cc docs/example.txt\n' };

describe('combined merge diff responses', () => {
  it('requires a same-origin relation for the inspected merge', () => {
    expect(mergeCombinedDiffLink(detail)).toBe('http://localhost' + href);
    expect(mergeCombinedDiffLink({ ...detail, parents: [parents[0]] })).toBeNull();
    expect(mergeCombinedDiffLink({ ...detail, _links: { [relation]: { href: 'https://foreign.invalid' + href } } })).toBeNull();
  });

  it('keeps native text and accepts an empty combined result', () => {
    expect(mergeCombinedDiffResult(diff, detail)).toEqual({ content: diff.content });
    expect(mergeCombinedDiffResult({ ...diff, content: '' }, detail)).toEqual({ content: '' });
  });

  it('rejects a different commit, reordered parents and invalid text', () => {
    expect(mergeCombinedDiffResult({ ...diff, commitId: parents[0] }, detail)).toBeNull();
    expect(mergeCombinedDiffResult({ ...diff, parents: [...parents].reverse() }, detail)).toBeNull();
    expect(mergeCombinedDiffResult({ ...diff, content: 'x'.repeat(128 * 1024 + 1) }, detail)).toBeNull();
    expect(mergeCombinedDiffResult({ ...diff, content: '\0' }, detail)).toBeNull();
  });
});

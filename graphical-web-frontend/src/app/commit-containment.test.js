import { describe, expect, it } from 'vitest';
import { commitContainmentLink, commitContainmentPage } from './commit-containment.js';

const relation = 'urn:magrathea-git:rel:commit-containing-branches';
const repositoryId = '12345678-1234-4234-8234-123456789abc';
const commitId = 'a'.repeat(40);
const tip = 'b'.repeat(40);
const path = `/api/repositories/${repositoryId}/commit-containing-branches?commitId=${commitId}`;
const detail = { repositoryId, objectId: commitId, _links: { [relation]: { href: path } } };
const branch = { shortName: 'main', fullRefName: 'refs/heads/main', fullCommitOid: tip };
const response = { repositoryId, commitId, page: 1, branches: { items: [branch], limit: 16, hasMore: false } };

describe('containing branch responses', () => {
  it('accepts only the same-origin link for the inspected commit', () => {
    expect(commitContainmentLink(detail, 'branches')).toBe('http://localhost' + path);
    expect(commitContainmentLink({ ...detail, objectId: tip }, 'branches')).toBeNull();
    for (const href of ['https://foreign.invalid' + path, path + '&commitId=' + tip]) {
      expect(commitContainmentLink({ ...detail, _links: { [relation]: { href } } }, 'branches')).toBeNull();
    }
  });

  it('pins a containing branch link to its own captured tip', () => {
    expect(commitContainmentPage(response, detail, 'branches')).toEqual({ hasMore: false, page: 1, next: undefined, prev: undefined, entries: [
      { name: 'main', ref: 'refs/heads/main', href: `#/repositories/${repositoryId}/revision/${tip}/code` },
    ] });
  });

  it('conceals foreign, duplicate or incomplete results', () => {
    expect(commitContainmentPage({ ...response, commitId: tip }, detail, 'branches')).toBeNull();
    for (const branches of [
      { ...response.branches, hasMore: true },
      { ...response.branches, items: [branch, branch] },
      { ...response.branches, items: [{ ...branch, fullRefName: 'refs/tags/main' }] },
    ]) {
      expect(commitContainmentPage({ ...response, branches }, detail, 'branches')).toBeNull();
    }
  });
});

const tagRelation = 'urn:magrathea-git:rel:commit-containing-tags';
const tagPath = `/api/repositories/${repositoryId}/commit-containing-tags?commitId=${commitId}`;
const tagDetail = { ...detail, _links: { ...detail._links, [tagRelation]: { href: tagPath } } };
const tag = { shortName: 'release/1', fullRefName: 'refs/tags/release/1', form: 'annotated',
  fullDirectOid: 'c'.repeat(40), fullPeeledOid: tip, peeledType: 'commit' };
const tagResponse = { repositoryId, commitId, page: 1, tags: { items: [tag], limit: 16, hasMore: false } };

describe('containing tag responses', () => {
  it('accepts the concrete same-origin relation scoped to the inspected commit', () => {
    expect(commitContainmentLink(tagDetail, 'tags')).toBe('http://localhost' + tagPath);
    expect(commitContainmentLink(detail, 'tags')).toBeNull();
    for (const href of [path, 'https://foreign.invalid' + tagPath, tagPath + '&commitId=' + tip]) {
      expect(commitContainmentLink({ ...tagDetail, _links: { [tagRelation]: { href } } }, 'tags')).toBeNull();
    }
  });

  it('opens the peeled commit even when the annotation object is different', () => {
    expect(commitContainmentPage(tagResponse, tagDetail, 'tags')).toEqual({ hasMore: false, page: 1, next: undefined, prev: undefined, entries: [
      { name: 'release/1', ref: 'refs/tags/release/1', href: `#/repositories/${repositoryId}/revision/${tip}/code` },
    ] });
  });

  it.each([
    { peeledType: 'blob' }, { fullPeeledOid: 'HEAD' }, { fullDirectOid: 'HEAD' },
    { form: 'lightweight' }, { fullRefName: 'refs/heads/release/1' },
  ])('rejects an invalid tag result %o', replacement => {
    const tags = { ...tagResponse.tags, items: [{ ...tag, ...replacement }] };
    expect(commitContainmentPage({ ...tagResponse, tags }, tagDetail, 'tags')).toBeNull();
  });
});

const generation = 'd'.repeat(64);
const cursor = index => `&cursor=v1-${index}-${generation}`;
const lastTagPage = { ...tagResponse, page: 2, _links: { prev: { href: tagPath + cursor(0) } } };

describe('containing ref continuations', () => {
  it('accepts a predecessor in the requested generation and exact tag endpoint', () => {
    const result = commitContainmentPage(lastTagPage, tagDetail, 'tags', tagPath + cursor(1));
    expect(result).toMatchObject({ page: 2, prev: 'http://localhost' + tagPath + cursor(0), next: undefined });
  });

  it.each([
    path + cursor(0), 'https://foreign.invalid' + tagPath + cursor(0), tagPath + cursor(2),
    tagPath + cursor(0).replace(generation, 'e'.repeat(64)), tagPath + cursor(0) + '&commitId=' + commitId,
  ])('rejects an unscoped predecessor %s', href => {
    const page = { ...lastTagPage, _links: { prev: { href } } };
    expect(commitContainmentPage(page, tagDetail, 'tags', tagPath + cursor(1))).toBeNull();
  });

  it('rejects a response for the wrong page and an absent required continuation', () => {
    expect(commitContainmentPage(lastTagPage, tagDetail, 'tags', tagPath + cursor(2))).toBeNull();
    expect(commitContainmentPage({ ...tagResponse, tags: { ...tagResponse.tags, limit: 1, hasMore: true } }, tagDetail, 'tags', tagPath)).toBeNull();
  });
});

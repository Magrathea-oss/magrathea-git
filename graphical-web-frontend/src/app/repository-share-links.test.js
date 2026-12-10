import { describe, expect, it } from 'vitest';
import { repositoryShareLinks } from './repository-share-links.js';

const repositoryId = '11111111-2222-3333-4444-555555555555';
const otherId = '01234567-89ab-cdef-0123-456789abcdef';
const commitId = 'a'.repeat(40);
const moved = 'b'.repeat(40);
const origin = 'https://forge.example.test';
const shellRelation = 'urn:magrathea-git:rel:repository-web-shell';
const urlPrefix = origin + '/#/repositories/' + repositoryId;
const state = {
  route: { kind: 'repository-code', repositoryId },
  representation: { repositoryId, _links: {
    self: { href: origin + '/api/repositories/' + repositoryId },
    [shellRelation]: { href: origin + '/' },
  } },
  selectedCommitId: commitId,
  tree: { representation: { repositoryId, treePath: '', commitId } },
};

function baseWith(href) {
  return { ...state.representation, _links: {
    ...state.representation._links, [shellRelation]: { href },
  } };
}

describe('repository share locations', () => {
  it('derives the floating and pinned URLs from the configured absolute shell', () => {
    expect(repositoryShareLinks(state)).toEqual({
      repository: urlPrefix + '/code',
      snapshot: urlPrefix + '/revision/' + commitId + '/code',
    });
  });

  it.each([
    '/#/',
    'https://unrelated.example.test/',
    'https://user:secret@forge.example.test/',
    origin + '/?credential=unexpected',
    origin + '/other',
    origin + '/#unexpected',
  ])('ignores an invalid or foreign recipient base %s', (href) => {
    expect(repositoryShareLinks({ ...state, representation: baseWith(href) })).toBeNull();
  });

  it('conceals sharing for a denied or mismatched repository representation', () => {
    expect(repositoryShareLinks({ ...state, offline: true })).toBeNull();
    expect(repositoryShareLinks({ ...state, route: { ...state.route, repositoryId: otherId } })).toBeNull();
  });

  it('withholds snapshot links for failed and stale Git representations', () => {
    const repository = urlPrefix + '/code';
    expect(repositoryShareLinks({ ...state, tree: { loading: true } })).toEqual({ repository });
    expect(repositoryShareLinks({ ...state, selectedCommitId: moved })).toEqual({ repository });
    expect(repositoryShareLinks({ ...state, tree: { representation: { ...state.tree.representation, repositoryId: otherId } } }))
      .toEqual({ repository });
  });

  it('shares an inspected commit only from the verified detail for that exact object', () => {
    const route = { kind: 'repository-commit', repositoryId, objectId: moved };
    expect(repositoryShareLinks({ ...state, route })).toEqual({ repository: urlPrefix + '/code' });
    expect(repositoryShareLinks({ ...state, route, commitDetail: { representation: { repositoryId, objectId: moved } } }))
      .toEqual({ repository: urlPrefix + '/code', snapshot: urlPrefix + '/revision/' + moved + '/code' });
  });
});

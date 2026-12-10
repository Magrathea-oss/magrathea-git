import { describe, expect, it } from 'vitest';
import { reviewWorkspaceLinks } from './review-workspace.js';
import { format, parse } from './route-codec.js';

const repositoryId = '11111111-2222-4333-8444-555555555555';
const pullRequestId = 'review & notes';
const overview = { kind: 'repository-pull-request', repositoryId, pullRequestId };
const collection = `https://git.example.test/api/repositories/${repositoryId}/pull-requests`;
const resource = collection + '/' + encodeURIComponent(pullRequestId);
const detail = { repositoryId, pullRequestId, sourceTip: 'a'.repeat(40), targetTip: 'b'.repeat(40), _links: {
  'urn:magrathea-git:rel:conversation': { href: resource + '/conversation' },
  'urn:magrathea-git:rel:review-commits': { href: resource + '/commits' },
  'urn:magrathea-git:rel:review-files': { href: resource + '/files' },
} };

describe('authorized pull request views', () => {
  it('keeps check name cursors in the exact review and only follows its advertised checks child', () => {
    const selected = { ...overview, checks: true, checkAfter: 'CI / build+1' };
    const href = format(selected);
    expect(href).toContain('/checks/after/CI%20%2F%20build%2B1');
    expect(parse(href)).toEqual(selected);
    expect(() => parse(href.replace('%2F', '%2f'))).toThrow();
    expect(() => format({ ...selected, filePage: 1 })).toThrow();
    const relation = 'urn:magrathea-git:rel:review-checks';
    const good = { ...detail, _links: { ...detail._links, [relation]: { href: resource + '/checks' } } };
    expect(reviewWorkspaceLinks(selected, good, collection).filter(link => link.current).map(link => link.view)).toEqual(['checks']);
    const bad = { ...good, _links: { ...good._links, [relation]: { href: resource + '-other/checks' } } };
    expect(reviewWorkspaceLinks(selected, bad, collection).some(link => link.view === 'checks')).toBe(false);
  });
  it('refuses to project navigation from a detail for another review or repository', () => {
    expect(reviewWorkspaceLinks(overview, { ...detail, pullRequestId: 'another' }, collection)).toEqual([]);
    expect(reviewWorkspaceLinks(overview, { ...detail, repositoryId: 'another' }, collection)).toEqual([]);
    expect(reviewWorkspaceLinks(overview, undefined, collection)).toEqual([]);
  });

  it('omits missing or unscoped capabilities while preserving the admitted overview and conversation', () => {
    const incomplete = { ...detail, _links: { ...detail._links,
      'urn:magrathea-git:rel:review-commits': undefined,
      'urn:magrathea-git:rel:review-files': { href: resource.replace('git.example.test', 'other.test') + '/files' },
    } };
    expect(reviewWorkspaceLinks(overview, incomplete, collection).map(link => link.view)).toEqual(['overview', 'conversation']);
    expect(reviewWorkspaceLinks(overview, { ...detail, targetTip: '0'.repeat(40) }, collection).map(link => link.view))
      .toEqual(['overview', 'conversation']);
  });

  it('marks a paged conversation or recorded view current while linking to the first page of each view', () => {
    const base = `#/repositories/${repositoryId}/pull-requests/${encodeURIComponent(pullRequestId)}`;
    const conversationHref = `#/repositories/${repositoryId}/reviews/${encodeURIComponent(pullRequestId)}/conversation`;
    const conversation = { ...overview, kind: 'repository-review-conversation', after: '12345' };
    const links = reviewWorkspaceLinks(conversation, detail, collection);
    expect(links.map(link => link.href)).toEqual([base, conversationHref, base + '/commits/1', base + '/files/1']);
    expect(links.filter(link => link.current).map(link => link.view)).toEqual(['conversation']);
    for (const [position, selected] of [[{ filePage: 2 }, 'files'], [{ commitPage: 3 }, 'commits']]) {
      expect(reviewWorkspaceLinks({ ...overview, ...position }, detail, collection).filter(link => link.current).map(link => link.view))
        .toEqual([selected]);
    }
  });
});

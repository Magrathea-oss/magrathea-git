import { describe, expect, it } from 'vitest';
import { canFollowCommentLocation, reviewCurrentLocation, reviewFileLocationResource, reviewFilesResource, reviewFilesPage } from './review-files.js';
import { matchesSubmittedComment } from './review-conversation.js';
import { format, parse } from './route-codec.js';

const collection = 'https://example.test/api/repositories/repo/pull-requests';
const resource = new URL(collection + '/review/files');
const relation = 'urn:magrathea-git:rel:review-files';
const detail = { pullRequestId: 'review', targetTip: 'a'.repeat(40), sourceTip: 'c'.repeat(40), _links: {
  [relation]: { href: resource.href }, 'urn:magrathea-git:rel:conversation': { href: collection + '/review/conversation' },
} };
const route = { repositoryId: 'repo', pullRequestId: 'review' };
const anchor = { target: detail.targetTip, base: 'b'.repeat(40), head: detail.sourceTip, path: 'Résumé.txt', side: 'RIGHT', line: 1 };
const note = { id: '2', authorId: 'reader', createdAt: '2026-11-19T10:00:00Z', body: 'Review line', anchor };
const file = { path: anchor.path, change: 'MODIFY', status: 'TEXT', lines: [{ kind: 'ADD', newLine: 1, text: 'new' }] };
const page = { ...route, target: anchor.target, base: anchor.base, head: anchor.head, graphStatus: 'COMPLETE',
  truncated: false, files: [file], comments: [note] };

describe('Files changed', () => {
  it('follows only the advertised files child of the current conversation', () => {
    expect(reviewFilesResource(detail, collection)?.href).toEqual(resource.href);
    for (const href of [resource.href.replace('review/', 'other/'), resource.href.replace('example.test', 'foreign.test'), resource.href + '?after=1']) {
      expect(reviewFilesResource({ ...detail, _links: { ...detail._links, [relation]: { href } } }, collection)).toBeNull();
    }
  });

  it('checks the stored commit pair, coordinates and page bounds', () => {
    expect(reviewFilesPage(page, route, resource, detail)).toMatchObject(page);
    for (const change of [{ target: anchor.base }, { base: null }, { graphStatus: 'UNRELATED' },
      { comments: [{ ...note, anchor: { ...anchor, base: anchor.target } }] }, { after: '1' },
      { files: [{ ...file, lines: [{ kind: 'ADD', oldLine: 1, text: 'wrong' }] }] }]) {
      expect(reviewFilesPage({ ...page, ...change }, route, resource, detail)).toBeNull();
    }
    expect(reviewFilesPage({ ...page, graphStatus: 'UNRELATED', base: null, files: [], comments: [] },
      route, resource, detail)?.graphStatus).toBe('UNRELATED');
  });

  it('opens only exact, advertised version links from the recorded file page', () => {
    const id = '11111111-2222-4333-8444-555555555555';
    const selection = { ...route, repositoryId: id };
    const readHref = (kind, commit, path) =>
      `${resource.origin}/api/repositories/${id}/${kind}?commitId=${commit}&path=${encodeURIComponent(path)}`;
    const before = { kind: 'FILE', path: file.path, _links: { self: {
      href: readHref('file', anchor.base, file.path), templated: false,
    } } };
    const after = { kind: 'SYMLINK', path: file.path, _links: { self: {
      href: readHref('symlink', anchor.head, file.path), templated: false,
    } } };
    const linksFor = (changed) =>
      reviewFilesPage({ ...page, ...selection, files: [{ ...file, before, after, ...changed }] },
        selection, resource, detail)?.files[0];
    expect(linksFor({})?.beforeHref).toBe(`#/repositories/${id}/blob/${anchor.base}/R%C3%A9sum%C3%A9.txt`);
    expect(linksFor({})?.afterHref).toBe(`#/repositories/${id}/symlink/${anchor.head}/R%C3%A9sum%C3%A9.txt`);
    for (const href of [readHref('file', anchor.target, file.path), readHref('file', anchor.base, 'other.txt'),
      before._links.self.href.replace('example.test', 'foreign.test'), before._links.self.href + '&ref=main',
      before._links.self.href.replace(id, '00000000-0000-4000-8000-000000000000')]) {
      expect(linksFor({ before: { ...before, _links: { self: { href, templated: false } } } })?.beforeHref).toBeNull();
    }
    expect(linksFor({ change: 'ADD' })?.beforeHref).toBeNull();
    expect(linksFor({ change: 'DELETE' })?.afterHref).toBeNull();
    const previous = { ...before, path: 'Previous.txt', _links: { self: {
      href: readHref('file', anchor.base, 'Previous.txt'), templated: false,
    } } };
    expect(linksFor({ change: 'RENAME', oldPath: previous.path, before: previous })?.beforeHref)
      .toBe(`#/repositories/${id}/blob/${anchor.base}/Previous.txt`);
    expect(linksFor({ change: 'RENAME', oldPath: 'Different.txt', before: previous })?.beforeHref).toBeNull();
  });

  it('keeps file and inline comment pages scoped to the exact review and file window', () => {
    const selected = { ...route, filePage: 2 };
    const comments = Array.from({ length: 25 }, (_, index) => ({ ...note, id: String(index + 1) }));
    const links = {
      'previous-files': { href: resource.href },
      next: { href: resource.href + '?filePage=2&after=25' },
      'urn:magrathea-git:rel:recorded-review-patch': { href: resource.href + '/patch' },
    };
    const second = { ...page, filePage: 2, comments, _links: links };
    expect(reviewFilesPage(second, selected, resource, detail)).toMatchObject({
      previousFiles: 1, nextAfter: '25', patchHref: resource.href + '/patch',
    });
    for (const href of [resource.href.replace('/review/', '/other/') + '/patch', resource.href + '/patch?filePage=2',
      resource.href.replace('example.test', 'foreign.test') + '/patch']) {
      expect(reviewFilesPage({ ...second, _links: { ...links, 'urn:magrathea-git:rel:recorded-review-patch': { href } } },
        selected, resource, detail)?.patchHref).toBeNull();
    }
    expect(reviewFilesPage(second, route, resource, detail)).toBeNull();
    expect(reviewFilesPage({ ...second, _links: { ...links, next: { href: resource.href + '?after=25' } } },
      selected, resource, detail)).toBeNull();
    expect(reviewFilesPage({ ...second, _links: { ...links, 'previous-files': { href: resource.href + '?filePage=3' } } },
      selected, resource, detail)).toBeNull();
    expect(reviewFilesPage({ ...second, comments: [{ ...note, anchor: { ...anchor, path: 'other.txt' } }] },
      selected, resource, detail)).toBeNull();
  });

  it('round trips an explicit review file page without changing the review identity', () => {
    const selected = { kind: 'repository-pull-request', repositoryId: '11111111-2222-4333-8444-555555555555',
      pullRequestId: 'review +&', filePage: 2 };
    const href = format(selected);
    expect(href).toContain('/pull-requests/review%20%2B%26/files/2');
    expect(parse(href)).toEqual(selected);
    for (const invalid of ['0', '02', '129', '1e2']) expect(() => parse(href.replace(/2$/u, invalid))).toThrow();
  });

  it('admits a comment location only with matching addresses and the exact observed side and line', () => {
    const relation = 'urn:magrathea-git:rel:review-file-location';
    const href = resource.href + '/at/2';
    const linked = { ...detail, _links: { ...detail._links,
      [relation]: { href: resource.href + '/at/{comment}', templated: true } } };
    const comment = { ...note, _links: { [relation]: { href } } };
    expect(reviewFileLocationResource(linked, collection, '2')?.href).toBe(href);
    expect(canFollowCommentLocation(comment, linked, collection)).toBe(true);
    expect(canFollowCommentLocation({ ...comment, id: '3' }, linked, collection)).toBe(false);
    expect(canFollowCommentLocation(comment, detail, collection)).toBe(false);
    expect(canFollowCommentLocation({ ...comment, _links: { [relation]: { href: href.replace('/review/', '/other/') } } },
      linked, collection)).toBe(false);
    const selected = { ...route, fileComment: '2' };
    const located = { ...page, filePage: 1, comments: [], selectedComment: comment, _links: { self: { href } } };
    expect(reviewFilesPage(located, selected, resource, linked)?.selectedComment).toEqual(comment);
    expect(reviewFilesPage(located, route, resource, linked)).toBeNull();
    expect(reviewFilesPage(located, { ...selected, fileComment: '1' }, resource, linked)).toBeNull();
    expect(reviewFilesPage({ ...located, selectedComment: { ...comment, anchor: { ...anchor, side: 'LEFT' } } },
      selected, resource, linked)).toBeNull();
    const address = { ...selected, kind: 'repository-pull-request', repositoryId: '11111111-2222-4333-8444-555555555555' };
    expect(parse(format(address))).toEqual(address);
    expect(() => parse(format(address).replace(/2$/u, '02'))).toThrow();
    expect(() => format({ ...address, filePage: 1 })).toThrow();
  });

  it('confirms each inline receipt against the submitted comparison, path, side and line', () => {
    const receipt = { ...route, ...note };
    expect(matchesSubmittedComment(receipt, route, note.body, anchor)).toBe(true);
    for (const change of [{ head: anchor.base }, { target: anchor.base }, { base: anchor.target }, { path: 'file' }, { side: 'LEFT' }, { line: 2 }]) {
      expect(matchesSubmittedComment(receipt, route, note.body, { ...anchor, ...change })).toBe(false);
    }
    expect(matchesSubmittedComment(receipt, route, note.body)).toBe(false);
  });

  it('accepts only a verified current position for the selected comment and side', () => {
    const selected = { ...route, fileComment: note.id };
    const expected = new URL(resource.href + '/at/' + note.id + '/current');
    const status = { ...route, commentId: note.id, _links: { self: { href: expected.href } } };
    const position = { ...anchor, line: 3, head: 'd'.repeat(40) };
    const matched = { ...status, status: 'MATCHED', position, filePage: 2 };
    expect(reviewCurrentLocation(matched, selected, expected, anchor)).toEqual({ status: 'MATCHED', position, filePage: 2, pathMatch: 'SAME_PATH' });
    const renamed = { ...matched, position: { ...position, path: 'Renamed file.txt' }, pathMatch: 'RENAMED' };
    expect(reviewCurrentLocation(renamed, selected, expected, anchor)?.position.path).toBe('Renamed file.txt');
    expect(reviewCurrentLocation({ ...status, status: 'AMBIGUOUS' }, selected, expected, anchor)).toEqual({ status: 'AMBIGUOUS' });
    expect(reviewCurrentLocation({ ...status, status: 'AMBIGUOUS_PATH' }, selected, expected, anchor)).toEqual({ status: 'AMBIGUOUS_PATH' });
    for (const bad of [
      { ...matched, commentId: '3' },
      { ...matched, position: { ...position, side: 'LEFT' } },
      { ...matched, position: { ...position, path: 'other.txt' } },
      { ...matched, pathMatch: 'RENAMED' },
      { ...renamed, status: 'AMBIGUOUS_PATH' },
      { ...matched, filePage: 129 },
      { ...matched, status: 'OUTDATED' },
      { ...matched, _links: { self: { href: expected.href.replace('/review/', '/other/') } } },
    ]) expect(reviewCurrentLocation(bad, selected, expected, anchor)).toBeNull();
  });
});

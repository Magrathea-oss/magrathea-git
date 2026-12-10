import { describe, expect, it } from 'vitest';
import { conversationPage, conversationResource, commentSubmissionResource, matchesSubmittedComment } from './review-conversation.js';
import { format, parse } from './route-codec.js';

const repo = '33333333-4444-5555-6666-777777777777';
const collection = 'https://example.test/api/repositories/' + repo + '/pull-requests';
const resource = new URL(collection + '/after/conversation');
const rel = 'urn:magrathea-git:rel:conversation';
const route = { kind: 'repository-review-conversation', repositoryId: repo, pullRequestId: 'after', after: '9007199254740993' };
const comment = { id: '9007199254740994', authorId: 'alice', body: '', createdAt: '2026-11-19T00:00:00Z' };
const stored = { repositoryId: repo, pullRequestId: 'after', after: route.after, comments: [comment] };

describe('review conversation', () => {
  it('restores exact 64-bit cursors and a review whose ID is also a list route keyword', () => {
    expect(parse(format(route))).toEqual(route);
    for (const after of ['00', '1.5', '9223372036854775808', '01', '-4']) {
      expect(() => format({ ...route, after })).toThrow();
      expect(() => parse(format(route).replace(route.after, after))).toThrow();
    }
  });

  it('only follows a conversation relation under the current review and collection', () => {
    const detail = href => ({ pullRequestId: 'after', _links: { [rel]: { href } } });
    expect(conversationResource(detail(resource.href), collection).href).toBe(resource.href);
    for (const href of [undefined, resource.href.replace('example.test', 'other.test'), collection + '/other/conversation',
      resource.href + '?after=1', resource.href + '#foreign', collection + '/after/other']) {
      expect(conversationResource(detail(href), collection)).toBeNull();
    }
  });

  it('requires an explicit submission link to this exact conversation', () => {
    const detail = href => ({ pullRequestId: 'after', _links: {
      [rel]: { href: resource.href }, 'urn:magrathea-git:rel:add-comment': { href },
    } });
    expect(commentSubmissionResource(detail(resource.href), collection)).toBe(resource.href);
    for (const href of ['', ' ', undefined, resource.href.replace('after', 'before'),
      resource.href.replace('example.test', 'other.test'), resource.href + '?after=1']) {
      expect(commentSubmissionResource(detail(href), collection)).toBeNull();
    }
  });

  it('confirms only a stored comment for the submitted body, review and valid preceding cursor', () => {
    const receipt = { ...comment, repositoryId: repo, pullRequestId: 'after', after: route.after, body: 'Hello' };
    expect(matchesSubmittedComment(receipt, route, 'Hello')).toBe(true);
    for (const changed of [{ body: 'Other' }, { authorId: '' }, { after: receipt.id }, { id: '0' },
      { repositoryId: 'foreign' }, { pullRequestId: 'other' }, { createdAt: null }]) {
      expect(matchesSubmittedComment({ ...receipt, ...changed }, route, 'Hello')).toBe(false);
    }
  });

  it('rejects reordered comments, wrong review or cursor, and inaccurate or cross-resource continuation links', () => {
    expect(conversationPage(stored, route, resource)).toEqual({ comments: [comment] });
    for (const change of [{ repositoryId: 'other' }, { pullRequestId: 'x' }, { after: '1' }, { comments: [comment, comment] },
      { comments: [{ ...comment, id: route.after }] }, { comments: [{ ...comment, createdAt: 'unknown' }] },
      { _links: { next: { href: resource.href + '?after=' + comment.id } } }]) {
      expect(conversationPage({ ...stored, ...change }, route, resource)).toBeNull();
    }
    const comments = Array.from({ length: 25 }, (_, i) => ({ ...comment, id: (BigInt(comment.id) + BigInt(i)).toString() }));
    const last = comments.at(-1).id;
    const href = resource.href + '?after=' + last;
    const page = next => ({ ...stored, comments, _links: { next: { href: next } } });
    expect(conversationPage(page(href), route, resource).nextAfter).toBe(last);
    for (const wrong of [href.replace('example.test', 'other.test'), href.replace('/after/', '/other/'),
      href + '&after=2', href + '#frag', href.replace(last, '2')]) {
      expect(conversationPage(page(wrong), route, resource)).toBeNull();
    }
  });
});

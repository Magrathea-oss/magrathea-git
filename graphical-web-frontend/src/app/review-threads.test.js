import { describe, it, expect } from 'vitest';
import { threadResource, threadPage, matchesThreadResult } from './review-threads.js';

const route = { repositoryId: 'repo', pullRequestId: 'review' };
const conversation = new URL('https://example.test/api/repositories/repo/pull-requests/review/conversation');
const root = '9007199254740993';
const href = new URL('threads/' + root, conversation).href;
const resource = { root, href };
const anchor = { target: 'a'.repeat(40), base: 'b'.repeat(40), head: 'c'.repeat(40), path: 'README.md', side: 'LEFT', line: 1 };
const opening = { id: root, authorId: 'reader', body: 'Opening', anchor };
const reply = { id: '9007199254740994', threadRootId: root, authorId: 'reader', body: 'Reply', createdAt: '2026-11-19T09:00:00Z' };
const rel = 'urn:magrathea-git:rel:review-thread';
const update = 'urn:magrathea-git:rel:update-thread';
const page = { ...route, rootId: root, status: 'OPEN', version: '1', opening, comments: [reply],
  _links: { self: { href }, [update]: { href } } };

describe('recorded review discussions', () => {
  it('uses the advertised root ID for both a line and a reply', () => {
    for (const comment of [opening, reply]) {
      expect(threadResource({ ...comment, _links: { [rel]: { href } } }, conversation)).toEqual(resource);
      for (const other of [href.replace('example.test', 'foreign.test'), href.replace('/review/', '/other/'), href + '1', href + '?after=2']) {
        expect(threadResource({ ...comment, _links: { [rel]: { href: other } } }, conversation)).toBeNull();
      }
    }
    expect(threadResource({ ...opening, anchor: undefined, _links: { [rel]: { href } } }, conversation)).toBeNull();
  });

  it('validates the root, each reply, the cursor and the mutation link', () => {
    expect(threadPage(page, route, resource)).toMatchObject({ status: 'OPEN', writable: true, comments: [reply] });
    expect(threadPage({ ...page, _links: { self: { href } } }, route, resource)?.writable).toBe(false);
    for (const change of [{ rootId: '1' }, { opening: { ...opening, id: '1' } }, { version: '01' },
      { after: '2' }, { status: 'CLOSED' }, { comments: [{ ...reply, threadRootId: '2' }] },
      { _links: { self: { href: href + '1' } } }, { _links: { self: { href }, [update]: { href: href + '1' } } }]) {
      expect(threadPage({ ...page, ...change }, route, resource)).toBeNull();
    }
  });

  it('requires the exact reply, new version, thread and resulting resolution on keyed receipts', () => {
    const command = { operation: 'REPLY', expectedVersion: '9007199254740999', body: 'Hello' };
    const result = { ...route, ...command, rootId: root, version: '9007199254741000', replyId: reply.id, status: 'OPEN' };
    expect(matchesThreadResult(result, route, resource, command)).toBe(true);
    for (const wrong of [{ expectedVersion: '1' }, { version: '9007199254741001' }, { rootId: '1' }, { body: 'Other' },
      { replyId: undefined }, { after: reply.id }, { operation: 'RESOLVE' }, { status: 'RESOLVED' }]) {
      expect(matchesThreadResult({ ...result, ...wrong }, route, resource, command)).toBe(false);
    }
    const resolve = { operation: 'RESOLVE', expectedVersion: '0' };
    expect(matchesThreadResult({ ...route, ...resolve, rootId: root, version: '1', status: 'RESOLVED' }, route, resource, resolve)).toBe(true);
  });
});

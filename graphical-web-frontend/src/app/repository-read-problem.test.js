import { describe, expect, it } from 'vitest';
import { createHalClient } from './hal-client.js';
import { canRetryRepositoryRead, repositoryReadIssue } from './repository-read-problem.js';

describe('repository read failures', () => {
  const tree = '/api/repositories/ebc5fefe-b598-433c-bbc7-5dc0e3b5ef6f/tree';
  const current = 'urn:magrathea-git:problem:concurrent-change';
  const storage = 'urn:magrathea-git:problem:storage-unavailable';

  it('admits only the expected type, body status, HTTP status and problem media type together', async () => {
    for (const [status, problem, contentType, expected] of [
      [409, { type: current, status: 409 }, 'application/problem+json; charset=UTF-8', current],
      [503, { type: storage, status: 503 }, 'application/problem+json', storage],
      [503, { type: storage, status: 409 }, 'application/problem+json', null],
      [409, { type: storage, status: 409 }, 'application/problem+json', null],
      [409, { type: 'urn:other:conflict', status: 409 }, 'application/problem+json', null],
      [503, { type: storage, status: 503 }, 'application/json', null],
      [503, 'invalid JSON', 'application/problem+json', null],
    ]) {
      const client = createHalClient({ request: async () => new Response(
        typeof problem === 'string' ? problem : JSON.stringify(problem),
        { status, headers: { 'Content-Type': contentType } },
      ) });
      await expect(client.fetchTree(tree, '')).rejects.toMatchObject({ status, problemType: expected });
    }
  });

  it('offers retry only for recognized transient failures', () => {
    expect(repositoryReadIssue({ status: 403, problemType: storage })).toBe('access-denied');
    expect(repositoryReadIssue({ status: 404, problemType: current })).toBe('missing');
    expect(canRetryRepositoryRead(repositoryReadIssue({ status: 409 }))).toBe(false);
    expect(canRetryRepositoryRead(repositoryReadIssue({ status: 503, problemType: storage }))).toBe(true);
    expect(canRetryRepositoryRead(repositoryReadIssue({ status: 409, problemType: current }))).toBe(true);
  });

  it('retains a reference only from a matching internal problem with a canonical UUID URN', async () => {
    const type = 'urn:magrathea-git:problem:internal-error';
    const instance = 'urn:uuid:4ec3a7ef-a507-4870-80ea-baca36a2f7a4';
    const valid = { type, status: 500, instance, detail: 'Private server diagnostics' };
    for (const [status, contentType, problem, expected] of [
      [500, 'application/problem+json; charset=UTF-8', valid, instance],
      [500, 'application/json', valid, undefined],
      [403, 'application/problem+json', valid, undefined],
      [500, 'application/problem+json', { ...valid, status: 503 }, undefined],
      [503, 'application/problem+json', { ...valid, type: storage, status: 503 }, undefined],
      [500, 'application/problem+json', { ...valid, instance: instance + '\n' }, undefined],
      [500, 'application/problem+json', { ...valid, instance: instance.toUpperCase() }, undefined],
      [500, 'application/problem+json', { ...valid, instance: 'https://example.test/log' }, undefined],
      [500, 'application/problem+json', { ...valid, instance: null }, undefined],
    ]) {
      const client = createHalClient({ request: async () => new Response(JSON.stringify(problem), {
        status, headers: { 'Content-Type': contentType },
      }) });
      const error = await client.fetchPullRequest('/api/repositories/repo/pull-requests', 'review').catch(failure => failure);
      expect(error).toBeInstanceOf(Error);
      expect(error.problemInstance).toBe(expected);
      expect(error.message).not.toContain(valid.detail);
    }
  });
});

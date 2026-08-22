import { describe, expect, it } from 'vitest';
import {
  createRepositoryCodeOverview,
  decodeBase64Utf8,
  selectProjectDescriptionCandidate,
} from './repository-code-overview.js';

describe('repository code overview projection (BL-REQWEB-FORGE-UX-STRUCTURE-v1)', () => {
  it('selects a root README deterministically before other README variants and project.md', () => {
    const entries = [
      { path: 'project.md', kind: 'BLOB' },
      { path: 'README.rst', kind: 'BLOB' },
      { path: 'readme.MD', kind: 'BLOB' },
      { path: 'README.md', kind: 'BLOB' },
    ];

    expect(selectProjectDescriptionCandidate({
      treePath: '',
      commitId: 'tree-tip',
      entries,
    })).toEqual({ path: 'README.md' });

    expect(selectProjectDescriptionCandidate({
      treePath: '',
      commitId: 'tree-tip',
      entries: [...entries].reverse(),
    })).toEqual({ path: 'README.md' });
  });

  it('selects another root README variant before project.md', () => {
    expect(selectProjectDescriptionCandidate({
      treePath: '',
      entries: [
        { path: 'PROJECT.md', kind: 'BLOB' },
        { path: 'ReadMe.adoc', kind: 'EXECUTABLE_BLOB' },
      ],
    })).toEqual({ path: 'ReadMe.adoc' });
  });

  it('returns no description candidate for directories, nested files, unrelated files, or a nested tree page', () => {
    const unsafeOrUnrelatedEntries = [
      { path: 'README.md', kind: 'TREE' },
      { path: 'docs/README.md', kind: 'BLOB' },
      { path: 'docs\\README.md', kind: 'BLOB' },
      { path: 'README.md', kind: 'SYMLINK' },
      { path: 'pom.xml', kind: 'BLOB' },
    ];

    expect(selectProjectDescriptionCandidate({
      treePath: '',
      entries: unsafeOrUnrelatedEntries,
    })).toBeNull();
    expect(selectProjectDescriptionCandidate({
      treePath: 'docs',
      entries: [{ path: 'README.md', kind: 'BLOB' }],
    })).toBeNull();

    expect(createRepositoryCodeOverview({
      tree: { ref: 'refs/heads/main', entries: unsafeOrUnrelatedEntries },
    }).projectDescription).toEqual({
      status: 'absent',
      candidate: null,
      request: null,
      source: null,
      content: '',
    });
  });

  it('uses the current tree ref and matching commit history tip without fabricating commit metadata', () => {
    const overview = createRepositoryCodeOverview({
      tree: {
        ref: 'refs/heads/feature/forge-overview',
        commitId: '1111111111111111111111111111111111111111',
        capturedTip: '2222222222222222222222222222222222222222',
        entries: [],
      },
      commits: {
        ref: 'refs/heads/feature/forge-overview',
        capturedTip: '3333333333333333333333333333333333333333',
        commits: [{
          objectId: '3333333333333333333333333333333333333333',
          parents: ['2222222222222222222222222222222222222222'],
        }],
      },
    });

    expect(overview.currentRef).toEqual({
      name: 'refs/heads/feature/forge-overview',
      shortName: 'feature/forge-overview',
    });
    expect(overview.latestCommit).toEqual({
      objectId: '3333333333333333333333333333333333333333',
      shortId: '333333333333',
    });
    expect(Object.keys(overview.latestCommit)).toEqual(['objectId', 'shortId']);
    expect(overview.latestCommit).not.toHaveProperty('author');
    expect(overview.latestCommit).not.toHaveProperty('message');
  });

  it('falls back only to real ref and commit identifiers present in the supplied payloads', () => {
    const historyFallback = createRepositoryCodeOverview({
      tree: { entries: [] },
      commits: {
        ref: 'refs/tags/v1.4.0',
        commits: [{ objectId: 'abcdef1234567890', parents: [] }],
      },
    });
    expect(historyFallback.currentRef).toEqual({
      name: 'refs/tags/v1.4.0',
      shortName: 'v1.4.0',
    });
    expect(historyFallback.latestCommit).toEqual({
      objectId: 'abcdef1234567890',
      shortId: 'abcdef123456',
    });

    const treeFallback = createRepositoryCodeOverview({
      tree: {
        ref: 'refs/heads/main',
        capturedTip: 'fedcba9876543210',
        commitId: '0123456789abcdef',
        entries: [],
      },
    });
    expect(treeFallback.latestCommit).toEqual({
      objectId: 'fedcba9876543210',
      shortId: 'fedcba987654',
    });

    const commitIdFallback = createRepositoryCodeOverview({
      tree: { commitId: '0123456789abcdef', entries: [] },
    });
    expect(commitIdFallback.latestCommit).toEqual({
      objectId: '0123456789abcdef',
      shortId: '0123456789ab',
    });

    const unavailable = createRepositoryCodeOverview({
      tree: { entries: [] },
      commits: { commits: [] },
    });
    expect(unavailable.currentRef).toBeNull();
    expect(unavailable.latestCommit).toBeNull();
  });

  it('does not use commit history from a different ref as the current tree latest commit', () => {
    const overview = createRepositoryCodeOverview({
      tree: {
        ref: 'refs/heads/main',
        commitId: 'main-tree-commit',
        entries: [],
      },
      commits: {
        ref: 'refs/heads/other',
        capturedTip: 'other-history-tip',
        commits: [{ objectId: 'other-history-tip', parents: [] }],
      },
    });

    expect(overview.currentRef).toEqual({
      name: 'refs/heads/main',
      shortName: 'main',
    });
    expect(overview.latestCommit).toEqual({
      objectId: 'main-tree-commit',
      shortId: 'main-tree-co',
    });
  });

  it('decodes base64 UTF-8 text without a Node-only dependency and rejects invalid content', () => {
    expect(decodeBase64Utf8('TWFncmF0aGVhIOKAlCBjYWZmw6gg8J+agA=='))
      .toBe('Magrathea — caffè 🚀');
    expect(decodeBase64Utf8('not valid base64!')).toBeNull();
    expect(decodeBase64Utf8(42)).toBeNull();
  });

  it('derives available and empty description states only from the matching fetched file response', () => {
    const tree = {
      ref: 'refs/heads/main',
      commitId: 'abc123',
      treePath: '',
      entries: [{ path: 'project.md', kind: 'BLOB' }],
    };

    const pending = createRepositoryCodeOverview({ tree });
    expect(pending.projectDescription).toEqual({
      status: 'not-loaded',
      candidate: { path: 'project.md' },
      request: { path: 'project.md', commitId: 'abc123' },
      source: null,
      content: '',
    });

    const available = createRepositoryCodeOverview({
      tree,
      descriptionFile: {
        path: 'project.md',
        commitId: 'abc123',
        content: 'TWFncmF0aGVhIOKAlCBjYWZmw6gg8J+agA==',
      },
    });
    expect(available.projectDescription).toEqual({
      status: 'available',
      candidate: { path: 'project.md' },
      request: { path: 'project.md', commitId: 'abc123' },
      source: { path: 'project.md', commitId: 'abc123' },
      content: 'Magrathea — caffè 🚀',
    });
    expect(available.projectDescription.content).not.toContain(
      'TWFncmF0aGVhIOKAlCBjYWZmw6gg8J+agA==',
    );

    const empty = createRepositoryCodeOverview({
      tree,
      descriptionFile: { path: 'project.md', commitId: 'abc123', content: '' },
    });
    expect(empty.projectDescription.status).toBe('empty');
    expect(empty.projectDescription.content).toBe('');
    expect(empty.projectDescription.source).toEqual({
      path: 'project.md',
      commitId: 'abc123',
    });
  });

  it('keeps mismatched, failed, and undecodable description responses unavailable and empty', () => {
    const tree = {
      commitId: 'abc123',
      treePath: '',
      entries: [{ path: 'README.md', kind: 'BLOB' }],
    };

    const cases = [
      createRepositoryCodeOverview({ tree, descriptionFile: null }),
      createRepositoryCodeOverview({ tree, descriptionUnavailable: true }),
      createRepositoryCodeOverview({
        tree,
        descriptionFile: {
          path: 'docs/README.md',
          commitId: 'abc123',
          content: 'dW5yZWxhdGVk',
        },
      }),
      createRepositoryCodeOverview({
        tree,
        descriptionFile: {
          path: 'README.md',
          commitId: 'different-commit',
          content: 'c3RhbGU=',
        },
      }),
      createRepositoryCodeOverview({
        tree,
        descriptionFile: {
          path: 'README.md',
          commitId: 'abc123',
          content: 'not valid base64!',
        },
      }),
    ];

    for (const overview of cases) {
      expect(overview.projectDescription.status).toBe('unavailable');
      expect(overview.projectDescription.content).toBe('');
      expect(overview.projectDescription.source).toBeNull();
    }
  });
});

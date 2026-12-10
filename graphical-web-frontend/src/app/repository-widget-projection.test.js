import { describe, expect, it } from 'vitest';
import { createRepositoryWidgetProjection } from './repository-widget-projection.js';

const RECEIPT_ID = 'BL-REQWEB-V8-PRODUCTION-COMPLETION-v1';
const REPOSITORY_ID = '11111111-2222-3333-4444-555555555555';
const OTHER_REPOSITORY_ID = 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee';
const COMMIT_ID = '91a23c964cfa832e77e648598177706663ded758';
const OTHER_COMMIT_ID = 'ffffffffffffffffffffffffffffffffffffffff';

const RELATIONS = Object.freeze({
  collection: 'urn:magrathea-git:rel:repositories-navigation',
  tree: 'urn:magrathea-git:rel:code-tree',
  commits: 'urn:magrathea-git:rel:commits',
  pullRequests: 'urn:magrathea-git:rel:pull-requests',
});

function live(representation, request) {
  return {
    status: 'live',
    representation,
    ...(request === undefined ? {} : { request }),
  };
}

function repository(overrides = {}) {
  return {
    repositoryId: REPOSITORY_ID,
    name: 'git',
    canonicalPath: 'manticore/magrathea/git',
    language: 'Java',
    license: 'invented-license',
    visibility: 'private',
    _links: {
      self: { href: `/api/repositories/${REPOSITORY_ID}` },
      [RELATIONS.collection]: { href: '/api/groups/group-id/repositories' },
      [RELATIONS.tree]: { href: `/api/repositories/${REPOSITORY_ID}/tree` },
      [RELATIONS.commits]: { href: `/api/repositories/${REPOSITORY_ID}/commits` },
      [RELATIONS.pullRequests]: {
        href: `/api/repositories/${REPOSITORY_ID}/pull-requests`,
      },
    },
    ...overrides,
  };
}

function completeInput(overrides = {}) {
  const rootTreeRepresentation = {
    repositoryId: REPOSITORY_ID,
    ref: 'refs/heads/main',
    commitId: COMMIT_ID,
    treePath: '',
    entries: [
      { path: 'pom.xml', kind: 'FILE' },
      { path: 'project.md', kind: 'FILE' },
      { path: 'src', kind: 'TREE' },
    ],
    page: { complete: true, truncated: false },
  };
  const commitsRepresentation = {
    repositoryId: REPOSITORY_ID,
    ref: 'refs/heads/main',
    capturedTip: COMMIT_ID,
    commits: [
      {
        objectId: COMMIT_ID,
        parents: ['8888888888888888888888888888888888888888'],
        author: 'Unprojected Author',
        message: 'Unprojected message',
      },
      {
        objectId: '8888888888888888888888888888888888888888',
        parents: [],
      },
    ],
    page: { complete: true, truncated: false },
  };
  const pullRequestsRepresentation = {
    repositoryId: REPOSITORY_ID,
    pullRequests: ['42'],
  };
  const descriptionRepresentation = {
    repositoryId: REPOSITORY_ID,
    path: 'project.md',
    commitId: COMMIT_ID,
    content: 'IyBNYWdyYXRoZWEgR2l0IGZvcmdlCgpNYWdyYXRoZWEgR2l0IGlzIGEgbG9jYWwtZmlyc3QgR2l0IGZvcmdlLgoKU2Vjb25kIHBhcmFncmFwaC4=',
  };

  return {
    repository: repository(),
    rootTree: live(rootTreeRepresentation),
    commits: live(commitsRepresentation),
    pullRequests: live(pullRequestsRepresentation),
    projectDescription: live(descriptionRepresentation, {
      repositoryId: REPOSITORY_ID,
      path: 'project.md',
      commitId: COMMIT_ID,
    }),
    ...overrides,
  };
}

function widgetsById(projection) {
  return Object.fromEntries(
    projection.widgets.map((widget) => [widget.widgetId, widget]),
  );
}

function allKeys(value, result = []) {
  if (Array.isArray(value)) {
    for (const item of value) allKeys(item, result);
    return result;
  }
  if (value != null && typeof value === 'object') {
    for (const [key, child] of Object.entries(value)) {
      result.push(key);
      allKeys(child, result);
    }
  }
  return result;
}

describe('V8 repository truth projection (BL-REQWEB-V8-PRODUCTION-COMPLETION-v1)', () => {
  it('offers a language disclosure only for an admitted report from the advertised repository', () => {
    const source = repository();
    source._links['urn:magrathea-git:rel:languages'] = { href: '/api/repositories/current/languages' };
    const snapshot = {
      algorithm: 'language-bytes-v1', repositoryId: REPOSITORY_ID, branch: 'refs/heads/main',
      computedAt: '2026-11-19T03:12:08Z', commitId: COMMIT_ID, status: 'limit-reached',
    };
    const widget = report => widgetsById(createRepositoryWidgetProjection(
      completeInput({ repository: source, languages: live(report) }),
    ))['repository-languages'];
    expect(widget(snapshot).interactive).toBe(true);
    expect(widget({ ...snapshot, repositoryId: OTHER_REPOSITORY_ID }).interactive).toBe(false);
  });

  it('projects the exact V8 inventory and complete current repository facts', () => {
    const projection = createRepositoryWidgetProjection(completeInput());
    const widgets = widgetsById(projection);

    expect(projection.receiptId).toBe(RECEIPT_ID);
    expect(projection.inventory).toEqual({
      total: 19,
      counts: { live: 7, 'derived-live': 3, planned: 9 },
    });
    expect(projection.widgets.map((widget) => [
      widget.widgetId,
      widget.label,
      widget.status,
      widget.interactive,
    ])).toEqual([
      ['repository-identity', 'Repository identity', 'live', false],
      ['code-navigation', 'Code', 'derived-live', true],
      ['commits-navigation', 'Commits', 'derived-live', true],
      ['pull-requests-navigation', 'Pull requests', 'derived-live', true],
      ['current-ref', 'Current ref', 'live', false],
      ['latest-commit', 'Captured commit', 'live', true],
      ['repository-collection-action', 'Repository collection', 'live', true],
      ['file-workbench', 'File workbench', 'live', true],
      ['about-summary', 'About', 'live', true],
      ['code-clone', 'Code', 'live', false],
      ['planned-branch-selector', 'main', 'planned', false],
      ['planned-branches-destination', 'Branches', 'planned', false],
      ['planned-tags-destination', 'Tags', 'planned', false],
      ['planned-go-to-file', 'Go to file', 'planned', false],
      ['planned-add-file', 'Add file', 'planned', false],
      ['planned-releases', 'Releases', 'planned', false],
      ['planned-packages-artifacts', 'Packages / Artifacts', 'planned', false],
      ['planned-contributors', 'Contributors', 'planned', false],
      ['planned-languages', 'Languages', 'planned', false],
    ]);

    expect(widgets['repository-identity'].data).toEqual({
      status: 'live',
      value: {
        repositoryId: REPOSITORY_ID,
        canonicalPath: 'manticore/magrathea/git',
        name: 'git',
      },
      reason: null,
    });
    expect(widgets['code-navigation'].data).toEqual({
      status: 'derived-live',
      value: 3,
      boundaryLabel: 'complete root level',
      sourceState: 'live',
      reason: null,
    });
    expect(widgets['commits-navigation'].data).toEqual({
      status: 'derived-live',
      value: 2,
      boundaryLabel: 'complete bounded history',
      sourceState: 'live',
      reason: null,
    });
    expect(widgets['pull-requests-navigation'].data).toEqual({
      status: 'derived-live',
      value: 1,
      itemIds: ['42'],
      boundaryLabel: 'current collection',
      sourceState: 'live',
      reason: null,
    });
    expect(widgets['current-ref'].data).toEqual({
      status: 'live',
      value: { name: 'refs/heads/main', shortName: 'main' },
      reason: null,
    });
    expect(widgets['latest-commit'].data).toEqual({
      status: 'live',
      value: { objectId: COMMIT_ID, shortId: '91a23c964cfa' },
      reason: null,
    });
    expect(widgets['repository-collection-action'].data).toEqual({
      status: 'live',
      value: { href: '/api/groups/group-id/repositories' },
      reason: null,
    });
    expect(widgets['file-workbench'].data).toEqual({
      status: 'live',
      value: {
        treePath: '',
        commitId: COMMIT_ID,
        entries: [
          { path: 'pom.xml', kind: 'FILE' },
          { path: 'project.md', kind: 'FILE' },
          { path: 'src', kind: 'TREE' },
        ],
      },
      boundaryLabel: 'complete root level',
      sourceState: 'live',
      reason: null,
    });
    expect(widgets['about-summary'].data).toEqual({
      status: 'live',
      value: {
        source: { path: 'project.md', commitId: COMMIT_ID },
        content: 'Magrathea Git is a local-first Git forge.',
      },
      reason: null,
    });
    expect(widgets).not.toHaveProperty('refresh-repository-action');
    expect(widgets).not.toHaveProperty('repository-pulse');
    expect(widgets).not.toHaveProperty('project-document');
    expect(JSON.stringify(projection)).not.toMatch(/refresh|forge-refresh/i);
  });

  it('keeps the canonical ref fact separate from the dynamic local planned label', () => {
    const input = completeInput();
    input.rootTree.representation.ref = 'refs/heads/release-candidate';
    input.commits.representation.ref = 'refs/heads/release-candidate';

    const widgets = widgetsById(createRepositoryWidgetProjection(input));
    expect(widgets['current-ref'].data.value).toEqual({
      name: 'refs/heads/release-candidate',
      shortName: 'release-candidate',
    });
    expect(widgets['planned-branch-selector'].label).toBe('release-candidate');
    expect(widgets['planned-branch-selector'].data).toEqual({
      status: 'planned',
      reason: 'No selection',
    });
    expect(JSON.stringify(widgets['planned-branch-selector']))
      .not.toContain('refs/heads/release-candidate');
  });

  it('withholds root and commit values for truncated, incomplete, and non-root pages', () => {
    const truncated = completeInput();
    truncated.rootTree.representation.page.truncated = true;
    truncated.commits.representation.page.complete = false;

    const projection = createRepositoryWidgetProjection(truncated);
    const widgets = widgetsById(projection);
    expect(widgets['code-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'incomplete',
    });
    expect(widgets['file-workbench'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'incomplete',
    });
    expect(widgets['commits-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'incomplete',
    });
    expect(widgets['about-summary'].data.value).toBeNull();

    const nested = completeInput();
    nested.rootTree.representation.treePath = 'src';
    const nestedWidgets = widgetsById(createRepositoryWidgetProjection(nested));
    expect(nestedWidgets['code-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'non-root',
    });
    expect(nestedWidgets['file-workbench'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'non-root',
    });
    expect(nestedWidgets['about-summary'].data.value).toBeNull();
  });

  it('ignores stale payloads in loading, unavailable, forbidden, and incomplete envelopes', () => {
    const complete = completeInput();
    const prior = createRepositoryWidgetProjection(complete);
    expect(widgetsById(prior)['code-navigation'].data.value).toBe(3);

    const recomputed = createRepositoryWidgetProjection({
      repository: complete.repository,
      rootTree: {
        status: 'loading',
        representation: complete.rootTree.representation,
      },
      commits: {
        status: 'unavailable',
        reason: 'network-error',
        representation: complete.commits.representation,
      },
      pullRequests: {
        status: 'forbidden',
        representation: complete.pullRequests.representation,
      },
      projectDescription: {
        status: 'incomplete',
        representation: complete.projectDescription.representation,
        request: complete.projectDescription.request,
      },
    });
    const widgets = widgetsById(recomputed);

    expect(widgets['code-navigation'].data).toMatchObject({
      status: 'loading', value: null, sourceState: 'loading',
    });
    expect(widgets['commits-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'network-error',
    });
    expect(widgets['pull-requests-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, itemIds: [], reason: 'forbidden',
    });
    expect(widgets['current-ref'].data).toMatchObject({
      status: 'loading', value: null,
    });
    expect(widgets['latest-commit'].data).toMatchObject({
      status: 'loading', value: null,
    });
    expect(widgets['file-workbench'].data.value).toBeNull();
    expect(widgets['about-summary'].data).toMatchObject({
      status: 'loading', value: null,
    });
    expect(widgets['planned-branch-selector'].label).toBe('Current ref');
    expect(JSON.stringify(recomputed)).not.toContain(COMMIT_ID);
    expect(JSON.stringify(recomputed)).not.toContain('pom.xml');
  });

  it('rejects mismatched repository and exact-commit identities without stale facts', () => {
    const mismatched = completeInput();
    mismatched.rootTree.representation.repositoryId = OTHER_REPOSITORY_ID;
    mismatched.commits.representation.repositoryId = OTHER_REPOSITORY_ID;
    mismatched.pullRequests.representation.repositoryId = OTHER_REPOSITORY_ID;
    mismatched.projectDescription.representation.repositoryId = OTHER_REPOSITORY_ID;
    mismatched.projectDescription.request.repositoryId = OTHER_REPOSITORY_ID;

    const widgets = widgetsById(createRepositoryWidgetProjection(mismatched));
    for (const widgetId of [
      'code-navigation',
      'commits-navigation',
      'pull-requests-navigation',
      'current-ref',
      'latest-commit',
      'file-workbench',
      'about-summary',
    ]) {
      expect(widgets[widgetId].data.value).toBeNull();
    }

    const staleCommit = completeInput();
    staleCommit.commits.representation.capturedTip = OTHER_COMMIT_ID;
    staleCommit.commits.representation.commits[0].objectId = OTHER_COMMIT_ID;
    staleCommit.projectDescription.representation.commitId = OTHER_COMMIT_ID;
    staleCommit.projectDescription.request.commitId = OTHER_COMMIT_ID;
    const staleProjection = createRepositoryWidgetProjection(staleCommit);
    const staleWidgets = widgetsById(staleProjection);
    expect(staleWidgets['commits-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'commit-mismatch',
    });
    expect(staleWidgets['latest-commit'].data.value).toEqual({
      objectId: COMMIT_ID,
      shortId: '91a23c964cfa',
    });
    expect(staleWidgets['about-summary'].data.value).toBeNull();
    expect(JSON.stringify(staleProjection)).not.toContain(OTHER_COMMIT_ID);
  });

  it('does not fabricate author, message, language, license, visibility, or contributors', () => {
    const projection = createRepositoryWidgetProjection(completeInput());
    const nonPlannedData = projection.widgets
      .filter((widget) => widget.status !== 'planned')
      .map((widget) => widget.data);
    const keys = allKeys(nonPlannedData);

    expect(keys).not.toContain('author');
    expect(keys).not.toContain('message');
    expect(keys).not.toContain('language');
    expect(keys).not.toContain('license');
    expect(keys).not.toContain('visibility');
    expect(keys).not.toContain('contributors');
    expect(keys).not.toContain('contributorCount');
    expect(widgetsById(projection)['latest-commit'].data.value)
      .toEqual({ objectId: COMMIT_ID, shortId: '91a23c964cfa' });
  });

  it('projects exactly nine reasoned, number-free, inert planned forms', () => {
    const planned = createRepositoryWidgetProjection(completeInput()).widgets
      .filter((widget) => widget.status === 'planned');

    expect(planned.map(({ widgetId, label, data }) => ({
      widgetId,
      label,
      status: data.status,
      reason: data.reason,
    }))).toEqual([
      {
        widgetId: 'planned-branch-selector',
        label: 'main',
        status: 'planned',
        reason: 'No selection',
      },
      {
        widgetId: 'planned-branches-destination',
        label: 'Branches',
        status: 'planned',
        reason: 'Absent',
      },
      {
        widgetId: 'planned-tags-destination',
        label: 'Tags',
        status: 'planned',
        reason: 'Absent',
      },
      {
        widgetId: 'planned-go-to-file',
        label: 'Go to file',
        status: 'planned',
        reason: 'No browser',
      },
      {
        widgetId: 'planned-add-file',
        label: 'Add file',
        status: 'planned',
        reason: 'No write',
      },
      {
        widgetId: 'planned-releases',
        label: 'Releases',
        status: 'planned',
        reason: 'Release relation unavailable',
      },
      {
        widgetId: 'planned-packages-artifacts',
        label: 'Packages / Artifacts',
        status: 'planned',
        reason: 'Package or artifact relation unavailable',
      },
      {
        widgetId: 'planned-contributors',
        label: 'Contributors',
        status: 'planned',
        reason: 'Contributor relation unavailable',
      },
      {
        widgetId: 'planned-languages',
        label: 'Languages',
        status: 'planned',
        reason: 'Language data unavailable',
      },
    ]);
    for (const widget of planned) {
      expect(widget.interactive).toBe(false);
      expect(widget.data).toEqual({
        status: 'planned',
        reason: widget.data.reason,
      });
      const dataKeys = allKeys(widget.data);
      for (const forbiddenKey of [
        'href', 'action', 'count', 'value', 'enabled',
      ]) {
        expect(dataKeys).not.toContain(forbiddenKey);
      }
      expect(JSON.stringify(widget)).not.toMatch(/\d/);
    }
  });

  it('projects the selected closed review page as currently available', () => {
    const input = completeInput();
    input.pullRequests.representation.state = 'closed';
    input.pullRequests.representation.page = { after: '41' };
    input.pullRequests.representation.pullRequests = [
      { pullRequestId: '42', title: 'Archived review', status: 'MERGED' },
    ];

    const widgets = widgetsById(createRepositoryWidgetProjection(input));
    expect(widgets['pull-requests-navigation'].data).toMatchObject({
      status: 'derived-live',
      value: 1,
      itemIds: ['42'],
      boundaryLabel: 'current page',
    });
  });

  it('returns detached deeply immutable output and preserves safe empty content', () => {
    const input = completeInput();
    input.rootTree.representation.entries = [
      { path: 'project.md', kind: 'FILE', metadata: { exact: true } },
    ];
    input.commits.representation.commits = [];
    input.projectDescription.representation.content = '';
    input.pullRequests.representation.pullRequests = [];

    const projection = createRepositoryWidgetProjection(input);
    const widgets = widgetsById(projection);
    const projectedEntry = widgets['file-workbench'].data.value.entries[0];

    expect(widgets['commits-navigation'].data.value).toBe(0);
    expect(widgets['pull-requests-navigation'].data.value).toBe(0);
    expect(widgets['about-summary'].data.value.content).toBe('');
    expect(widgets['about-summary'].data.value.content).not.toContain('Unavailable');
    expect(projectedEntry).not.toBe(input.rootTree.representation.entries[0]);
    expect(projectedEntry.metadata).not.toBe(
      input.rootTree.representation.entries[0].metadata,
    );
    expect(Object.isFrozen(projection)).toBe(true);
    expect(Object.isFrozen(projection.inventory)).toBe(true);
    expect(Object.isFrozen(projection.widgets)).toBe(true);
    expect(Object.isFrozen(widgets['file-workbench'])).toBe(true);
    expect(Object.isFrozen(widgets['file-workbench'].data)).toBe(true);
    expect(Object.isFrozen(widgets['code-clone'].data)).toBe(true);
    expect(Object.isFrozen(projectedEntry)).toBe(true);
    expect(Object.isFrozen(projectedEntry.metadata)).toBe(true);
    expect(() => { projectedEntry.path = 'stale.md'; }).toThrow(TypeError);
    expect(input.rootTree.representation.entries[0].path).toBe('project.md');
    expect(Object.isFrozen(input.rootTree.representation.entries[0])).toBe(false);
  });
});

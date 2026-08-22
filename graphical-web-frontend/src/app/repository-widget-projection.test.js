import { describe, expect, it } from 'vitest';
import { createRepositoryWidgetProjection } from './repository-widget-projection.js';

const RECEIPT_ID = 'BL-REQWEB-FORGE-UX-V3-APPROVAL-v1';
const REPOSITORY_ID = '11111111-2222-3333-4444-555555555555';
const OTHER_REPOSITORY_ID = 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee';
const COMMIT_ID = '91a23c964cfa832e77e648598177706663ded758';
const OTHER_COMMIT_ID = 'ffffffffffffffffffffffffffffffffffffffff';

const RELATIONS = Object.freeze({
  self: 'self',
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
      [RELATIONS.self]: { href: `/api/repositories/${REPOSITORY_ID}` },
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

describe('V3 repository widget projection (BL-REQWEB-FORGE-UX-V3-APPROVAL-v1)', () => {
  it('projects the exact approved 3/2/1 snapshot and 19-widget inventory', () => {
    const projection = createRepositoryWidgetProjection(completeInput());
    const widgets = widgetsById(projection);

    expect(projection.receiptId).toBe(RECEIPT_ID);
    expect(projection.inventory).toEqual({
      total: 19,
      counts: { live: 8, 'derived-live': 4, planned: 7 },
    });
    expect(projection.widgets.map((widget) => [
      widget.widgetId,
      widget.status,
      widget.iconId,
      widget.interactive,
    ])).toEqual([
      ['repository-identity', 'live', 'semantic-repository', false],
      ['code-navigation', 'derived-live', 'forge-code', true],
      ['commits-navigation', 'derived-live', 'forge-commit', true],
      ['pull-requests-navigation', 'derived-live', 'forge-pull-request', true],
      ['current-ref', 'live', 'forge-branch-ref', false],
      ['latest-commit', 'live', 'forge-commit', true],
      ['repository-collection-action', 'live', 'forge-collection', true],
      ['refresh-repository-action', 'live', 'forge-refresh', true],
      ['file-workbench', 'live', 'forge-directory', true],
      ['project-document', 'live', 'forge-file', false],
      ['about-summary', 'live', 'semantic-codebase', false],
      ['repository-pulse', 'derived-live', 'forge-check-status', false],
      ['planned-clone-access', 'planned', 'semantic-cli', false],
      ['planned-branches-tags', 'planned', 'forge-branch-ref', false],
      ['planned-contributors-membership', 'planned', 'semantic-users', false],
      ['planned-releases', 'planned', 'forge-release', false],
      ['planned-external-checks', 'planned', 'forge-check-status', false],
      ['planned-external-artifacts', 'planned', 'forge-package-artifact', false],
      ['planned-governance-settings', 'planned', 'semantic-settings', false],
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
    expect(widgets['refresh-repository-action'].data).toEqual({
      status: 'live',
      value: { href: `/api/repositories/${REPOSITORY_ID}` },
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
    expect(widgets['project-document'].data).toEqual({
      status: 'live',
      value: {
        path: 'project.md',
        commitId: COMMIT_ID,
        content: '# Magrathea Git forge\n\nMagrathea Git is a local-first Git forge.\n\nSecond paragraph.',
      },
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
    expect(widgets['repository-pulse'].data).toEqual({
      status: 'derived-live',
      metrics: [
        {
          metricId: 'commits',
          status: 'derived-live',
          value: 2,
          boundaryLabel: 'complete bounded history',
          sourceState: 'live',
          reason: null,
        },
        {
          metricId: 'open-pull-requests',
          status: 'derived-live',
          value: 1,
          boundaryLabel: 'current collection',
          sourceState: 'live',
          reason: null,
        },
        {
          metricId: 'root-entries',
          status: 'derived-live',
          value: 3,
          boundaryLabel: 'complete root level',
          sourceState: 'live',
          reason: null,
        },
      ],
      reason: null,
    });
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
    expect(widgets['project-document'].data.value).toBeNull();
    expect(widgets['about-summary'].data.value).toBeNull();
    expect(widgets['repository-pulse'].data.metrics.map((metric) => metric.value))
      .toEqual([null, 1, null]);

    const nested = completeInput();
    nested.rootTree.representation.treePath = 'src';
    const nestedWidgets = widgetsById(createRepositoryWidgetProjection(nested));
    expect(nestedWidgets['code-navigation'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'non-root',
    });
    expect(nestedWidgets['file-workbench'].data).toMatchObject({
      status: 'unavailable', value: null, reason: 'non-root',
    });
    expect(nestedWidgets['project-document'].data.value).toBeNull();
  });

  it('ignores stale representations in loading, unavailable, and forbidden envelopes on pure recomputation', () => {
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
        status: 'loading',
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
    expect(widgets['project-document'].data).toMatchObject({
      status: 'loading', value: null,
    });
    expect(widgets['about-summary'].data).toMatchObject({
      status: 'loading', value: null,
    });
    expect(widgets['repository-pulse'].data.metrics.map((metric) => metric.value))
      .toEqual([null, null, null]);
    expect(JSON.stringify(recomputed)).not.toContain(COMMIT_ID);
    expect(JSON.stringify(recomputed)).not.toContain('pom.xml');
  });

  it('rejects mismatched repository and exact-commit identities without projecting stale payloads', () => {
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
      'project-document',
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
    expect(staleWidgets['project-document'].data.value).toBeNull();
    expect(staleWidgets['about-summary'].data.value).toBeNull();
    expect(JSON.stringify(staleProjection)).not.toContain(OTHER_COMMIT_ID);
  });

  it('does not fabricate author, message, language, license, visibility, or contributor data', () => {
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

  it('keeps the exact seven approved planned widgets number-free and inert', () => {
    const planned = createRepositoryWidgetProjection(completeInput()).widgets
      .filter((widget) => widget.status === 'planned');

    expect(planned.map(({ widgetId, iconId, data }) => ({
      widgetId,
      iconId,
      reason: data.reason,
    }))).toEqual([
      {
        widgetId: 'planned-clone-access',
        iconId: 'semantic-cli',
        reason: 'Planned until the repository advertises an authorized clone relation.',
      },
      {
        widgetId: 'planned-branches-tags',
        iconId: 'forge-branch-ref',
        reason: 'Only the selected ref is present; the current repository representation advertises no branches or tags management relation.',
      },
      {
        widgetId: 'planned-contributors-membership',
        iconId: 'semantic-users',
        reason: 'The current repository representation advertises no contributor or membership source.',
      },
      {
        widgetId: 'planned-releases',
        iconId: 'forge-release',
        reason: 'The current repository representation advertises no release surface.',
      },
      {
        widgetId: 'planned-external-checks',
        iconId: 'forge-check-status',
        reason: 'External Jenkins-like checks are absent from the current repository HAL and Magrathea does not claim an internal runner.',
      },
      {
        widgetId: 'planned-external-artifacts',
        iconId: 'forge-package-artifact',
        reason: 'External Nexus-like artifacts are absent from the current repository HAL and Magrathea does not claim an internal registry.',
      },
      {
        widgetId: 'planned-governance-settings',
        iconId: 'semantic-settings',
        reason: 'The current repository HAL advertises no repository governance or settings surface.',
      },
    ]);
    for (const widget of planned) {
      expect(widget.interactive).toBe(false);
      expect(widget.data.status).toBe('planned');
      expect(widget.data.value).toBeNull();
      expect(allKeys(widget)).not.toContain('href');
      expect(allKeys(widget)).not.toContain('count');
      expect(JSON.stringify(widget.data.value)).not.toMatch(/\d/);
    }
  });

  it('returns detached deeply immutable output and preserves safe empty content without fallback text', () => {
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
    expect(widgets['project-document'].data.value.content).toBe('');
    expect(widgets['about-summary'].data.value.content).toBe('');
    expect(widgets['project-document'].data.value.content).not.toContain('Unavailable');
    expect(projectedEntry).not.toBe(input.rootTree.representation.entries[0]);
    expect(projectedEntry.metadata).not.toBe(
      input.rootTree.representation.entries[0].metadata,
    );
    expect(Object.isFrozen(projection)).toBe(true);
    expect(Object.isFrozen(projection.inventory)).toBe(true);
    expect(Object.isFrozen(projection.widgets)).toBe(true);
    expect(Object.isFrozen(widgets['file-workbench'])).toBe(true);
    expect(Object.isFrozen(widgets['file-workbench'].data)).toBe(true);
    expect(Object.isFrozen(projectedEntry)).toBe(true);
    expect(Object.isFrozen(projectedEntry.metadata)).toBe(true);
    expect(() => { projectedEntry.path = 'stale.md'; }).toThrow(TypeError);
    expect(input.rootTree.representation.entries[0].path).toBe('project.md');
    expect(Object.isFrozen(input.rootTree.representation.entries[0])).toBe(false);
  });
});

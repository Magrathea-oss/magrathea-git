import { describe, expect, it } from 'vitest';
import {
  projectBreadcrumbLabels,
  projectGroupLocalLabel,
  projectRepositoryLocalName,
} from './local-label-projection.js';

const ROOT_GROUP_ID = '11111111-2222-3333-4444-555555555555';
const CHILD_GROUP_ID = '22222222-3333-4444-5555-666666666666';
const REPOSITORY_ID = '33333333-4444-5555-6666-777777777777';

const nestedGroup = {
  groupId: CHILD_GROUP_ID,
  parentGroupId: ROOT_GROUP_ID,
  slug: 'magrathea',
  route: 'manticore/magrathea',
};

const nestedRepository = {
  repositoryId: REPOSITORY_ID,
  parentGroupId: CHILD_GROUP_ID,
  name: 'git',
  canonicalPath: 'manticore/magrathea/git',
};

describe('pure local-label projection (BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1)', () => {
  it('separates manticore/magrathea/git local labels from canonical identity context', () => {
    const group = projectGroupLocalLabel(nestedGroup);
    const repository = projectRepositoryLocalName(nestedRepository);
    const breadcrumbs = projectBreadcrumbLabels(nestedRepository.canonicalPath);

    expect(group).toMatchObject({
      status: 'available',
      localLabel: 'magrathea',
      labelSource: 'slug',
      canonicalContext: {
        groupId: CHILD_GROUP_ID,
        parentGroupId: ROOT_GROUP_ID,
        route: 'manticore/magrathea',
      },
    });
    expect(repository).toMatchObject({
      status: 'available',
      localName: 'git',
      nameSource: 'name',
      canonicalContext: {
        repositoryId: REPOSITORY_ID,
        parentGroupId: CHILD_GROUP_ID,
        canonicalPath: 'manticore/magrathea/git',
        owningNamespace: 'manticore/magrathea',
      },
    });
    expect(breadcrumbs).toMatchObject({
      status: 'available',
      labels: ['manticore', 'magrathea', 'git'],
      canonicalContext: { canonicalPath: 'manticore/magrathea/git' },
    });
  });

  it('prefers an explicit nonblank group slug and repository name', () => {
    expect(projectGroupLocalLabel({
      slug: 'Café Team',
      route: 'parent/fallback-label',
    })).toMatchObject({
      status: 'available',
      localLabel: 'Café Team',
      labelSource: 'slug',
    });

    expect(projectRepositoryLocalName({
      name: 'Release Notes',
      canonicalPath: 'Caf%C3%A9%20Team/Release%20Notes',
    })).toMatchObject({
      status: 'available',
      localName: 'Release Notes',
      nameSource: 'name',
      canonicalContext: { owningNamespace: 'Caf%C3%A9%20Team' },
    });
  });

  it('falls back to the final decoded route or canonical-path segment', () => {
    expect(projectGroupLocalLabel({
      slug: '   ',
      route: 'manticore/magrathea',
      canonicalRoute: 'ignored/route',
    })).toMatchObject({
      status: 'available',
      localLabel: 'magrathea',
      labelSource: 'route',
    });

    expect(projectGroupLocalLabel({
      canonicalRoute: 'manticore/Caf%C3%A9%20Team',
    })).toMatchObject({
      status: 'available',
      localLabel: 'Café Team',
      labelSource: 'canonicalRoute',
    });

    expect(projectRepositoryLocalName({
      name: '\t',
      canonicalPath: 'manticore/magrathea/git',
      canonicalRoute: 'ignored/repository',
    })).toMatchObject({
      status: 'available',
      localName: 'git',
      nameSource: 'canonicalPath',
      canonicalContext: { owningNamespace: 'manticore/magrathea' },
    });

    expect(projectRepositoryLocalName({
      canonicalRoute: 'manticore/magrathea/forge%20tools',
    })).toMatchObject({
      status: 'available',
      localName: 'forge tools',
      nameSource: 'canonicalRoute',
      canonicalContext: { owningNamespace: 'manticore/magrathea' },
    });
  });

  it('subtracts only the exact final repository segment from the owning namespace', () => {
    const projection = projectRepositoryLocalName({
      name: 'git',
      canonicalPath: 'manticore/git/git',
    });

    expect(projection.status).toBe('available');
    expect(projection.localName).toBe('git');
    expect(projection.canonicalContext.owningNamespace).toBe('manticore/git');
  });

  it('returns an unavailable state when an explicit repository name conflicts with the final segment', () => {
    const projection = projectRepositoryLocalName({
      repositoryId: REPOSITORY_ID,
      name: 'git',
      canonicalPath: 'manticore/magrathea/not-git',
    });

    expect(projection).toMatchObject({
      status: 'unavailable',
      localName: null,
      nameSource: null,
      reason: 'local-name-mismatch',
      canonicalContext: {
        repositoryId: REPOSITORY_ID,
        canonicalPath: 'manticore/magrathea/not-git',
        owningNamespace: null,
      },
    });
    expect(Object.isFrozen(projection)).toBe(true);
    expect(Object.isFrozen(projection.canonicalContext)).toBe(true);
  });

  it.each([
    ['empty path', ''],
    ['leading slash', '/manticore/magrathea/git'],
    ['trailing slash', 'manticore/magrathea/git/'],
    ['empty middle segment', 'manticore//git'],
    ['blank decoded segment', 'manticore/%20/git'],
    ['dot segment', 'manticore/./git'],
    ['dot-dot segment', 'manticore/%2E%2E/git'],
    ['malformed percent encoding', 'manticore/%E2%82/git'],
    ['decoded slash', 'manticore/magrathea%2Fgit'],
  ])('returns safe unavailable breadcrumbs for a malformed canonical path: %s', (_case, path) => {
    const projection = projectBreadcrumbLabels(path);

    expect(projection).toMatchObject({
      status: 'unavailable',
      labels: [],
      reason: 'malformed-canonical-path',
      canonicalContext: { canonicalPath: path },
    });
    expect(Object.isFrozen(projection)).toBe(true);
    expect(Object.isFrozen(projection.labels)).toBe(true);
    expect(Object.isFrozen(projection.canonicalContext)).toBe(true);
  });

  it('does not admit a valid explicit label beside malformed canonical context', () => {
    expect(projectGroupLocalLabel({
      slug: 'magrathea',
      route: 'manticore//magrathea',
    })).toMatchObject({
      status: 'unavailable',
      localLabel: null,
      reason: 'malformed-canonical-path',
    });

    expect(projectRepositoryLocalName({
      name: 'git',
      canonicalPath: '/manticore/magrathea/git',
    })).toMatchObject({
      status: 'unavailable',
      localName: null,
      reason: 'malformed-canonical-path',
    });
  });

  it('preserves Unicode and spaces while producing individual, non-cumulative breadcrumbs', () => {
    const projection = projectBreadcrumbLabels(
      'Équipe%20Manticore/Magrathea%20Lab/%E6%97%A5%E6%9C%AC%E8%AA%9E%20repo',
    );

    expect(projection).toMatchObject({
      status: 'available',
      labels: ['Équipe Manticore', 'Magrathea Lab', '日本語 repo'],
    });
    expect(projection.labels).not.toContain('Équipe Manticore/Magrathea Lab');
  });

  it('returns detached deeply immutable projections without changing stable input identity', () => {
    const groupInput = { ...nestedGroup };
    const repositoryInput = { ...nestedRepository };
    const originalGroup = { ...groupInput };
    const originalRepository = { ...repositoryInput };

    const group = projectGroupLocalLabel(groupInput);
    const repository = projectRepositoryLocalName(repositoryInput);
    const breadcrumbs = projectBreadcrumbLabels(repositoryInput.canonicalPath);

    expect(groupInput).toEqual(originalGroup);
    expect(repositoryInput).toEqual(originalRepository);
    expect(Object.isFrozen(groupInput)).toBe(false);
    expect(Object.isFrozen(repositoryInput)).toBe(false);
    expect(group.canonicalContext).not.toBe(groupInput);
    expect(repository.canonicalContext).not.toBe(repositoryInput);

    for (const value of [
      group,
      group.canonicalContext,
      repository,
      repository.canonicalContext,
      breadcrumbs,
      breadcrumbs.labels,
      breadcrumbs.canonicalContext,
    ]) {
      expect(Object.isFrozen(value)).toBe(true);
    }

    expect(() => {
      group.canonicalContext.route = 'replaced';
    }).toThrow(TypeError);
    expect(() => {
      repository.canonicalContext.repositoryId = 'replaced';
    }).toThrow(TypeError);
    expect(() => {
      breadcrumbs.labels.push('replaced');
    }).toThrow(TypeError);

    expect(groupInput).toEqual(originalGroup);
    expect(repositoryInput).toEqual(originalRepository);
  });

  it('keeps every visible local label slash-free while retaining slashful canonical context', () => {
    const group = projectGroupLocalLabel(nestedGroup);
    const repository = projectRepositoryLocalName(nestedRepository);
    const breadcrumbs = projectBreadcrumbLabels(nestedRepository.canonicalPath);
    const visibleLabels = [group.localLabel, repository.localName, ...breadcrumbs.labels];

    expect(visibleLabels).toEqual(['magrathea', 'git', 'manticore', 'magrathea', 'git']);
    expect(visibleLabels.every((label) => !label.includes('/'))).toBe(true);
    expect(group.canonicalContext.route).toContain('/');
    expect(repository.canonicalContext.canonicalPath).toContain('/');
    expect(repository.canonicalContext.owningNamespace).toContain('/');
  });
});

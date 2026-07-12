import { describe, expect, it } from 'vitest';

import type {
  PolicyCatalog,
  PolicyCatalogEntry,
  PreviewFreshnessBasis,
  ProfileIdentity,
} from './contracts';
import {
  initialPolicySelectionState,
  invalidatePreviewWhenBasisChanges,
  selectExactCatalogEntry,
} from './policyState';

const identity: ProfileIdentity = {
  family: 'magrathea:git-flow',
  version: '1.0.0',
  semanticHash: 'sha256:profile-a',
};

const entry: PolicyCatalogEntry = {
  identity,
  displayName: 'Git Flow',
  summary: 'Production and development branch governance.',
  provenance: {
    publisher: 'Magrathea Git',
    sourceRevision: 'governance-revision-1',
    contentHash: 'sha256:source-a',
  },
  compatibility: {
    schema: { required: '1', status: 'compatible' },
    compiler: { required: '1', status: 'compatible' },
  },
  bootstrap: {
    required: true,
    requiredRefs: ['refs/heads/main', 'refs/heads/develop'],
    atomicRefCreationRequired: true,
    verificationRequiredBeforeWritability: true,
  },
  familyPermanence: 'permanent-for-repository-in-r1',
};

const catalog: PolicyCatalog = {
  revision: 'catalog-revision-1',
  entries: [entry],
};

const basis: PreviewFreshnessBasis = {
  catalogRevision: 'catalog-revision-1',
  refsRevision: 'refs-1',
  pullRequestsRevision: 'pull-requests-1',
  permissionsRevision: 'permissions-1',
  policyFactsRevision: 'policy-facts-1',
};

describe('repository policy selection', () => {
  it('starts without implicitly selecting the first catalog entry', () => {
    expect(initialPolicySelectionState(catalog)).toEqual({
      kind: 'unselected',
      catalogRevision: 'catalog-revision-1',
    });
  });

  it('selects only an exact catalog identity and requests a side-effect-free local preview', () => {
    const selected = selectExactCatalogEntry(
      initialPolicySelectionState(catalog),
      catalog,
      identity,
      basis,
    );

    expect(selected).toMatchObject({
      kind: 'selected',
      entry,
      preview: {
        kind: 'requested',
        profile: identity,
        effects: {
          createsRepository: false,
          bindsProfile: false,
          makesRepositoryWritable: false,
        },
      },
    });

    const wrongHash = selectExactCatalogEntry(
      initialPolicySelectionState(catalog),
      catalog,
      { ...identity, semanticHash: 'sha256:different' },
      basis,
    );

    expect(wrongHash.kind).toBe('unselected');
  });

  it('marks a preview stale when a relevant freshness revision changes', () => {
    const selected = selectExactCatalogEntry(
      initialPolicySelectionState(catalog),
      catalog,
      identity,
      basis,
    );

    const stale = invalidatePreviewWhenBasisChanges(selected, {
      ...basis,
      permissionsRevision: 'permissions-2',
      policyFactsRevision: 'policy-facts-2',
    });

    expect(stale.kind).toBe('selected');
    if (stale.kind !== 'selected') return;

    expect(stale.preview.freshness).toEqual({
      kind: 'stale',
      basis,
      changed: ['permissions', 'policy-facts'],
    });
  });
});

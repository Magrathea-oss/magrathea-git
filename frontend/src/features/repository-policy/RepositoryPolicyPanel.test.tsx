import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import type { PolicyCatalogEntry, ProfilePreviewSummary } from './contracts';
import {
  ProfileCatalogList,
  ProfilePreviewPanel,
  RepositoryPolicyPanel,
} from './RepositoryPolicyPanel';

const baseEntry: PolicyCatalogEntry = {
  identity: {
    family: 'steadfast',
    version: '1.2.0',
    semanticHash: 'sha256:alpha',
  },
  displayName: 'Steadfast review',
  summary: 'Review-gated production with a development line.',
  provenance: {
    publisher: 'Policy council',
    sourceRevision: 'catalog-42',
    contentHash: 'sha256:source-alpha',
  },
  compatibility: {
    schema: { required: '2', status: 'compatible' },
    compiler: { required: '4.1', status: 'compatible' },
  },
  bootstrap: {
    required: true,
    requiredRefs: ['refs/heads/main', 'refs/heads/develop'],
    atomicRefCreationRequired: true,
    verificationRequiredBeforeWritability: true,
  },
  familyPermanence: 'permanent-for-repository-in-r1',
};

const secondEntry: PolicyCatalogEntry = {
  ...baseEntry,
  identity: {
    family: 'measured',
    version: '3.0.0',
    semanticHash: 'sha256:beta',
  },
  displayName: 'Measured delivery',
  summary: 'A separately identified policy profile.',
};

const preview: ProfilePreviewSummary = {
  identity: baseEntry.identity,
  topology: {
    productionRef: 'refs/heads/main',
    developmentRef: 'refs/heads/develop',
    initialRefs: ['refs/heads/main', 'refs/heads/develop'],
  },
  provenance: baseEntry.provenance,
  compatibility: baseEntry.compatibility,
  bootstrap: baseEntry.bootstrap,
  freshness: {
    kind: 'current',
    basis: {
      catalogRevision: 'catalog-42',
      refsRevision: 'refs-7',
      pullRequestsRevision: 'prs-3',
      permissionsRevision: 'permissions-9',
      policyFactsRevision: 'facts-2',
    },
  },
};

describe('ProfileCatalogList', () => {
  it('does not select an entry merely because it is first in catalog order', () => {
    render(
      <ProfileCatalogList
        entries={[baseEntry, secondEntry]}
        selectedIdentity={null}
        onSelect={vi.fn()}
      />,
    );

    expect(
      screen.getByRole('radio', { name: /Steadfast review/ }),
    ).not.toBeChecked();
    expect(
      screen.getByRole('radio', { name: /Measured delivery/ }),
    ).not.toBeChecked();
  });

  it('selects the exact labeled option by pointer and keyboard', async () => {
    const user = userEvent.setup();
    const onSelect = vi.fn();
    const { rerender } = render(
      <ProfileCatalogList
        entries={[baseEntry, secondEntry]}
        selectedIdentity={null}
        onSelect={onSelect}
      />,
    );

    await user.click(screen.getByText('Measured delivery'));
    expect(onSelect).toHaveBeenLastCalledWith(secondEntry.identity);

    rerender(
      <ProfileCatalogList
        entries={[baseEntry, secondEntry]}
        selectedIdentity={secondEntry.identity}
        onSelect={onSelect}
      />,
    );
    const selectedRadio = screen.getByRole('radio', {
      name: /Measured delivery/,
    });
    expect(selectedRadio).toBeChecked();

    selectedRadio.focus();
    await user.keyboard('[ArrowUp]');
    expect(onSelect).toHaveBeenLastCalledWith(baseEntry.identity);
  });
});

describe('RepositoryPolicyPanel', () => {
  it.each([
    ['loading', /Loading authorized policy profiles/],
    ['error', /Catalog unavailable: access failed/],
    ['empty', /No policy profiles are available/],
  ] as const)('renders an honest %s catalog state', (kind, expected) => {
    const catalog =
      kind === 'loading'
        ? ({ kind: 'loading' } as const)
        : kind === 'error'
          ? ({ kind: 'error', message: 'access failed' } as const)
          : ({ kind: 'ready', entries: [] } as const);

    render(
      <RepositoryPolicyPanel
        catalog={catalog}
        selectedIdentity={null}
        onSelect={vi.fn()}
        preview={{ kind: 'idle' }}
      />,
    );

    expect(screen.getByText(expected)).toBeVisible();
  });

  it('explains permanent-family R1 semantics without offering a binding action', () => {
    render(
      <RepositoryPolicyPanel
        catalog={{ kind: 'ready', entries: [baseEntry] }}
        selectedIdentity={null}
        onSelect={vi.fn()}
        preview={{ kind: 'idle' }}
      />,
    );

    expect(
      screen.getByRole('heading', { name: 'Permanent family in R1' }),
    ).toBeVisible();
    expect(screen.getByText(/cannot be changed in R1/)).toBeVisible();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });
});

describe('ProfilePreviewPanel', () => {
  it('renders immutable provenance and side-effect assurances', () => {
    render(<ProfilePreviewPanel state={{ kind: 'ready', preview }} />);

    expect(
      screen.getByRole('heading', { name: 'Immutable profile identity' }),
    ).toBeVisible();
    expect(screen.getByText('sha256:alpha')).toBeVisible();
    expect(screen.getByText('Policy council')).toBeVisible();
    expect(
      screen.getByText(/does not create a repository, bind a profile/),
    ).toBeVisible();
    expect(screen.getByText('Fresh preview')).toHaveAttribute('role', 'status');
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('announces stale dimensions and preview errors', () => {
    const { rerender } = render(
      <ProfilePreviewPanel
        state={{
          kind: 'ready',
          preview: {
            ...preview,
            freshness: {
              kind: 'stale',
              basis: preview.freshness.basis,
              changed: ['refs', 'permissions'],
            },
          },
        }}
      />,
    );

    expect(screen.getByRole('alert')).toHaveTextContent('refs, permissions');

    rerender(
      <ProfilePreviewPanel
        state={{ kind: 'error', message: 'facts changed' }}
      />,
    );
    expect(screen.getByRole('alert')).toHaveTextContent(
      'Preview unavailable: facts changed',
    );
  });

  it('groups compatibility and bootstrap information under an accessible label', () => {
    render(<ProfilePreviewPanel state={{ kind: 'ready', preview }} />);

    const badges = screen.getByRole('list', {
      name: 'Compatibility and bootstrap status',
    });
    expect(within(badges).getByText('Schema compatible: 2')).toBeVisible();
    expect(within(badges).getByText('Bootstrap required')).toBeVisible();
    expect(
      within(badges).getByText('Verification before writability'),
    ).toBeVisible();
  });
});

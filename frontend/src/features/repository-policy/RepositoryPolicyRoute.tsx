import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';

import type { ProfileIdentity } from './contracts';
import type { PolicyCatalogPort } from './ports';
import {
  type CatalogViewState,
  RepositoryPolicyPanel,
} from './RepositoryPolicyPanel';

export interface RepositoryPolicyRouteProps {
  readonly catalogPort: PolicyCatalogPort | undefined;
}

interface CatalogLoadState {
  readonly repositoryId: string;
  readonly catalog: CatalogViewState;
}

const unavailableCatalog: CatalogViewState = {
  kind: 'error',
  message: 'the policy catalog browser adapter is not configured',
};

function initialCatalogState(
  repositoryId: string,
  catalogPort: PolicyCatalogPort | undefined,
): CatalogLoadState {
  return {
    repositoryId,
    catalog:
      catalogPort === undefined ? unavailableCatalog : { kind: 'loading' },
  };
}

/** Thin route boundary between router context and the runtime-neutral policy port. */
export function RepositoryPolicyRoute({
  catalogPort,
}: RepositoryPolicyRouteProps) {
  const { repositoryId = '' } = useParams();
  const [loadState, setLoadState] = useState(() =>
    initialCatalogState(repositoryId, catalogPort),
  );
  const [selection, setSelection] = useState<{
    readonly repositoryId: string;
    readonly identity: ProfileIdentity;
  } | null>(null);

  useEffect(() => {
    if (catalogPort === undefined || repositoryId === '') {
      return;
    }

    let active = true;
    void Promise.resolve()
      .then(() => catalogPort.loadVisibleCatalog({ repositoryId }))
      .then((catalog) => {
        if (active) {
          setLoadState({
            repositoryId,
            catalog: { kind: 'ready', entries: catalog.entries },
          });
        }
      })
      .catch(() => {
        if (active) {
          setLoadState({
            repositoryId,
            catalog: {
              kind: 'error',
              message: 'authorized policy profiles could not be loaded',
            },
          });
        }
      });

    return () => {
      active = false;
    };
  }, [catalogPort, repositoryId]);

  const catalog =
    catalogPort === undefined
      ? unavailableCatalog
      : loadState.repositoryId === repositoryId
        ? loadState.catalog
        : ({ kind: 'loading' } as const);
  const selectedIdentity =
    selection?.repositoryId === repositoryId ? selection.identity : null;
  const preview =
    catalog.kind === 'loading'
      ? ({
          kind: 'unavailable',
          message: 'Profile preview will be available after profiles load.',
        } as const)
      : catalog.kind === 'error'
        ? ({
            kind: 'unavailable',
            message:
              'Profile preview is not available while the catalog is unavailable.',
          } as const)
        : catalog.entries.length === 0
          ? ({
              kind: 'unavailable',
              message:
                'Profile preview is not available because no profiles are available.',
            } as const)
          : ({
              kind: 'unavailable',
              message:
                'Profile preview requires a future browser adapter and performs no backend action here.',
            } as const);

  return (
    <RepositoryPolicyPanel
      catalog={catalog}
      selectedIdentity={selectedIdentity}
      onSelect={(identity) => setSelection({ repositoryId, identity })}
      preview={preview}
    />
  );
}

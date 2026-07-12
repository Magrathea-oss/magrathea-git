import { useId } from 'react';

import type {
  BootstrapSummary,
  CompatibilitySummary,
  PolicyCatalogEntry,
  PreviewFreshness,
  ProfileIdentity,
  ProfilePreviewSummary,
  ProvenanceSummary,
} from './contracts';
import { profilesAreIdentical } from './policyState';

export type CatalogViewState =
  | { readonly kind: 'loading' }
  | { readonly kind: 'error'; readonly message: string }
  | { readonly kind: 'ready'; readonly entries: readonly PolicyCatalogEntry[] };

export type PreviewViewState =
  | { readonly kind: 'idle' }
  | { readonly kind: 'loading' }
  | { readonly kind: 'unavailable'; readonly message: string }
  | { readonly kind: 'error'; readonly message: string }
  | { readonly kind: 'ready'; readonly preview: ProfilePreviewSummary };

export interface ProfileCatalogListProps {
  readonly entries: readonly PolicyCatalogEntry[];
  readonly selectedIdentity: ProfileIdentity | null;
  readonly onSelect: (identity: ProfileIdentity) => void;
}

function identityKey(identity: ProfileIdentity): string {
  return `${identity.family}:${identity.version}:${identity.semanticHash}`;
}

export function ProfileCatalogList({
  entries,
  selectedIdentity,
  onSelect,
}: ProfileCatalogListProps) {
  const groupName = useId();

  if (entries.length === 0) {
    return (
      <p className="policy-state policy-state--empty" role="status">
        No policy profiles are available for this repository.
      </p>
    );
  }

  return (
    <fieldset className="profile-catalog">
      <legend>Choose one exact profile</legend>
      <p className="profile-catalog__hint">
        Selection is explicit. No profile is chosen from catalog order.
      </p>
      <div className="profile-catalog__list">
        {entries.map((entry) => {
          const optionId = `${groupName}-${identityKey(entry.identity)}`;
          const checked =
            selectedIdentity !== null &&
            profilesAreIdentical(selectedIdentity, entry.identity);

          return (
            <label
              className="profile-option"
              htmlFor={optionId}
              key={identityKey(entry.identity)}
            >
              <input
                checked={checked}
                id={optionId}
                name={groupName}
                onChange={() => onSelect(entry.identity)}
                type="radio"
              />
              <span className="profile-option__body">
                <span className="profile-option__title">
                  {entry.displayName}
                </span>
                <span className="profile-option__summary">{entry.summary}</span>
                <span className="profile-option__coordinate">
                  {entry.identity.family} · {entry.identity.version}
                </span>
                <CompatibilityBootstrapBadges
                  bootstrap={entry.bootstrap}
                  compatibility={entry.compatibility}
                />
              </span>
            </label>
          );
        })}
      </div>
    </fieldset>
  );
}

export interface ImmutableProfileSummaryProps {
  readonly identity: ProfileIdentity;
  readonly provenance: ProvenanceSummary;
}

export function ImmutableProfileSummary({
  identity,
  provenance,
}: ImmutableProfileSummaryProps) {
  const headingId = useId();

  return (
    <section className="identity-summary" aria-labelledby={headingId}>
      <h4 id={headingId}>Immutable profile identity</h4>
      <dl className="policy-facts">
        <div>
          <dt>Family</dt>
          <dd>{identity.family}</dd>
        </div>
        <div>
          <dt>Version</dt>
          <dd>{identity.version}</dd>
        </div>
        <div>
          <dt>Semantic hash</dt>
          <dd>
            <code>{identity.semanticHash}</code>
          </dd>
        </div>
        <div>
          <dt>Publisher</dt>
          <dd>{provenance.publisher}</dd>
        </div>
        <div>
          <dt>Source revision</dt>
          <dd>
            <code>{provenance.sourceRevision}</code>
          </dd>
        </div>
        <div>
          <dt>Content hash</dt>
          <dd>
            <code>{provenance.contentHash}</code>
          </dd>
        </div>
      </dl>
    </section>
  );
}

export interface CompatibilityBootstrapBadgesProps {
  readonly compatibility: CompatibilitySummary;
  readonly bootstrap: BootstrapSummary;
}

export function CompatibilityBootstrapBadges({
  compatibility,
  bootstrap,
}: CompatibilityBootstrapBadgesProps) {
  return (
    <ul
      className="policy-badges"
      aria-label="Compatibility and bootstrap status"
    >
      <li
        className={`policy-badge policy-badge--${compatibility.schema.status}`}
      >
        Schema {compatibility.schema.status}: {compatibility.schema.required}
      </li>
      <li
        className={`policy-badge policy-badge--${compatibility.compiler.status}`}
      >
        Compiler {compatibility.compiler.status}:{' '}
        {compatibility.compiler.required}
      </li>
      <li
        className={`policy-badge policy-badge--${bootstrap.required ? 'attention' : 'quiet'}`}
      >
        {bootstrap.required ? 'Bootstrap required' : 'No bootstrap required'}
      </li>
      {bootstrap.atomicRefCreationRequired ? (
        <li className="policy-badge">Atomic ref creation</li>
      ) : null}
      <li className="policy-badge">Verification before writability</li>
    </ul>
  );
}

export function PermanentFamilyNotice() {
  return (
    <aside className="family-notice" aria-labelledby="family-notice-title">
      <h3 id="family-notice-title">Permanent family in R1</h3>
      <p>
        After a repository is created, its policy family cannot be changed in
        R1. Future bindings may move only to another version in the same family.
        Previewing a profile here does not create a repository or bind that
        family.
      </p>
    </aside>
  );
}

export interface PreviewFreshnessStatusProps {
  readonly freshness: PreviewFreshness;
}

export function PreviewFreshnessStatus({
  freshness,
}: PreviewFreshnessStatusProps) {
  if (freshness.kind === 'current') {
    return (
      <p className="freshness freshness--current" role="status">
        Fresh preview
      </p>
    );
  }

  return (
    <div className="freshness freshness--stale" role="alert">
      <strong>Stale preview</strong>
      <span>
        Changed since preview: {freshness.changed.join(', ')}. Request a fresh
        preview before relying on it.
      </span>
    </div>
  );
}

export interface ProfilePreviewPanelProps {
  readonly state: PreviewViewState;
}

export function ProfilePreviewPanel({ state }: ProfilePreviewPanelProps) {
  if (state.kind === 'idle') {
    return (
      <p className="policy-state policy-state--empty" role="status">
        Select an exact profile to preview its effects.
      </p>
    );
  }
  if (state.kind === 'loading') {
    return (
      <p className="policy-state" role="status">
        Preparing a side-effect-free preview…
      </p>
    );
  }
  if (state.kind === 'unavailable') {
    return (
      <p className="policy-state policy-state--empty" role="status">
        {state.message}
      </p>
    );
  }
  if (state.kind === 'error') {
    return (
      <p className="policy-state policy-state--error" role="alert">
        Preview unavailable: {state.message}
      </p>
    );
  }

  const { preview } = state;
  return (
    <section className="preview-panel" aria-labelledby="preview-title">
      <div className="preview-panel__heading">
        <div>
          <p className="eyebrow">Local simulation</p>
          <h3 id="preview-title">Side-effect-free preview</h3>
        </div>
        <PreviewFreshnessStatus freshness={preview.freshness} />
      </div>
      <p className="preview-panel__assurance">
        This preview does not create a repository, bind a profile, or make a
        repository writable.
      </p>
      <ImmutableProfileSummary
        identity={preview.identity}
        provenance={preview.provenance}
      />
      <CompatibilityBootstrapBadges
        compatibility={preview.compatibility}
        bootstrap={preview.bootstrap}
      />
      <section aria-labelledby="topology-title">
        <h4 id="topology-title">Proposed ref topology</h4>
        <dl className="policy-facts">
          <div>
            <dt>Production ref</dt>
            <dd>
              <code>{preview.topology.productionRef}</code>
            </dd>
          </div>
          <div>
            <dt>Development ref</dt>
            <dd>
              {preview.topology.developmentRef === null ? (
                'None'
              ) : (
                <code>{preview.topology.developmentRef}</code>
              )}
            </dd>
          </div>
          <div>
            <dt>Initial refs</dt>
            <dd>
              {preview.topology.initialRefs.length === 0
                ? 'None'
                : preview.topology.initialRefs.join(', ')}
            </dd>
          </div>
        </dl>
      </section>
    </section>
  );
}

export interface RepositoryPolicyPanelProps {
  readonly catalog: CatalogViewState;
  readonly selectedIdentity: ProfileIdentity | null;
  readonly onSelect: (identity: ProfileIdentity) => void;
  readonly preview: PreviewViewState;
}

export function RepositoryPolicyPanel({
  catalog,
  selectedIdentity,
  onSelect,
  preview,
}: RepositoryPolicyPanelProps) {
  return (
    <section
      className="repository-policy-panel"
      aria-labelledby="repository-policy-title"
    >
      <header className="policy-intro">
        <p className="eyebrow">Repository governance</p>
        <h2 id="repository-policy-title">Repository policy</h2>
        <p>
          Inspect authorized profiles and preview one exact identity before any
          separate creation or binding workflow.
        </p>
      </header>
      <PermanentFamilyNotice />
      <div className="policy-workspace">
        <section
          className="policy-catalog-panel"
          aria-labelledby="catalog-title"
          aria-busy={catalog.kind === 'loading'}
        >
          <h3 id="catalog-title">Profile catalog</h3>
          {catalog.kind === 'loading' ? (
            <p className="policy-state" role="status">
              Loading authorized policy profiles…
            </p>
          ) : null}
          {catalog.kind === 'error' ? (
            <p className="policy-state policy-state--error" role="alert">
              Catalog unavailable: {catalog.message}
            </p>
          ) : null}
          {catalog.kind === 'ready' ? (
            <ProfileCatalogList
              entries={catalog.entries}
              selectedIdentity={selectedIdentity}
              onSelect={onSelect}
            />
          ) : null}
        </section>
        <ProfilePreviewPanel state={preview} />
      </div>
    </section>
  );
}

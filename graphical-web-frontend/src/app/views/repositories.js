import { isVanillaRepository, stripVanillaGovernanceLinks } from '../vanilla-render-guard.js';
import {
  appendViewChildren,
  clearView,
  createEntityForm,
  createEntityMarker,
  createLoadingStatus,
  createPageHeader,
  createPlannedCapabilities,
  createSectionHeading,
  createStatusPanel,
  createViewElement,
  setViewAttribute,
} from './shell-components.js';

const NAVIGATION_RELATIONS = new Map([
  ['self', 'Repository representation'],
  ['urn:magrathea-git:rel:repositories-navigation', 'Repository collection'],
]);

function repositoryTitle(state, repository) {
  return state.title
    ?? repository.canonicalPath
    ?? repository.canonicalRoute
    ?? repository.name
    ?? 'Repository';
}

function linkHref(link) {
  const candidate = Array.isArray(link) ? link[0] : link;
  return typeof candidate?.href === 'string' && candidate.href.trim()
    ? candidate.href
    : null;
}

function createFact(term, value) {
  const wrapper = createViewElement('div', { className: 'repository-fact' });
  appendViewChildren(
    wrapper,
    createViewElement('dt', { text: term }),
    createViewElement('dd', { text: value }),
  );
  return wrapper;
}

function createRepositoryNavigation(repository) {
  const section = createViewElement('section', {
    className: 'catalog-section catalog-section--navigation',
    attributes: { 'aria-labelledby': 'repository-navigation-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-navigation-title',
    title: 'Advertised navigation',
    description: 'Current supported relations only; no destination is inferred.',
  }));

  const guarded = stripVanillaGovernanceLinks(repository);
  const links = Object.entries(guarded?._links ?? {})
    .filter(([relation]) => NAVIGATION_RELATIONS.has(relation))
    .map(([relation, link]) => ({
      relation,
      href: linkHref(link),
      label: NAVIGATION_RELATIONS.get(relation),
    }))
    .filter(({ href }) => href != null);

  if (links.length === 0) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No available repository navigation',
      message: 'The current representation does not advertise a repository link supported by this shell.',
    }));
    return section;
  }

  const list = createViewElement('ul', { className: 'advertised-link-list' });
  for (const { relation, href, label } of links) {
    const item = createViewElement('li');
    appendViewChildren(item, createViewElement('a', {
      className: 'advertised-link',
      text: label,
      attributes: {
        href,
        'data-hal-relation': relation,
      },
    }));
    appendViewChildren(list, item);
  }
  appendViewChildren(section, list);
  return section;
}

// repositoryCreateForm — a create-repository form backed ONLY by an advertised
// create-repository affordance from router state `create.*`. It needs a group
// context href to submit through the router; without both it stays absent, so
// no route is ever synthesized where a link is advertised but unusable.
function repositoryCreateForm({ state, router }) {
  const affordance = state?.create?.repository;
  const groupHref = state?.groupHref;
  if (typeof affordance !== 'string' || !affordance.trim()) {
    return null;
  }
  if (typeof groupHref !== 'string' || !groupHref.trim()) {
    return null;
  }
  if (typeof router?.createRepository !== 'function') {
    return null;
  }

  const section = createViewElement('section', {
    className: 'catalog-section catalog-section--create',
    attributes: { 'aria-labelledby': 'create-repository-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'create-repository-title',
    title: 'Create',
    description: 'Backed only by the advertised create-repository affordance of the current context.',
  }));
  const grid = createViewElement('div', { className: 'create-form-grid' });
  appendViewChildren(grid, createEntityForm({
    affordance,
    headingLabel: 'Create repository',
    fieldLabel: 'Repository name',
    fieldName: 'name',
    placeholder: 'repository-name',
    onSubmit: (name) => { void router.createRepository(affordance, name); },
  }));
  appendViewChildren(section, grid);
  return section;
}

export function renderRepositoriesView({ state, region, router = {} }) {
  clearView(region);

  const repository = state.representation ?? {};
  const title = repositoryTitle(state, repository);
  const view = createViewElement('div', { className: 'view-stack view-stack--repository' });
  setViewAttribute(region, 'aria-busy', state.loading === true ? 'true' : 'false');

  appendViewChildren(view, createPageHeader({
    eyebrow: 'Live repository summary',
    title,
    description: 'Repository identity supplied by the current namespace response.',
  }));

  if (state.offline === true) {
    appendViewChildren(view, createStatusPanel({
      tone: 'danger',
      title: 'Repository unavailable',
      message: 'The current repository information could not load. Return to the namespace catalog and retry.',
      role: 'alert',
      live: 'assertive',
    }));
    appendViewChildren(view, createPlannedCapabilities());
    appendViewChildren(region, view);
    return;
  }

  if (state.loading === true) {
    appendViewChildren(view, createLoadingStatus(title));
  }

  const factsSection = createViewElement('section', {
    className: 'catalog-section catalog-section--repository repository-summary',
    attributes: { 'aria-labelledby': 'repository-context-title' },
  });
  appendViewChildren(factsSection, createSectionHeading({
    id: 'repository-context-title',
    title: 'Repository context',
    description: 'Only identity and path values present in the live representation are shown.',
  }));
  appendViewChildren(factsSection, createEntityMarker('repository'));

  const facts = createViewElement('dl', { className: 'repository-facts' });
  if (repository.name) {
    appendViewChildren(facts, createFact('Name', repository.name));
  }
  if (repository.canonicalPath ?? repository.canonicalRoute) {
    appendViewChildren(facts, createFact(
      'Canonical path',
      repository.canonicalPath ?? repository.canonicalRoute,
    ));
  }
  if (repository.kind ?? repository.repositoryKind) {
    appendViewChildren(facts, createFact(
      'Kind',
      repository.kind ?? repository.repositoryKind,
    ));
  }

  if ((facts.children?.length ?? 0) === 0) {
    appendViewChildren(factsSection, createStatusPanel({
      tone: 'empty',
      title: 'No repository details',
      message: 'The current representation contains no repository summary fields.',
    }));
  } else {
    appendViewChildren(factsSection, facts);
  }

  if (isVanillaRepository(repository)) {
    appendViewChildren(factsSection, createViewElement('p', {
      className: 'guard-note',
      text: 'This repository kind exposes only its currently advertised, supported navigation.',
    }));
  }

  const liveGrid = createViewElement('div', {
    className: 'live-content-grid live-content-grid--repository',
  });
  appendViewChildren(liveGrid, factsSection, createRepositoryNavigation(repository));
  appendViewChildren(view, repositoryCreateForm({ state, router }));
  appendViewChildren(view, liveGrid, createPlannedCapabilities());
  appendViewChildren(region, view);
}

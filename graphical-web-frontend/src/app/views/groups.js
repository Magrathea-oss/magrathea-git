import {
  advertisedHref,
  appendViewChildren,
  clearView,
  createEntityMarker,
  createLoadingStatus,
  createPageHeader,
  createPlannedCapabilities,
  createSectionHeading,
  createStatusPanel,
  createViewElement,
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './shell-components.js';

function hasOwn(object, key) {
  return Object.prototype.hasOwnProperty.call(object ?? {}, key);
}

function groupLabel(group) {
  return group?.route ?? group?.canonicalRoute ?? group?.slug ?? 'Unnamed group';
}

function repositoryLabel(repository) {
  return repository?.canonicalPath ?? repository?.canonicalRoute ?? repository?.name ?? 'Unnamed repository';
}

function isRootListing(state, representation) {
  return Array.isArray(representation.groups)
    || (!representation.slug && !representation.route && state.title === 'Groups');
}

function isTruncated(page) {
  return page?.truncated === true || page?.complete === false;
}

function trailWithCurrent(state, title, href) {
  const trail = Array.isArray(state.breadcrumbs) ? [...state.breadcrumbs] : [];
  const last = trail.at(-1);
  if (last?.title !== title || last?.href !== href) {
    trail.push({ title, href: href ?? '' });
  }
  return trail;
}

function createGroupItem({ group, kind, router, trail }) {
  const item = createViewElement('li', { className: 'entity-card entity-card--group' });
  const body = createViewElement('div', { className: 'entity-card-body' });
  const label = groupLabel(group);
  const href = advertisedHref(group);

  appendViewChildren(item, createEntityMarker('G'));
  if (href) {
    const link = createViewElement('a', {
      className: 'entity-title entity-title--link',
      text: label,
      attributes: {
        href,
        'data-hal-relation': 'self',
      },
    });
    if (typeof router?.goGroup === 'function') {
      link.addEventListener('click', (event) => {
        if (!isUnmodifiedPrimaryActivation(event)) {
          return;
        }
        event?.preventDefault?.();
        const destinationTrail = trail.at(-1)?.title === label
          ? trail
          : [...trail, { title: label, href }];
        void router.goGroup(href, label, destinationTrail);
      });
    }
    appendViewChildren(body, link);
  } else {
    appendViewChildren(body, createViewElement('span', {
      className: 'entity-title entity-title--inert',
      text: label,
    }));
  }
  appendViewChildren(body, createViewElement('span', {
    className: 'entity-meta',
    text: kind,
  }));
  appendViewChildren(item, body);
  return item;
}

function createRepositoryItem({ repository, router, trail }) {
  const item = createViewElement('li', { className: 'entity-card entity-card--repository' });
  const body = createViewElement('div', { className: 'entity-card-body' });
  const label = repositoryLabel(repository);
  const href = advertisedHref(repository);

  appendViewChildren(item, createEntityMarker('R'));
  if (href) {
    const link = createViewElement('a', {
      className: 'entity-title entity-title--link',
      text: label,
      attributes: {
        href,
        'data-hal-relation': 'self',
      },
    });
    if (typeof router?.goRepository === 'function') {
      link.addEventListener('click', (event) => {
        if (!isUnmodifiedPrimaryActivation(event)) {
          return;
        }
        event?.preventDefault?.();
        const destinationTrail = trail.at(-1)?.title === label
          ? trail
          : [...trail, { title: label, href }];
        void router.goRepository(repository, label, destinationTrail);
      });
    }
    appendViewChildren(body, link);
  } else {
    appendViewChildren(body, createViewElement('span', {
      className: 'entity-title entity-title--inert',
      text: label,
    }));
  }

  const metadata = repository?.kind ?? repository?.repositoryKind ?? 'Repository summary';
  appendViewChildren(body, createViewElement('span', {
    className: 'entity-meta',
    text: metadata,
  }));
  appendViewChildren(item, body);
  return item;
}

function createCollectionSection({ id, title, description, items, emptyPanel, renderItem }) {
  const section = createViewElement('section', {
    className: 'catalog-section',
    attributes: { 'aria-labelledby': id },
  });
  appendViewChildren(section, createSectionHeading({ id, title, description }));

  if (items.length === 0) {
    if (emptyPanel) {
      appendViewChildren(section, emptyPanel);
    }
    return section;
  }

  const list = createViewElement('ul', { className: 'entity-grid' });
  for (const item of items) {
    appendViewChildren(list, renderItem(item));
  }
  appendViewChildren(section, list);
  return section;
}

function repositoryCollection(state, representation) {
  if (Array.isArray(state.repositories?.repositories)) {
    return {
      items: state.repositories.repositories,
      page: state.repositories.page,
      unavailable: false,
    };
  }
  if (Array.isArray(representation.repositories)) {
    return {
      items: representation.repositories,
      page: representation.repositoriesPage,
      unavailable: false,
    };
  }
  if (hasOwn(state, 'repositories') && state.repositories == null) {
    return { items: [], page: null, unavailable: true };
  }
  return { items: [], page: null, unavailable: false };
}

function retryAction({ isHome, representation, state, router, pageTitle }) {
  if (isHome && typeof router?.goHome === 'function') {
    return () => { void router.goHome(); };
  }
  const href = advertisedHref(representation);
  if (href && typeof router?.goGroup === 'function') {
    return () => { void router.goGroup(href, pageTitle, state.breadcrumbs ?? []); };
  }
  if (typeof router?.goHome === 'function') {
    return () => { void router.goHome(); };
  }
  return null;
}

export function renderGroupsView({ state, region, router }) {
  clearView(region);

  const representation = state.representation ?? {};
  const isHome = isRootListing(state, representation);
  const pageTitle = isHome
    ? (state.title ?? 'Groups')
    : (state.title ?? representation.route ?? representation.slug ?? 'Group');
  const currentHref = advertisedHref(representation);
  const nextTrail = trailWithCurrent(state, pageTitle, currentHref);
  const view = createViewElement('div', { className: 'view-stack' });

  setViewAttribute(region, 'aria-busy', state.loading === true ? 'true' : 'false');
  appendViewChildren(view, createPageHeader({
    eyebrow: isHome ? 'Namespace catalog' : 'Current group',
    title: pageTitle,
    description: isHome
      ? 'Live root groups advertised by the current namespace catalog.'
      : 'Immediate groups and repositories from the current representation, loaded one level at a time.',
  }));

  if (state.offline === true) {
    const onRetry = retryAction({ isHome, representation, state, router, pageTitle });
    appendViewChildren(view, createStatusPanel({
      tone: 'danger',
      title: 'Live catalog unavailable',
      message: 'The current namespace data could not load. No sample catalog is shown; retry when the service is available.',
      role: 'alert',
      live: 'assertive',
      actionLabel: onRetry ? 'Retry live data' : null,
      onAction: onRetry,
    }));
    appendViewChildren(view, createPlannedCapabilities());
    appendViewChildren(region, view);
    return;
  }

  if (state.loading === true) {
    appendViewChildren(view, createLoadingStatus(pageTitle));
  }

  if (isHome) {
    const groups = Array.isArray(representation.groups) ? representation.groups : [];
    const emptyPanel = state.loading === true ? null : createStatusPanel({
      tone: 'empty',
      title: 'No live groups',
      message: 'The current root collection contains no live groups. New items will appear here when the API advertises them.',
    });
    appendViewChildren(view, createCollectionSection({
      id: 'root-groups-title',
      title: 'Root groups',
      description: 'Choose an advertised group link to inspect its immediate contents.',
      items: groups,
      emptyPanel,
      renderItem: (group) => createGroupItem({
        group,
        kind: 'Root group',
        router,
        trail: nextTrail,
      }),
    }));

    if (isTruncated(representation.page)) {
      appendViewChildren(view, createStatusPanel({
        tone: 'notice',
        title: 'Bounded page truncated',
        message: 'Additional live groups remain beyond this bounded page.',
      }));
    }
  } else {
    const children = Array.isArray(representation.children) ? representation.children : [];
    const childEmpty = state.loading === true ? null : createStatusPanel({
      tone: 'empty',
      title: 'No immediate child groups',
      message: 'The current live group representation contains no immediate child groups.',
    });
    appendViewChildren(view, createCollectionSection({
      id: 'child-groups-title',
      title: 'Immediate child groups',
      description: 'Only this group’s direct children are shown; deeper groups load after following an advertised link.',
      items: children,
      emptyPanel: childEmpty,
      renderItem: (group) => createGroupItem({
        group,
        kind: 'Immediate child group',
        router,
        trail: nextTrail,
      }),
    }));

    const repositories = repositoryCollection(state, representation);
    let repositoryEmpty = null;
    if (repositories.unavailable) {
      repositoryEmpty = createStatusPanel({
        tone: 'danger',
        title: 'Repository summaries unavailable',
        message: 'The group loaded, but its current repository collection could not be retrieved.',
      });
    } else if (state.loading !== true) {
      repositoryEmpty = createStatusPanel({
        tone: 'empty',
        title: 'No repository summaries',
        message: 'The current live group contains no immediate repository summaries.',
      });
    }
    appendViewChildren(view, createCollectionSection({
      id: 'repositories-title',
      title: 'Repositories',
      description: 'Repository summaries remain inert unless the current representation advertises a navigation link.',
      items: repositories.items,
      emptyPanel: repositoryEmpty,
      renderItem: (repository) => createRepositoryItem({ repository, router, trail: nextTrail }),
    }));

    if (isTruncated(representation.page)) {
      appendViewChildren(view, createStatusPanel({
        tone: 'notice',
        title: 'Child-group page truncated',
        message: 'Additional live child groups remain beyond this bounded page.',
      }));
    }
    if (isTruncated(repositories.page)) {
      appendViewChildren(view, createStatusPanel({
        tone: 'notice',
        title: 'Repository page truncated',
        message: 'Additional live repositories remain beyond this bounded page.',
      }));
    }
  }

  appendViewChildren(view, createPlannedCapabilities());
  appendViewChildren(region, view);
}

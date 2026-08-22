import {
  advertisedHref,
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
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './shell-components.js';
import { format } from '../route-codec.js';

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

function canonicalRouteHref(descriptor) {
  try {
    return format(descriptor);
  } catch {
    return null;
  }
}

function groupRouteHref(group) {
  return canonicalRouteHref({ kind: 'group', groupId: group?.groupId });
}

function repositoryRouteHref(repository) {
  return canonicalRouteHref({
    kind: 'repository-code',
    repositoryId: repository?.repositoryId,
  });
}

// trailWithCurrent retains canonical browser hrefs while keeping the exact HAL
// resource href separately for application fetches.
function trailWithCurrent(state, title, href, resourceHref, representation) {
  const trail = Array.isArray(state.breadcrumbs) ? [...state.breadcrumbs] : [];
  const last = trail.at(-1);
  if (last?.title !== title || last?.href !== href) {
    trail.push({
      title,
      href: href ?? '',
      resourceHref,
      kind: 'group',
      representation,
    });
  }
  return trail;
}

function createDisclosure() {
  return createViewElement('span', {
    className: 'entity-disclosure',
    attributes: { 'aria-hidden': 'true' },
  });
}

function createEntityCard({
  type,
  label,
  metadata,
  href,
  resourceHref,
  inertMessage,
  onActivate,
}) {
  const item = createViewElement('li', { className: 'entity-list-item' });
  // A card is interactive only when it carries an href AND a working activation
  // handler. An href without a handler would be a dead click that LOOKS like a
  // link, so such a card renders as a truthful inert element instead (AC-LINK-1).
  const interactive = Boolean(href) && typeof onActivate === 'function';
  const card = createViewElement(interactive ? 'a' : 'div', {
    className: `entity-card entity-card--${type}${interactive ? ' entity-card--linked' : ' entity-card--inert'}`,
    attributes: interactive
      ? {
        href,
        'data-hal-relation': 'self',
        'data-hal-href': resourceHref,
      }
      : undefined,
  });
  const body = createViewElement('span', { className: 'entity-card-body' });

  appendViewChildren(
    body,
    createViewElement('span', { className: 'entity-meta', text: metadata }),
    createViewElement('span', {
      className: `entity-title${interactive ? ' entity-title--link' : ' entity-title--inert'}`,
      text: label,
    }),
  );
  appendViewChildren(card, createEntityMarker(type), body);

  if (interactive) {
    appendViewChildren(card, createDisclosure());
    card.addEventListener('click', onActivate);
  } else {
    appendViewChildren(card, createViewElement('span', {
      className: 'entity-state',
      text: inertMessage,
    }));
  }

  appendViewChildren(item, card);
  return item;
}

function createGroupItem({ group, kind, router, trail }) {
  const label = groupLabel(group);
  const resourceHref = advertisedHref(group);
  const href = groupRouteHref(group);
  return createEntityCard({
    type: 'group',
    label,
    metadata: kind,
    href,
    resourceHref,
    inertMessage: 'No canonical destination advertised',
    onActivate: resourceHref != null && typeof router?.goGroup === 'function'
      ? (event) => {
        if (!isUnmodifiedPrimaryActivation(event)) {
          return;
        }
        event?.preventDefault?.();
        const destinationTrail = trail.at(-1)?.title === label
          ? trail
          : [...trail, {
            title: label,
            href,
            resourceHref,
            kind: 'group',
            representation: group,
          }];
        void router.goGroup(group, label, destinationTrail);
      }
      : null,
  });
}

function createRepositoryItem({ repository, router, trail }) {
  const label = repositoryLabel(repository);
  const resourceHref = advertisedHref(repository);
  const href = repositoryRouteHref(repository);
  const kind = repository?.kind ?? repository?.repositoryKind;
  const metadata = kind ? `${kind} repository` : 'Repository summary';

  return createEntityCard({
    type: 'repository',
    label,
    metadata,
    href,
    resourceHref,
    inertMessage: 'Summary only',
    onActivate: resourceHref != null && typeof router?.goRepository === 'function'
      ? (event) => {
        if (!isUnmodifiedPrimaryActivation(event)) {
          return;
        }
        event?.preventDefault?.();
        const destinationTrail = trail.at(-1)?.title === label
          ? trail
          : [...trail, {
            title: label,
            href,
            resourceHref,
            kind: 'repository',
            representation: repository,
          }];
        void router.goRepository(repository, label, destinationTrail);
      }
      : null,
  });
}

function createCollectionSection({
  id,
  title,
  description,
  items,
  emptyPanel,
  renderItem,
  variant,
}) {
  const section = createViewElement('section', {
    className: `catalog-section catalog-section--${variant}`,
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

// contextualizeCreateForm — retain the shared, fully functional form while
// presenting its submit action as secondary to the live collection. The native
// details disclosure below supplies keyboard and disclosure semantics without
// adding an unsupported control or changing the advertised create affordance.
function contextualizeCreateForm(form) {
  setViewAttribute(form, 'data-contextual-action', 'create');
  const submit = form?.children?.[form.children.length - 1];
  if (submit != null) {
    submit.className = String(submit.className ?? '')
      .replace(/\bbutton--primary\b/g, 'button--secondary')
      .replace(/\s+/g, ' ')
      .trim();
    setViewAttribute(submit, 'data-action-priority', 'secondary');
  }
  return form;
}

// createFormsSection — create forms backed ONLY by an advertised create-*
// affordance from router state `create.*`. Collections remain the primary page
// content; available create actions stay rendered and functional inside one
// collapsed, context-bound disclosure. No form renders without an advertised
// affordance, and no route is synthesized.
function createFormsSection({ state, representation, router }) {
  const rootAffordance = state?.create?.rootGroup;
  const subgroupAffordance = state?.create?.subgroup;
  const repositoryAffordance = state?.create?.repository;
  const groupHref = advertisedHref(representation);

  const forms = [];
  if (typeof rootAffordance === 'string' && rootAffordance.trim()) {
    forms.push(createEntityForm({
      affordance: rootAffordance,
      headingLabel: 'Create root group',
      fieldLabel: 'Root group slug',
      fieldName: 'slug',
      placeholder: 'new-group-slug',
      onSubmit: typeof router?.createRootGroup === 'function'
        ? (slug) => { void router.createRootGroup(slug); }
        : null,
    }));
  }
  if (typeof subgroupAffordance === 'string' && subgroupAffordance.trim() && groupHref != null) {
    forms.push(createEntityForm({
      affordance: subgroupAffordance,
      headingLabel: 'Create subgroup',
      fieldLabel: 'Subgroup slug',
      fieldName: 'slug',
      placeholder: 'child-group-slug',
      onSubmit: typeof router?.createSubgroup === 'function'
        ? (slug) => { void router.createSubgroup(groupHref, slug); }
        : null,
    }));
  }
  if (typeof repositoryAffordance === 'string' && repositoryAffordance.trim() && groupHref != null) {
    forms.push(createEntityForm({
      affordance: repositoryAffordance,
      headingLabel: 'Create repository',
      fieldLabel: 'Repository name',
      fieldName: 'name',
      placeholder: 'repository-name',
      onSubmit: typeof router?.createRepository === 'function'
        ? (name) => { void router.createRepository(repositoryAffordance, name); }
        : null,
    }));
  }

  if (forms.length === 0) {
    return null;
  }

  const section = createViewElement('section', {
    className: 'catalog-section catalog-section--create',
    attributes: { 'aria-labelledby': 'create-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'create-title',
    title: 'Create',
    description: 'Forms appear only when the current representation advertises a create-* affordance.',
  }));
  const disclosure = createViewElement('details', {
    className: 'contextual-actions contextual-actions--create',
    attributes: {
      'data-contextual-action': 'create',
      'aria-label': 'Create in this collection',
    },
  });
  appendViewChildren(disclosure, createViewElement('summary', {
    className: 'contextual-actions-summary',
    text: 'Create in this collection',
  }));
  const grid = createViewElement('div', { className: 'create-form-grid' });
  appendViewChildren(grid, ...forms.map(contextualizeCreateForm));
  appendViewChildren(disclosure, grid);
  appendViewChildren(section, disclosure);
  return section;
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
  const currentResourceHref = advertisedHref(representation);
  const currentRouteHref = isHome ? '#/groups' : groupRouteHref(representation);
  const nextTrail = isHome
    ? (Array.isArray(state.breadcrumbs) && state.breadcrumbs.length > 0
      ? [...state.breadcrumbs]
      : [{ title: 'Groups', href: '#/groups', resourceHref: '/api/groups', kind: 'groups' }])
    : trailWithCurrent(
      state,
      pageTitle,
      currentRouteHref,
      currentResourceHref,
      representation,
    );
  const view = createViewElement('div', {
    className: `view-stack ${isHome ? 'view-stack--root' : 'view-stack--group'}`,
  });

  setViewAttribute(region, 'aria-busy', state.loading === true ? 'true' : 'false');
  appendViewChildren(view, createPageHeader({
    eyebrow: isHome ? 'Live namespace directory' : 'Current group',
    title: pageTitle,
    description: isHome
      ? 'Root groups advertised by the current namespace response.'
      : 'Immediate groups and repository summaries, loaded one level at a time.',
  }));

  if (state.navigationError) {
    appendViewChildren(view, createStatusPanel({
      tone: 'notice',
      title: 'Browser location restored',
      message: state.navigationError,
      role: 'status',
      live: 'polite',
    }));
  }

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

  if (state.contextError) {
    appendViewChildren(view, createStatusPanel({
      tone: 'danger',
      title: 'Namespace context incomplete',
      message: state.contextError,
      role: 'alert',
      live: 'assertive',
    }));
  }

  if (isHome) {
    const groups = Array.isArray(representation.groups) ? representation.groups : [];
    const emptyPanel = state.loading === true ? null : createStatusPanel({
      tone: 'empty',
      title: 'No live groups',
      message: 'The current root collection contains no live groups. New items will appear when the API advertises them.',
    });
    appendViewChildren(view, createCollectionSection({
      id: 'root-groups-title',
      title: 'Root groups',
      description: 'Follow an advertised group to inspect its immediate contents.',
      items: groups,
      emptyPanel,
      variant: 'groups',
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
    const childrenSection = createCollectionSection({
      id: 'child-groups-title',
      title: 'Immediate child groups',
      description: 'Direct children only; deeper groups load from their advertised links.',
      items: children,
      emptyPanel: childEmpty,
      variant: 'groups',
      renderItem: (group) => createGroupItem({
        group,
        kind: 'Immediate child group',
        router,
        trail: nextTrail,
      }),
    });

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
    const repositoriesSection = createCollectionSection({
      id: 'repositories-title',
      title: 'Repositories',
      description: 'Current summaries; only advertised destinations are interactive.',
      items: repositories.items,
      emptyPanel: repositoryEmpty,
      variant: 'repositories',
      renderItem: (repository) => createRepositoryItem({ repository, router, trail: nextTrail }),
    });

    const liveGrid = createViewElement('div', { className: 'live-content-grid' });
    appendViewChildren(liveGrid, childrenSection, repositoriesSection);
    appendViewChildren(view, liveGrid);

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

  appendViewChildren(view, createFormsSection({ state, representation, router }));
  appendViewChildren(view, createPlannedCapabilities());
  appendViewChildren(region, view);
}

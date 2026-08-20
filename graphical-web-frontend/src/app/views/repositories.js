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
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './shell-components.js';

const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';

const NAVIGATION_RELATIONS = new Map([
  ['self', 'Repository representation'],
  ['urn:magrathea-git:rel:repositories-navigation', 'Repository collection'],
  [CODE_TREE_REL, 'Code (file tree)'],
  [COMMITS_REL, 'Commits'],
  [PULL_REQUESTS_REL, 'Pull requests'],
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

// repositoryNavigationAction — the router action a supported advertised relation
// maps to, or null when no working activation exists in this shell. Every
// advertised navigation item either becomes a genuine working link or renders
// as truthful inert text; no item may LOOK like a link yet dead-click (AC-LINK-1).
function repositoryNavigationAction(relation, repository, { state, router }) {
  switch (relation) {
    case CODE_TREE_REL:
      return typeof router?.goCode === 'function'
        ? () => { void router.goCode(); }
        : null;
    case COMMITS_REL:
      return typeof router?.goCommits === 'function'
        ? () => { void router.goCommits(); }
        : null;
    case PULL_REQUESTS_REL:
      return typeof router?.goPullRequests === 'function'
        ? () => { void router.goPullRequests(); }
        : null;
    case 'self':
      // The repository representation is the current page; clicking reloads it
      // through the router so the advertised self link is a working route.
      return typeof router?.goRepository === 'function'
        ? () => { void router.goRepository(repository, null, state?.breadcrumbs ?? []); }
        : null;
    case 'urn:magrathea-git:rel:repositories-navigation':
      if (typeof router?.goGroup === 'function'
        && typeof state?.groupHref === 'string'
        && state.groupHref.trim()) {
        const trail = Array.isArray(state?.breadcrumbs)
          ? state.breadcrumbs.slice(0, -1)
          : [];
        return () => { void router.goGroup(state.groupHref, null, trail); };
      }
      return null;
    default:
      return null;
  }
}

function createRepositoryNavigation({ repository, state, router }) {
  const section = createViewElement('section', {
    className: 'catalog-section catalog-section--navigation',
    attributes: { 'aria-labelledby': 'repository-navigation-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-navigation-title',
    title: 'Advertised navigation',
    description: 'Current supported relations only; every item is a working route or a truthful inert state.',
  }));

  const links = Object.entries(repository?._links ?? {})
    .filter(([relation]) => NAVIGATION_RELATIONS.has(relation))
    .map(([relation, link]) => ({
      relation,
      href: linkHref(link),
      label: NAVIGATION_RELATIONS.get(relation),
      action: repositoryNavigationAction(relation, repository, { state, router }),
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
  for (const { relation, href, label, action } of links) {
    const item = createViewElement('li');
    if (typeof action === 'function') {
      const link = createViewElement('a', {
        className: 'advertised-link',
        text: label,
        attributes: { href, 'data-hal-relation': relation },
      });
      link.addEventListener('click', (event) => {
        if (!isUnmodifiedPrimaryActivation(event)) {
          return;
        }
        event?.preventDefault?.();
        action();
      });
      appendViewChildren(item, link);
    } else {
      // Truthful inert state: a non-link element, never a dead click that LOOKS
      // like a link (AC-LINK-1). The current self representation is marked as the
      // current location; other unsupported relations are marked disabled.
      appendViewChildren(item, createViewElement('span', {
        className: 'advertised-link-inert',
        text: label,
        attributes: relation === 'self'
          ? { 'aria-current': 'page' }
          : { 'aria-disabled': 'true' },
      }));
    }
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

// Repository code-view (REQ-WEB-001): the repository page presents GitHub-familiar
// Code / Commits / Pull requests sections. Each section is interactive only when the
// current repository representation advertises its code-view affordance; a missing
// affordance renders inert so no route is ever constructed where a link is absent.

// treeEntryHref — the advertised code-tree href with the documented path query for a
// one-level directory browse; returns null when no code-tree affordance is advertised.
function treeEntryHref(treeHref, path) {
  if (typeof treeHref !== 'string' || !treeHref.trim()) {
    return null;
  }
  const queryStart = treeHref.indexOf('?');
  const base = queryStart === -1 ? treeHref : treeHref.slice(0, queryStart);
  const existing = queryStart === -1 ? '' : treeHref.slice(queryStart + 1);
  const parts = existing ? [existing] : [];
  if (typeof path === 'string' && path.trim()) {
    parts.push(`path=${encodeURIComponent(path)}`);
  }
  return parts.length === 0 ? base : `${base}?${parts.join('&')}`;
}

function decodeBase64(content) {
  if (typeof content !== 'string' || content.trim() === '') {
    return '';
  }
  try {
    if (typeof atob === 'function' && typeof TextDecoder !== 'undefined') {
      const binary = atob(content);
      const bytes = Uint8Array.from(binary, (ch) => ch.charCodeAt(0));
      return new TextDecoder('utf-8').decode(bytes);
    }
  } catch {
    // fall through to the raw base64 payload
  }
  return content;
}

function createRepositoryTab({ label, rel, href, active, onActivate }) {
  const item = createViewElement('li', { className: 'repository-tab-item' });
  const className = `repository-tab${active ? ' repository-tab--active' : ''}`;
  if (href && typeof onActivate === 'function') {
    const link = createViewElement('a', {
      className,
      text: label,
      attributes: {
        href,
        'data-hal-relation': rel,
        ...(active ? { 'aria-current': 'page' } : {}),
      },
    });
    link.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) {
        return;
      }
      event?.preventDefault?.();
      onActivate();
    });
    appendViewChildren(item, link);
  } else {
    appendViewChildren(item, createViewElement('span', {
      className: `${className} repository-tab--inert`,
      text: label,
      attributes: active ? { 'aria-current': 'page' } : undefined,
    }));
  }
  return item;
}

function createCodeSection({ state, router }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--code',
    attributes: { 'aria-labelledby': 'repository-code-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-code-title',
    title: 'Code',
    description: 'Repository file browser; directories and files open one level at a time through the advertised code-view surface.',
  }));

  const tree = state?.tree ?? { representation: null, offline: false, loading: false };
  if (tree.loading === true) {
    appendViewChildren(section, createLoadingStatus('Code'));
  }
  if (tree.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Code unavailable',
      message: 'The file tree could not be loaded. Return to the repository page and retry.',
      role: 'alert',
      live: 'assertive',
    }));
  }

  const representation = tree.representation;
  if (representation != null) {
    const pathLabel = representation.treePath ?? '';
    appendViewChildren(section, createViewElement('p', {
      className: 'file-browser-path',
      text: pathLabel ? `Browsing ${pathLabel}` : 'Repository root',
    }));

    const entries = Array.isArray(representation.entries) ? representation.entries : [];
    if (entries.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'Empty directory',
        message: 'The current tree level contains no entries.',
      }));
    } else {
      const list = createViewElement('ul', { className: 'file-browser-list' });
      for (const entry of entries) {
        const item = createViewElement('li', { className: 'file-browser-item' });
        const path = entry?.path ?? '';
        const kind = entry?.kind ?? '';
        const isDirectory = kind === 'DIRECTORY' || kind === 'TREE';
        const marker = createViewElement('span', {
          className: `file-kind file-kind--${isDirectory ? 'dir' : 'file'}`,
          attributes: { 'aria-hidden': 'true' },
        });

        if (isDirectory) {
          const href = treeEntryHref(state?.code?.tree, path);
          if (href && typeof router?.openDirectory === 'function') {
            const link = createViewElement('a', {
              className: 'file-browser-entry file-browser-entry--directory',
              text: path,
              attributes: { href, 'data-hal-relation': CODE_TREE_REL },
            });
            link.addEventListener('click', (event) => {
              if (!isUnmodifiedPrimaryActivation(event)) {
                return;
              }
              event?.preventDefault?.();
              void router.openDirectory(path);
            });
            appendViewChildren(item, marker, link);
          } else {
            appendViewChildren(item, marker, createViewElement('span', {
              className: 'file-browser-entry file-browser-entry--inert',
              text: path,
            }));
          }
        } else {
          // A file entry is interactive only when the blob surface has a working
          // identity (stable repository id + captured commit id). Without both,
          // openFile would always fail, so the entry renders as a truthful inert
          // span instead of a clickable-looking dead control (AC-LINK-1).
          const repositoryId = state?.representation?.repositoryId;
          const commitId = state?.tree?.representation?.commitId;
          const hasFileIdentity = typeof repositoryId === 'string' && repositoryId.trim() !== ''
            && typeof commitId === 'string' && commitId.trim() !== '';
          if (typeof router?.openFile === 'function' && hasFileIdentity) {
            const button = createViewElement('button', {
              className: 'file-browser-entry',
              text: path,
              attributes: { type: 'button', 'data-hal-relation': 'urn:magrathea-git:rel:file' },
            });
            button.addEventListener('click', () => void router.openFile(path));
            appendViewChildren(item, marker, button);
          } else {
            appendViewChildren(item, marker, createViewElement('span', {
              className: 'file-browser-entry file-browser-entry--inert',
              text: path,
            }));
          }
        }
        appendViewChildren(list, item);
      }
      appendViewChildren(section, list);
    }
  } else if (!tree.loading && !tree.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No code tree',
      message: 'The current representation advertises no code-tree surface to browse.',
    }));
  }

  const blob = state?.blob;
  if (blob?.loading === true) {
    appendViewChildren(section, createLoadingStatus('File'));
  } else if (blob?.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'File unavailable',
      message: 'The requested file could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  } else if (blob?.representation != null) {
    const file = blob.representation;
    appendViewChildren(section, createViewElement('h3', {
      className: 'file-blob-heading',
      text: file.path ?? 'File',
    }));
    appendViewChildren(section, createViewElement('pre', {
      className: 'file-blob',
      text: decodeBase64(file.content ?? ''),
    }));
  }

  return section;
}

function createCommitsSection({ state }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--commits',
    attributes: { 'aria-labelledby': 'repository-commits-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-commits-title',
    title: 'Commits',
    description: 'Bounded commit history from the live repository representation; only values present in the response are shown.',
  }));

  const commits = state?.commits ?? { representation: null, offline: false, loading: false };
  if (commits.loading === true) {
    appendViewChildren(section, createLoadingStatus('Commits'));
  }
  if (commits.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Commits unavailable',
      message: 'The commit history could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  }

  const representation = commits.representation;
  if (representation != null) {
    const list = Array.isArray(representation.commits) ? representation.commits : [];
    if (list.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'No commits',
        message: 'The current branch history contains no commit records.',
      }));
    } else {
      const commitList = createViewElement('ul', { className: 'commit-list' });
      for (const commit of list) {
        const item = createViewElement('li', { className: 'commit-item' });
        const objectId = commit?.objectId ?? '';
        const parents = Array.isArray(commit?.parents) ? commit.parents : [];
        appendViewChildren(item, createViewElement('code', {
          className: 'commit-object-id',
          text: objectId ? objectId.slice(0, 12) : '—',
        }));
        appendViewChildren(item, createViewElement('span', {
          className: 'commit-parents',
          text: parents.length === 0 ? 'root commit' : `${parents.length} parent(s)`,
        }));
        appendViewChildren(commitList, item);
      }
      appendViewChildren(section, commitList);
    }
    if (representation.page?.truncated === true) {
      appendViewChildren(section, createStatusPanel({
        tone: 'notice',
        title: 'Commit history truncated',
        message: 'Additional commits remain beyond this bounded page.',
      }));
    }
  } else if (!commits.loading && !commits.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No commit history',
      message: 'The current representation advertises no commits affordance to load.',
    }));
  }

  return section;
}

function createPullRequestsSection({ state, router }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--pull-requests',
    attributes: { 'aria-labelledby': 'repository-pull-requests-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-pull-requests-title',
    title: 'Pull requests',
    description: 'Open pull requests from the live repository representation; only values present in the response are shown.',
  }));

  const pullRequests = state?.pullRequests ?? {
    representation: null,
    offline: false,
    loading: false,
  };
  if (pullRequests.loading === true) {
    appendViewChildren(section, createLoadingStatus('Pull requests'));
  }
  if (pullRequests.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Pull requests unavailable',
      message: 'The open pull-request listing could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  }

  const listing = pullRequests.representation;
  if (listing != null) {
    const list = Array.isArray(listing.pullRequests) ? listing.pullRequests : [];
    if (list.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'No open pull requests',
        message: 'The current repository has no open pull requests.',
      }));
    } else {
      const prList = createViewElement('ul', { className: 'pull-request-list' });
      for (const id of list) {
        const item = createViewElement('li', { className: 'pull-request-item' });
        const label = `PR ${id}`;
        if (typeof router?.openPullRequest === 'function') {
          const button = createViewElement('button', {
            className: 'pull-request-entry',
            text: label,
            attributes: { type: 'button', 'data-pull-request-id': String(id) },
          });
          button.addEventListener('click', () => void router.openPullRequest(String(id)));
          appendViewChildren(item, button);
        } else {
          appendViewChildren(item, createViewElement('span', {
            className: 'pull-request-entry pull-request-entry--inert',
            text: label,
          }));
        }
        appendViewChildren(prList, item);
      }
      appendViewChildren(section, prList);
    }
    if (listing.page?.truncated === true) {
      appendViewChildren(section, createStatusPanel({
        tone: 'notice',
        title: 'Pull requests truncated',
        message: 'Additional open pull requests remain beyond this bounded page.',
      }));
    }
  } else if (!pullRequests.loading && !pullRequests.offline) {
    appendViewChildren(section, createStatusPanel({
      tone: 'empty',
      title: 'No pull-request listing',
      message: 'The current representation advertises no pull-requests affordance to load.',
    }));
  }

  // PR detail — identifies the repository canonical path + PR number and renders
  // only values present in the live detail response (REQ-WEB-002).
  const detail = state?.pullRequestDetail;
  if (detail?.loading === true) {
    appendViewChildren(section, createLoadingStatus('Pull request'));
  } else if (detail?.offline === true) {
    appendViewChildren(section, createStatusPanel({
      tone: 'danger',
      title: 'Pull request unavailable',
      message: 'The requested pull request could not be loaded.',
      role: 'alert',
      live: 'assertive',
    }));
  } else if (detail?.representation != null) {
    const pr = detail.representation;
    const repository = state?.representation ?? {};
    const canonicalPath = repository.canonicalPath ?? repository.canonicalRoute ?? '';
    const prLabel = `PR ${pr.pullRequestId ?? ''}`;
    appendViewChildren(section, createViewElement('h3', {
      className: 'pull-request-detail-heading',
      text: prLabel,
    }));
    if (pr.title) {
      appendViewChildren(section, createViewElement('p', {
        className: 'pull-request-title',
        text: pr.title,
      }));
    }
    appendViewChildren(section, createViewElement('p', {
      className: 'pull-request-context',
      text: canonicalPath
        ? `${canonicalPath} · ${prLabel}`
        : prLabel,
    }));
    if (pr.status) {
      appendViewChildren(section, createViewElement('p', {
        className: 'pull-request-status',
        text: `Status: ${pr.status}`,
      }));
    }
  }

  return section;
}

// createRepositoryPage — the GitHub-familiar repository page: Code / Commits / Pull
// requests sections presented as advertised navigation affordances, with the active
// section rendered below the tab list. A section is interactive only when its
// affordance is advertised; otherwise it stays inert/empty (no route is constructed
// where a link is absent).
function createRepositoryPage({ state, router }) {
  const section = createViewElement('section', {
    className: 'repository-page',
    attributes: { 'aria-labelledby': 'repository-page-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-page-title',
    title: 'Repository collaboration',
    description: 'Familiar collaboration sections are shown only when the current representation advertises their code-view affordance.',
  }));

  const code = state?.code ?? { tree: null, commits: null, pullRequests: null };
  const activeSection = state?.section ?? 'code';

  // Forge-familiar tab chrome: the repository sections are grouped in a semantic
  // nav landmark with an accessible name; the active section carries aria-current.
  const tabNav = createViewElement('nav', {
    className: 'repository-tab-nav',
    attributes: { 'aria-label': 'Repository sections' },
  });
  const tabs = createViewElement('ul', { className: 'repository-tabs' });
  appendViewChildren(
    tabs,
    createRepositoryTab({
      label: 'Code',
      rel: CODE_TREE_REL,
      href: code.tree,
      active: activeSection === 'code',
      onActivate: typeof router?.goCode === 'function' ? () => void router.goCode() : null,
    }),
    createRepositoryTab({
      label: 'Commits',
      rel: COMMITS_REL,
      href: code.commits,
      active: activeSection === 'commits',
      onActivate: typeof router?.goCommits === 'function' ? () => void router.goCommits() : null,
    }),
    createRepositoryTab({
      label: 'Pull requests',
      rel: PULL_REQUESTS_REL,
      href: code.pullRequests,
      active: activeSection === 'pull-requests',
      onActivate: typeof router?.goPullRequests === 'function' ? () => void router.goPullRequests() : null,
    }),
  );
  appendViewChildren(tabNav, tabs);
  appendViewChildren(section, tabNav);

  if (activeSection === 'commits') {
    appendViewChildren(section, createCommitsSection({ state }));
  } else if (activeSection === 'pull-requests') {
    appendViewChildren(section, createPullRequestsSection({ state, router }));
  } else {
    appendViewChildren(section, createCodeSection({ state, router }));
  }

  return section;
}

export function renderRepositoriesView({ state, region, router = {} }) {
  clearView(region);

  const repository = state.representation ?? {};
  const title = repositoryTitle(state, repository);
  const view = createViewElement('div', { className: 'view-stack view-stack--repository' });
  setViewAttribute(region, 'aria-busy', state.loading === true ? 'true' : 'false');

  appendViewChildren(view, createPageHeader({
    eyebrow: 'Live repository page',
    title,
    description: 'Repository identity supplied by the current namespace response; code, commits, and pull-request sections are advertised affordances.',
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

  const liveGrid = createViewElement('div', {
    className: 'live-content-grid live-content-grid--repository',
  });
  appendViewChildren(liveGrid, factsSection, createRepositoryNavigation({ repository, state, router }));
  appendViewChildren(view, liveGrid, createRepositoryPage({ state, router }));
  appendViewChildren(view, repositoryCreateForm({ state, router }));
  appendViewChildren(view, createPlannedCapabilities());
  appendViewChildren(region, view);
}

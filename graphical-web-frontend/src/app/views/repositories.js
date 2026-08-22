import {
  appendViewChildren,
  clearView,
  createEntityForm,
  createLoadingStatus,
  createPlannedCapabilities,
  createSectionHeading,
  createStatusPanel,
  createViewElement,
  isUnmodifiedPrimaryActivation,
  setViewAttribute,
} from './shell-components.js';
import {
  createRepositoryCodeOverview,
  decodeBase64Utf8,
} from '../repository-code-overview.js';

const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';
const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';

function repositoryTitle(state, repository) {
  return repository.canonicalPath
    ?? repository.canonicalRoute
    ?? state.title
    ?? repository.name
    ?? 'Repository';
}

function linkHref(link) {
  const candidate = Array.isArray(link) ? link[0] : link;
  return typeof candidate?.href === 'string' && candidate.href.trim()
    ? candidate.href
    : null;
}

function treeCommitId(tree) {
  const candidate = tree?.commitId ?? tree?.capturedTip;
  return typeof candidate === 'string' && candidate.trim() ? candidate : null;
}

function repositoryNavigationAction(relation, repository, { state, router }) {
  switch (relation) {
    case 'self':
      return typeof router?.goRepository === 'function'
        ? () => { void router.goRepository(repository, null, state?.breadcrumbs ?? []); }
        : null;
    case REPOSITORIES_NAVIGATION_REL:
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

function createContextualRepositoryLink({ relation, label, repository, state, router }) {
  const stateHref = relation === REPOSITORIES_NAVIGATION_REL
    ? state?.repositoriesNavigation?.href
    : null;
  const href = linkHref(repository?._links?.[relation])
    ?? (typeof stateHref === 'string' && stateHref.trim() ? stateHref : null);
  if (href == null) return null;
  const action = repositoryNavigationAction(relation, repository, { state, router });
  if (typeof action !== 'function') {
    return createViewElement('span', {
      className: 'advertised-link-inert repository-context-action',
      text: label,
      attributes: relation === 'self'
        ? { 'aria-current': 'page' }
        : { 'aria-disabled': 'true' },
    });
  }

  const link = createViewElement('a', {
    className: 'advertised-link repository-context-action',
    text: label,
    attributes: { href, 'data-hal-relation': relation },
  });
  link.addEventListener('click', (event) => {
    if (!isUnmodifiedPrimaryActivation(event)) return;
    event?.preventDefault?.();
    action();
  });
  return link;
}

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

function createRepositoryCreateDisclosure({ state, router }) {
  const affordance = state?.create?.repository;
  const groupHref = state?.groupHref;
  if (typeof affordance !== 'string' || !affordance.trim()
    || typeof groupHref !== 'string' || !groupHref.trim()
    || typeof router?.createRepository !== 'function') {
    return null;
  }

  const disclosure = createViewElement('details', {
    className: 'contextual-actions contextual-actions--repository-create',
    attributes: {
      'data-contextual-action': 'create-repository',
      'aria-label': 'Repository creation action',
    },
  });
  appendViewChildren(disclosure, createViewElement('summary', {
    className: 'contextual-actions-summary',
    text: 'Create another repository',
  }));
  appendViewChildren(disclosure, contextualizeCreateForm(createEntityForm({
    affordance,
    headingLabel: 'Create repository',
    fieldLabel: 'Repository name',
    fieldName: 'name',
    placeholder: 'repository-name',
    onSubmit: (name) => { void router.createRepository(affordance, name); },
  })));
  return disclosure;
}

function overviewFromState(state) {
  const input = {
    tree: state?.rootTree?.representation ?? state?.tree?.representation,
    commits: state?.commits?.representation,
  };
  const description = state?.projectDescription;
  if (description?.offline === true) {
    input.descriptionUnavailable = true;
  } else if (description != null
    && Object.prototype.hasOwnProperty.call(description, 'representation')
    && description.representation !== undefined) {
    input.descriptionFile = description.representation;
  }
  return createRepositoryCodeOverview(input);
}

function createRepositoryContextToolbar({ state, router, overview }) {
  const repository = state?.representation ?? {};
  const toolbar = createViewElement('div', {
    className: 'repository-context-toolbar',
    attributes: { 'aria-label': 'Repository context and actions' },
  });

  if (overview.currentRef != null) {
    appendViewChildren(toolbar, createViewElement('span', {
      className: 'repository-ref',
      text: `Ref ${overview.currentRef.shortName}`,
      attributes: {
        'data-repository-ref': overview.currentRef.name,
        title: overview.currentRef.name,
      },
    }));
  }

  const actions = [
    createContextualRepositoryLink({
      relation: REPOSITORIES_NAVIGATION_REL,
      label: 'Repository collection',
      repository,
      state,
      router,
    }),
    createContextualRepositoryLink({
      relation: 'self',
      label: 'Refresh repository',
      repository,
      state,
      router,
    }),
  ].filter(Boolean);
  if (actions.length > 0) {
    const navigation = createViewElement('nav', {
      className: 'repository-context-actions',
      attributes: { 'aria-label': 'Repository context actions' },
    });
    appendViewChildren(navigation, ...actions);
    appendViewChildren(toolbar, navigation);
  }

  appendViewChildren(toolbar, createRepositoryCreateDisclosure({ state, router }));
  return toolbar;
}

function createLatestCommitSummary({ overview, state, router }) {
  const latest = overview.latestCommit;
  if (latest == null) return null;
  const label = `Latest commit ${latest.shortId}`;
  const attributes = {
    'data-latest-commit': latest.objectId,
    'aria-label': `Latest commit ${latest.objectId}`,
  };
  if (typeof state?.code?.commits === 'string'
    && state.code.commits.trim()
    && typeof router?.goCommits === 'function') {
    const link = createViewElement('a', {
      className: 'latest-commit-summary',
      text: label,
      attributes: {
        ...attributes,
        href: state.code.commits,
        'data-hal-relation': COMMITS_REL,
      },
    });
    link.addEventListener('click', (event) => {
      if (!isUnmodifiedPrimaryActivation(event)) return;
      event?.preventDefault?.();
      void router.goCommits();
    });
    return link;
  }
  return createViewElement('div', {
    className: 'latest-commit-summary',
    text: label,
    attributes,
  });
}

function treeEntryHref(treeHref, path) {
  if (typeof treeHref !== 'string' || !treeHref.trim()) return null;
  const queryStart = treeHref.indexOf('?');
  const base = queryStart === -1 ? treeHref : treeHref.slice(0, queryStart);
  const existing = queryStart === -1 ? '' : treeHref.slice(queryStart + 1);
  const parts = existing ? [existing] : [];
  if (typeof path === 'string' && path.trim()) {
    parts.push(`path=${encodeURIComponent(path)}`);
  }
  return parts.length === 0 ? base : `${base}?${parts.join('&')}`;
}

function decodeBlob(content) {
  if (typeof content !== 'string' || content === '') return '';
  return decodeBase64Utf8(content) ?? content;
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
      if (!isUnmodifiedPrimaryActivation(event)) return;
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

function createTreeEntry({ entry, state, router }) {
  const item = createViewElement('li', { className: 'file-browser-item' });
  const path = entry?.path ?? '';
  const kind = String(entry?.kind ?? '').toUpperCase();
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
        if (!isUnmodifiedPrimaryActivation(event)) return;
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
    return item;
  }

  const repositoryId = state?.representation?.repositoryId;
  const commitId = treeCommitId(state?.tree?.representation);
  const hasFileIdentity = typeof repositoryId === 'string' && repositoryId.trim()
    && commitId != null;
  if (typeof router?.openFile === 'function' && hasFileIdentity) {
    const button = createViewElement('button', {
      className: 'file-browser-entry',
      text: path,
      attributes: {
        type: 'button',
        'data-hal-relation': 'urn:magrathea-git:rel:file',
      },
    });
    button.addEventListener('click', () => void router.openFile(path));
    appendViewChildren(item, marker, button);
  } else {
    appendViewChildren(item, marker, createViewElement('span', {
      className: 'file-browser-entry file-browser-entry--inert',
      text: path,
    }));
  }
  return item;
}

function createProjectDescriptionPanel({ overview, state }) {
  const description = overview.projectDescription;
  if (description.status === 'absent') return null;
  const sourcePath = description.candidate?.path ?? 'Project description';
  const panel = createViewElement('article', {
    className: 'repository-readme project-readme',
    attributes: {
      'data-readme': sourcePath,
      'data-project-description': sourcePath,
      'aria-label': `Project description from ${sourcePath}`,
    },
  });
  appendViewChildren(panel, createViewElement('h3', {
    className: 'repository-readme-heading',
    text: `Project description · ${sourcePath}`,
  }));

  if (description.status === 'available') {
    appendViewChildren(panel, createViewElement('p', {
      className: 'repository-readme-content',
      text: description.content,
    }));
  } else if (description.status === 'empty') {
    appendViewChildren(panel, createStatusPanel({
      tone: 'empty',
      title: 'Project description is empty',
      message: `${sourcePath} was loaded from the repository but contains no text.`,
    }));
  } else if (description.status === 'not-loaded'
    && state?.projectDescription?.loading === true) {
    appendViewChildren(panel, createLoadingStatus(sourcePath));
  } else {
    appendViewChildren(panel, createStatusPanel({
      tone: 'notice',
      title: 'Project description unavailable',
      message: `${sourcePath} could not be read at the captured repository commit.`,
    }));
  }
  return panel;
}

function createCodeSection({ state, router, overview }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--code',
    attributes: { 'aria-labelledby': 'repository-code-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-code-title',
    title: 'Code',
    description: 'Current repository files and project context from the live code surfaces.',
  }));
  appendViewChildren(
    section,
    createRepositoryContextToolbar({ state, router, overview }),
    createLatestCommitSummary({ overview, state, router }),
  );

  const tree = state?.tree ?? { representation: null, offline: false, loading: false };
  if (tree.loading === true) appendViewChildren(section, createLoadingStatus('Code'));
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
    const overviewLoading = overview.projectDescription.status === 'not-loaded'
      && state?.projectDescription?.loading === true;
    if (entries.length === 0) {
      appendViewChildren(section, createStatusPanel({
        tone: 'empty',
        title: 'Empty directory',
        message: 'The current tree level contains no entries.',
      }));
    } else if (overviewLoading) {
      // Keep the default repository overview coherent: the file rows and their
      // derived project panel become observable together after the matching file
      // request settles, rather than exposing a transient placeholder panel.
      appendViewChildren(section, createLoadingStatus('Repository overview'));
    } else {
      const list = createViewElement('ul', { className: 'file-browser-list' });
      for (const entry of entries) {
        appendViewChildren(list, createTreeEntry({ entry, state, router }));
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

  // The real project description follows the real file list. It is projected
  // only from a deterministic root candidate and a matching file response.
  appendViewChildren(section, createProjectDescriptionPanel({ overview, state }));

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
      text: decodeBlob(file.content ?? ''),
    }));
  }

  return section;
}

function createCommitsSection({ state, router, overview }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--commits',
    attributes: { 'aria-labelledby': 'repository-commits-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-commits-title',
    title: 'Commits',
    description: 'Bounded commit history from the live repository representation.',
  }));
  appendViewChildren(section, createRepositoryContextToolbar({ state, router, overview }));

  const commits = state?.commits ?? { representation: null, offline: false, loading: false };
  if (commits.loading === true) appendViewChildren(section, createLoadingStatus('Commits'));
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
        appendViewChildren(
          item,
          createViewElement('code', {
            className: 'commit-object-id',
            text: objectId ? objectId.slice(0, 12) : '—',
          }),
          createViewElement('span', {
            className: 'commit-parents',
            text: parents.length === 0 ? 'root commit' : `${parents.length} parent(s)`,
          }),
        );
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

function createPullRequestsSection({ state, router, overview }) {
  const section = createViewElement('section', {
    className: 'repository-section repository-section--pull-requests',
    attributes: { 'aria-labelledby': 'repository-pull-requests-title' },
  });
  appendViewChildren(section, createSectionHeading({
    id: 'repository-pull-requests-title',
    title: 'Pull requests',
    description: 'Open pull requests from the live repository representation.',
  }));
  appendViewChildren(section, createRepositoryContextToolbar({ state, router, overview }));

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
      text: canonicalPath ? `${canonicalPath} · ${prLabel}` : prLabel,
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

function createRepositoryPage({ state, router }) {
  const section = createViewElement('section', {
    className: 'repository-page',
    attributes: { 'aria-label': 'Repository collaboration' },
  });
  const code = state?.code ?? { tree: null, commits: null, pullRequests: null };
  const activeSection = state?.section ?? 'code';
  const overview = overviewFromState(state);

  // Primary repository navigation is the first repository-page child, directly
  // after the compact repository header in the parent composition.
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
      onActivate: typeof router?.goPullRequests === 'function'
        ? () => void router.goPullRequests()
        : null,
    }),
  );
  appendViewChildren(tabNav, tabs);
  appendViewChildren(section, tabNav);

  if (activeSection === 'commits') {
    appendViewChildren(section, createCommitsSection({ state, router, overview }));
  } else if (activeSection === 'pull-requests') {
    appendViewChildren(section, createPullRequestsSection({ state, router, overview }));
  } else {
    appendViewChildren(section, createCodeSection({ state, router, overview }));
  }
  return section;
}

function createRepositoryHeader(title) {
  const header = createViewElement('header', {
    className: 'page-heading repository-header',
    attributes: {
      'data-repository-path': title,
      'aria-labelledby': 'repository-page-title',
    },
  });
  const copy = createViewElement('div', { className: 'page-heading-copy' });
  const eyebrow = createViewElement('p', { className: 'page-eyebrow' });
  appendViewChildren(
    eyebrow,
    createViewElement('span', {
      className: 'page-eyebrow-signal',
      attributes: { 'aria-hidden': 'true' },
    }),
  );
  eyebrow.append('Repository');
  appendViewChildren(
    copy,
    eyebrow,
    createViewElement('h1', {
      text: title,
      attributes: { id: 'repository-page-title' },
    }),
  );
  appendViewChildren(header, copy);
  return header;
}

export function renderRepositoriesView({ state, region, router = {} }) {
  clearView(region);
  const repository = state.representation ?? {};
  const title = repositoryTitle(state, repository);
  const view = createViewElement('div', { className: 'view-stack view-stack--repository' });
  setViewAttribute(region, 'aria-busy', state.loading === true ? 'true' : 'false');
  appendViewChildren(view, createRepositoryHeader(title));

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

  if (state.loading === true) appendViewChildren(view, createLoadingStatus(title));
  appendViewChildren(view, createRepositoryPage({ state, router }));
  appendViewChildren(view, createPlannedCapabilities());
  appendViewChildren(region, view);
}

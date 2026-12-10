import { appendViewChildren, createViewElement } from './shell-components.js';
import { commitContainmentLink } from '../commit-containment.js';

export function createCommitReferences(commit) {
  const references = commit.references;
  if (references == null) return null;
  const section = createViewElement('section', {
    className: 'commit-references', attributes: { 'aria-label': 'Current Git references' },
  });
  const branches = references.branches;
  const tags = references.tags;
  if (references.status !== 'available' || !matchesCommit(branches, 'refs/heads/', 'fullCommitOid', commit.objectId)
      || !matchesCommit(tags, 'refs/tags/', 'fullPeeledOid', commit.objectId)) {
    appendViewChildren(section, createViewElement('p', {
      text: 'References unavailable.', attributes: { 'data-commit-refs-status': '' },
    }));
    return section;
  }
  if (!branches.items.length && !tags.items.length) {
    appendViewChildren(section, createViewElement('p', { text: 'No branches or tags point to this commit.' }));
  }
  appendViewChildren(section, createRefGroup(branches, 'branches', 'Branches'), createRefGroup(tags, 'tags', 'Tags'));
  return section;
}

export function createCommitContainment(detail, router, kind) {
  if (typeof router?.loadCommitContainment !== 'function' || !commitContainmentLink(detail?.representation, kind)) return null;
  const result = detail.containment?.[kind];
  const singular = kind === 'tags' ? 'tag' : 'branch';
  const section = createViewElement('section', { className: 'commit-references', attributes: { 'aria-label': `Containing ${kind}` } });
  const button = createViewElement('button', { text: `${result ? 'Refresh' : 'Show'} containing ${kind}`,
    attributes: { type: 'button', [`data-load-containing-${kind}`]: '', 'data-containment-kind': kind,
      'data-containment-control': result?.loading && result.direction ? result.direction : 'refresh',
      ...(result?.loading ? { 'aria-disabled': 'true' } : {}) } });
  button.addEventListener('click', () => { if (!result?.loading) void router.loadCommitContainment(kind); });
  section.append(button);
  if (!result) return section;
  const page = result.page;
  if (!page) {
    const text = result.loading ? `Searching Git ${kind}…` : ({
      403: `Current access does not allow reading containing ${kind}.`,
      409: `Git ${kind} changed during the read. Refresh to try again.`,
      413: `Containing ${singular} search reached the Git work limit.`,
    })[result.status] ?? `Containing ${kind} are unavailable.`;
    return appendViewChildren(section, createViewElement('p', { text, attributes: { role: 'status' } }));
  }
  if (!page.entries.length) return appendViewChildren(section, createViewElement('p', {
    text: `No local ${kind} contain this commit.`, attributes: { role: 'status' },
  }));
  const list = createViewElement('ul', { attributes: { 'aria-label': kind === 'tags' ? 'Tags by captured commit' : 'Branches by captured tip' } });
  for (const entry of page.entries) {
    appendViewChildren(list, appendViewChildren(createViewElement('li'), createViewElement('a', {
      text: entry.name, attributes: { href: entry.href, [`data-containing-${singular}`]: entry.ref },
    })));
  }
  const navigation = createViewElement('nav', { className: 'containment-pagination', attributes: { 'aria-label': `Containing ${kind} pages` } });
  if (page.prev) navigation.append(containmentPageButton(kind, 'prev', 'Previous', router));
  if (page.prev || page.next) navigation.append(createViewElement('span', { text: `Page ${page.page}`, attributes: { role: 'status' } }));
  if (page.next) navigation.append(containmentPageButton(kind, 'next', 'Next', router));
  return appendViewChildren(section, list, page.hasMore ? createViewElement('p', { text: `More matching ${kind}.` }) : null,
    navigation.children.length ? navigation : null);
}

function containmentPageButton(kind, direction, label, router) {
  const button = createViewElement('button', { text: `${label} ${kind}`, attributes: { type: 'button',
    [`data-containing-${kind}-${direction}`]: '', 'data-containment-kind': kind, 'data-containment-control': direction } });
  button.addEventListener('click', () => { void router.loadCommitContainment(kind, direction); });
  return button;
}

function matchesCommit(page, prefix, target, objectId) {
  return Array.isArray(page?.items) && Number.isSafeInteger(page.limit) && page.limit > 0 && page.items.length <= page.limit
    && page.items.every(ref => typeof ref?.shortName === 'string' && ref.shortName.length > 0
      && ref.fullRefName === prefix + ref.shortName && ref[target] === objectId);
}

export function historyTagWindow(history, repositoryId, commit) {
  const page = commit?.tags;
  return history?.tagLabels?.status === 'available' && history.repositoryId === repositoryId
    && matchesCommit(page, 'refs/tags/', 'fullPeeledOid', commit?.objectId)
    && page.items.every(tag => tag.peeledType === 'commit') ? page : null;
}

export function createHistoryTagLabels(page) {
  if (!page?.items.length) return null;
  const labels = createViewElement('ul', { className: 'commit-history-tags', attributes: { 'aria-label': 'Tags' } });
  for (const tag of page.items) {
    appendViewChildren(labels, createViewElement('li', { text: tag.shortName, attributes: { 'data-history-tag': tag.fullRefName } }));
  }
  if (page.hasMore === true) appendViewChildren(labels, createViewElement('li', {
    text: 'More tags', attributes: { 'data-history-tags-truncated': '' },
  }));
  return labels;
}

function createRefGroup(page, kind, title) {
  if (!page.items.length) return null;
  const group = createViewElement('div');
  const list = createViewElement('ul');
  for (const ref of page.items) {
    appendViewChildren(list, createViewElement('li', {
      text: ref.shortName, attributes: { 'data-commit-ref': ref.fullRefName },
    }));
  }
  appendViewChildren(group, createViewElement('h3', { text: title }), list);
  if (page.hasMore === true) appendViewChildren(group, createViewElement('p', {
    text: `More matching ${kind}.`, attributes: { 'data-commit-refs-truncated': kind },
  }));
  return group;
}

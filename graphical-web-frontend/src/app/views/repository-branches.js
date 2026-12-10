import { branchCreationResource, branchDeletionResource, canDeleteMergedBranch, repositorySettingsAvailable } from '../repository-branch-creation.js';
import { appendBranchCreationReceipt, createBranchEditor } from './branch-creation.js';
import { branchDeletionStatus, createBranchDeletion } from './branch-deletion.js';
import { format } from '../route-codec.js';
import { branchRules } from './branch-rules.js';
import { branchReviewTemplate } from '../branch-pull-requests.js';
import { BRANCH_ACTIVITY_TEMPLATE_SUFFIX, BRANCH_INTEGRATION_TEMPLATE_SUFFIX, branchInventoryTemplateSuffix,
  repositoryRevisions } from '../repository-revisions.js';
import { appendRefInventoryStatus } from './ref-inventory-status.js';
import { appendViewChildren, createErrorReference, createStatusPanel, createViewElement, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';

const COMMIT_ID = /^[0-9a-f]{40}$/u;
const COMMIT_DATE = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeZone: 'UTC' });
function distanceText(distance) {
  if (distance?.status === 'limit-exceeded') return 'History limit reached';
  if (distance?.status === 'unavailable') return 'History comparison unavailable';
  if (!['exact', 'unrelated'].includes(distance?.status)
      || !Number.isSafeInteger(distance.ahead) || distance.ahead < 0
      || !Number.isSafeInteger(distance.behind) || distance.behind < 0) return null;
  const counts = `${distance.ahead} ahead · ${distance.behind} behind`;
  return distance.status === 'unrelated' ? `${counts} · Unrelated histories` : counts;
}

function branchActivity(activity, filter) {
  if (activity == null) return null;
  const row = createViewElement('small', { attributes: { 'data-branch-activity': activity.status } });
  if (activity.status === 'unavailable') {
    row.textContent = 'Commit date unavailable';
    return row;
  }
  if (filter === 'all') row.textContent = activity.status === 'active' ? 'Active · ' : 'Stale · ';
  return appendViewChildren(row, createViewElement('time', {
    text: COMMIT_DATE.format(new Date(activity.committedAt)),
    attributes: { 'data-branch-tip-date': '', datetime: activity.committedAt, title: 'Committer date (UTC)' },
  }));
}

function branchReviewPanel(reviews, branch, router) {
  const page = reviews.page;
  let message = 'Open pull requests unavailable.';
  if (reviews.loading) message = 'Loading open pull requests…';
  else if (page) message = page.entries.length ? 'Open pull requests' : 'No open pull requests for this branch revision.';
  const panel = createViewElement('div', { className: 'branch-review-panel', attributes: { id: 'branch-reviews' } });
  if (reviews.retry) {
    const reference = reviews.failureReference;
    const alert = createStatusPanel({
      tone: 'danger', role: 'alert', title: 'Open pull requests unavailable',
      message: reference ? ERROR_REFERENCE_GUIDANCE : 'The review store is temporarily busy.', actionLabel: 'Try again',
      onAction: () => { void router.loadBranchReviews(branch, 'retry'); },
    });
    alert.setAttribute('data-branch-review-retry', '');
    return appendViewChildren(panel, alert, reference ? createErrorReference(reference, 'data-branch-review-reference') : null);
  }
  appendViewChildren(panel, createViewElement('p', {
    text: message, attributes: { role: 'status', tabindex: '-1', 'data-branch-review-status': '' },
  }));
  if (page?.entries.length) {
    const list = createViewElement('ul', { attributes: { 'aria-label': 'Open pull requests' } });
    for (const entry of page.entries) {
      appendViewChildren(list, appendViewChildren(createViewElement('li'), createViewElement('a', {
        text: entry.title, attributes: { 'data-branch-review': entry.id, href: entry.href },
      })));
    }
    appendViewChildren(panel, list);
  }
  if (page?.next) {
    const next = createViewElement('button', { text: 'Next', attributes: {
      type: 'button', 'aria-label': 'Next pull request page', 'data-branch-review-next': '',
    } });
    next.addEventListener('click', () => { void router.loadBranchReviews(branch, true); });
    appendViewChildren(panel, next);
  }
  return panel;
}

export function createBranchInventory(state, router) {
  const view = createViewElement('section', { className: 'branch-inventory', attributes: { 'aria-labelledby': 'branches-title' } });
  appendViewChildren(view, createViewElement('h2', { text: 'Branches', attributes: { id: 'branches-title' } }));
  const envelope = state.branchInventory;
  const page = envelope?.representation;
  const activity = envelope?.activity ?? 'all';
  const integration = state.route?.integration ?? 'all';
  if (state.code?.branches && typeof router.loadBranchInventory === 'function') {
    const filter = createViewElement('form', { attributes: { role: 'search', 'aria-label': 'Branch inventory' } });
    const label = createViewElement('label', { text: 'Find a branch', attributes: { for: 'branch-inventory-term' } });
    const input = createViewElement('input', { attributes: { id: 'branch-inventory-term', type: 'search', maxlength: '256',
      value: envelope?.query ?? '' } });
    const template = branchInventoryTemplateSuffix(state.code.branches);
    const supportsActivity = [BRANCH_ACTIVITY_TEMPLATE_SUFFIX, BRANCH_INTEGRATION_TEMPLATE_SUFFIX].includes(template);
    const select = supportsActivity ? createViewElement('select', {
      attributes: { 'aria-label': 'Branch activity', 'data-branch-activity-filter': '' },
    }) : null;
    if (select) {
      for (const [value, text] of [['all', 'All branches'], ['active', 'Active'], ['stale', 'Stale']]) {
        appendViewChildren(select, createViewElement('option', {
          text, attributes: { value, ...(value === activity ? { selected: '' } : {}) },
        }));
      }
    }
    const integrationSelect = template === BRANCH_INTEGRATION_TEMPLATE_SUFFIX ? createViewElement('select', {
      attributes: { 'aria-label': 'Branch integration', 'data-branch-integration-filter': '' },
    }) : null;
    if (integrationSelect) {
      for (const [value, text] of [['all', 'Any integration'], ['merged', 'Merged into default'], ['unmerged', 'Not merged into default']]) {
        appendViewChildren(integrationSelect, createViewElement('option', {
          text, attributes: { value, ...(value === integration ? { selected: '' } : {}) },
        }));
      }
    }
    function submitFilters() {
      if (integrationSelect) {
        void router.loadBranchInventory(input.value, undefined, select?.value ?? activity, integrationSelect.value);
      } else {
        void router.loadBranchInventory(input.value, undefined, select?.value ?? activity);
      }
    }
    select?.addEventListener('change', submitFilters);
    integrationSelect?.addEventListener('change', submitFilters);
    const submit = createViewElement('button', { text: 'Search', attributes: { type: 'submit' } });
    filter.addEventListener('submit', event => {
      event.preventDefault();
      submitFilters();
    });
    appendViewChildren(filter, label, input, select, integrationSelect, submit);
    appendViewChildren(view, filter);
  }

  const [window] = repositoryRevisions(state.representation, envelope, envelope?.query || undefined, 'branches') ?? [];
  const captured = typeof page?.capturedAt === 'string' ? new Date(page.capturedAt) : new Date(Number.NaN);
  const main = page?.defaultBranch;
  const validDefault = typeof main?.shortName === 'string' && main.shortName.length > 0
    && main.fullRefName === `refs/heads/${main.shortName}`
    && (main.fullCommitOid == null || COMMIT_ID.test(main.fullCommitOid));
  const ready = window && validDefault && Number.isInteger(page.page) && !Number.isNaN(captured.getTime());
  let message = 'Branches unavailable.';
  if (state.loading || envelope?.loading) message = 'Loading branches…';
  else if (envelope?.issue === 'concurrent-change') message = 'Branches changed. Submit the search again for the current list.';
  else if (envelope?.issue === 'branch-integration-limit-exceeded') message = 'Git history exceeds the branch integration check limit.';
  else if (ready && integration !== 'all' && !main.fullCommitOid) message = 'The default branch has no commit to check integration against.';
  else if (ready) message = window.options.length ? `Page ${page.page}`
    : envelope.query || activity !== 'all' || integration !== 'all' ? 'No matching branches.' : 'No branches yet.';
  appendRefInventoryStatus(view, 'branch', message, envelope, router);
  appendBranchCreationReceipt(view, state);
  if (state.branchDeletionStatus) view.append(branchDeletionStatus(state.branchDeletionStatus));
  if (!ready) return view;

  const creation = branchCreationResource(state);
  if (creation && typeof router.createBranch === 'function') {
    view.append(createBranchEditor(main, window.options, router.createBranch, creation.names));
  }

  if (page.branchPolicy === 'unavailable') appendViewChildren(view, createViewElement('p', {
    text: 'Branch rules unavailable.', attributes: { 'data-branch-policy-status': '' },
  }));

  appendViewChildren(view, createViewElement('p', {
    text: main.fullCommitOid ? `Default branch ${main.shortName}` : `Default branch ${main.shortName} has no commits.`,
    className: 'branch-inventory-default',
  }));
  if (repositorySettingsAvailable(state)) appendViewChildren(view, createViewElement('a', {
    text: 'Settings', attributes: {
      href: format({ kind: 'repository-settings', repositoryId: page.repositoryId }),
      'data-repository-settings': '',
    },
  }));
  appendViewChildren(view, createViewElement('time', {
    text: `Captured ${captured.toLocaleString()}`, attributes: { datetime: page.capturedAt },
  }));

  const navigation = createViewElement('nav', { attributes: { 'aria-label': 'Branch pages' } });
  for (const [direction, label] of [['prev', 'Previous'], ['next', 'Next']]) {
    if (typeof page._links?.[direction]?.href !== 'string') continue;
    const button = createViewElement('button', {
      text: label, attributes: { type: 'button', 'data-branch-page': direction },
    });
    button.addEventListener('click', () => { void router.loadBranchInventory(envelope.query, direction); });
    appendViewChildren(navigation, button);
  }
  if (navigation.childElementCount) appendViewChildren(view, navigation);
  if (!window.options.length) return view;

  const list = createViewElement('ul', { className: 'branch-inventory-list' });
  const showReviews = typeof router.loadBranchReviews === 'function' && branchReviewTemplate(page);
  const reviews = state.branchReviews;
  const deletion = branchDeletionResource(state);
  for (const branch of window.options) {
    const row = createViewElement('li', { attributes: { 'data-branch-row': branch.ref } });
    const rules = branchRules(branch.policy);
    const code = format({ kind: 'repository-revision-code', repositoryId: page.repositoryId, commitId: branch.commitId });
    appendViewChildren(row, createViewElement('a', {
      text: branch.label, attributes: { href: code, 'data-branch-code': '' },
    }));
    if (branch.ref === main.fullRefName && branch.commitId === main.fullCommitOid) {
      appendViewChildren(row, createViewElement('small', { text: 'Default', attributes: { 'data-branch-default': '' } }));
    }
    if (rules && branch.policy.directPush === 'blocked') appendViewChildren(row, createViewElement('small', {
      text: 'Protected', attributes: { 'data-branch-protected': '', title: 'Direct push blocked by policy' },
    }));
    appendViewChildren(row, createViewElement('code', { text: branch.commitId }));
    appendViewChildren(row, branchActivity(branch.activity, activity));
    const distance = main.fullCommitOid && distanceText(branch.divergence);
    if (distance) appendViewChildren(row, createViewElement('small', {
      text: distance, attributes: { 'data-branch-distance': '' },
    }));
    if (main.fullCommitOid && branch.ref !== main.fullRefName) {
      const compare = format({ kind: 'repository-compare', repositoryId: page.repositoryId,
        base: main.fullCommitOid, head: branch.commitId, method: 'direct' });
      appendViewChildren(row, createViewElement('a', {
        text: 'Compare', attributes: { href: compare, 'data-branch-compare': '', 'aria-label': `Compare ${branch.label} with default` },
      }));
    }
    if (showReviews) {
      const expanded = reviews?.ref === branch.ref && reviews.commitId === branch.commitId;
      const button = createViewElement('button', { text: 'Pull requests', attributes: {
        type: 'button', 'aria-label': `Pull requests for ${branch.label}`, 'aria-expanded': String(expanded),
        'data-branch-reviews': '', ...(expanded ? { 'aria-controls': 'branch-reviews' } : {}),
      } });
      button.addEventListener('click', () => { void router.loadBranchReviews(branch); });
      appendViewChildren(row, button, expanded ? branchReviewPanel(reviews, branch, router) : null);
    }
    if (rules) {
      const disclosure = createViewElement('details', { attributes: { 'data-branch-rules': '' } });
      appendViewChildren(disclosure, createViewElement('summary', {
        text: 'Branch rules', attributes: { 'aria-label': `Branch rules for ${branch.label}` },
      }), rules.map(text => createViewElement('p', { text })));
      appendViewChildren(row, disclosure);
    }
    if (typeof router.deleteMergedBranch === 'function' && canDeleteMergedBranch(branch, main, deletion)) {
      row.append(createBranchDeletion(branch, main, router.deleteMergedBranch));
    }
    appendViewChildren(list, row);
  }
  appendViewChildren(view, list);
  return view;
}

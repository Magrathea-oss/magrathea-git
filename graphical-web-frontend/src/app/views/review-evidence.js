import { copyButton, createErrorReference, createStatusPanel, createViewElement as el, ERROR_REFERENCE_GUIDANCE } from './shell-components.js';
import { shellQuote } from '../repository-onboarding.js';
import { repositoryReadIssue } from '../repository-read-problem.js';

const labels = { APPROVED: 'Approved', SUCCESS: 'Success', FAILURE: 'Failure', PENDING: 'Pending',
  MISSING: 'Missing', CURRENT: 'Current', STALE: 'Stale', UNVERIFIED: 'Commit unverified', UNAVAILABLE: 'Current branches unavailable' };

function button(label, run, attributes = {}) {
  const node = el('button', { text: label, attributes: { type: 'button', ...attributes } });
  node.addEventListener('click', run);
  return node;
}

function commit(label, id) {
  const row = el('p', { className: 'review-evidence-commit', text: label + ' ' });
  row.append(el('code', { text: id }));
  return row;
}

function changesSinceApproval(page, compareHref) {
  if (!page.previousApproval) return null;
  const links = [];
  for (const side of ['source', 'target']) {
    const before = page.previousApproval[side];
    const after = page.current[side];
    if (before === after) continue;
    const href = compareHref({ base: before, head: after, method: 'direct' });
    if (href) links.push(el('a', { text: 'Compare ' + side + ' changes',
      attributes: { href, 'data-approval-change': side } }));
  }
  if (!links.length) return null;
  const panel = el('div', { attributes: { role: 'group', 'aria-label': 'Changes since your approval' } });
  panel.append(el('p', { text: 'Changes since your approval' }), ...links);
  return panel;
}

const requirementLabels = {
  NO_POLICY: 'This repository has no merge policy.', UNAVAILABLE: 'Merge requirements unavailable',
  NO_RULE: 'This profile has no pull request merge rule.', UNDECLARED_TARGET: 'No merge rule for this target',
  CLOSED: 'This review is closed.', MERGED: 'No further approvals are needed for this merged pull request.',
  REVISION_UNAVAILABLE: 'Current branch commits are unavailable.',
  OUTSTANDING: 'Review requirements outstanding', MET: 'Review requirements met',
};

function showRequirements(summary, requirements, viewerApprovedCurrentRevision) {
  summary.replaceChildren(el('strong', { text: requirementLabels[requirements.state] }));
  if (requirements.policy) {
    const { family, version, bindingRevision } = requirements.policy;
    summary.append(el('p', { text: family + ' ' + version + ' · Binding revision ' + bindingRevision }));
  }
  if (requirements.checks) {
    summary.append(el('p', { text: requirements.currentApprovals + ' of ' + requirements.minimumApprovals + ' required approvals' }));
  }
  if (viewerApprovedCurrentRevision) {
    const message = requirements.state === 'OUTSTANDING' && requirements.currentApprovals < requirements.minimumApprovals
      ? 'You approved this revision. A different reviewer must approve it too.' : 'You approved this revision.';
    summary.append(el('p', { text: message }));
  }
  if (requirements.checks?.length) {
    const list = el('ul', { attributes: { 'aria-label': 'Required checks' } });
    for (const check of requirements.checks) list.append(el('li', { text: check.name + ' · ' + labels[check.status] }));
    summary.append(list);
  }
}

function reviewWorktree(source, target) {
  const resolving = target != null;
  const path = el('input', { attributes: {
    name: resolving ? 'merge-worktree-path' : 'check-worktree-path', type: 'text', spellcheck: 'false',
  } });
  path.value = (resolving ? '../resolve-' : '../review-') + source.slice(0, 12);
  const label = el('label', { text: 'Worktree path' });
  label.append(path);
  const command = el('div');
  function showCommand() {
    command.replaceChildren();
    if (!path.value.trim()) return;
    const destination = shellQuote(path.value);
    const add = `git worktree add --detach -- ${destination} ${shellQuote(source)}`;
    const text = resolving ? `${add} &&\ngit -C ${destination} merge --no-commit --no-ff -s resolve -- ${shellQuote(target)}` : add;
    command.append(el('pre', { className: 'clone-command', text,
      attributes: { [resolving ? 'data-merge-worktree-command' : 'data-check-worktree-command']: '' } }),
      ...copyButton(text, resolving ? 'merge-worktree-command' : 'review-check-worktree',
        resolving ? 'Copy resolution commands' : 'Copy worktree command'));
  }
  path.addEventListener('input', showCommand);
  showCommand();
  const worktree = el('div');
  const instructions = resolving
    ? 'Run from the root of a clone with both assessed commits. Git checks out the source in a separate worktree and starts merging the target into it.'
    : 'Run the worktree command from the root of your clone. Fetch the source branch first if the tested commit is missing.';
  worktree.append(el('p', { text: instructions }),
    label, command);
  return worktree;
}

function developmentCheckReport(report) {
  const panel = el('details', { className: 'local-check-report', attributes: { 'data-local-check-report': '' } });
  const check = el('select', { attributes: { name: 'check' } });
  for (const name of report.names) check.append(el('option', { text: name, attributes: { value: name } }));
  const outcome = el('select', { attributes: { name: 'outcome' } });
  outcome.append(el('option', { text: 'Choose an outcome', attributes: { value: '' } }));
  for (const value of ['PENDING', 'SUCCESS', 'FAILURE']) outcome.append(el('option', { text: labels[value], attributes: { value } }));
  const checkLabel = el('label', { text: 'Required check ' });
  const outcomeLabel = el('label', { text: 'Observed outcome ' });
  checkLabel.append(check);
  outcomeLabel.append(outcome);
  const command = el('div');
  function showCommand() {
    command.replaceChildren();
    if (!outcome.value) return;
    const args = [report.repositoryId, report.pullRequestId, report.source, check.value, outcome.value];
    const text = 'bash scripts/dev-web.sh --acknowledge-single-operator --record-review-check ' + args.map(shellQuote).join(' ');
    command.append(el('pre', { className: 'clone-command', text, attributes: { 'data-check-command': '' } }),
      ...copyButton(text, 'review-check-command', 'Copy command'));
  }
  check.addEventListener('change', () => {
    outcome.value = '';
    showCommand();
  });
  outcome.addEventListener('change', showCommand);
  panel.append(el('summary', { text: 'Report a development check' }), commit('Tested source', report.source),
    reviewWorktree(report.source), checkLabel, outcomeLabel,
    el('p', { text: 'Run the check in the worktree. To record the outcome, stop the server and run the reporting command from the project directory using the same MAGRATHEA_DEV_DATA_DIRECTORY. The launcher restarts the server.' }),
    command);
  return panel;
}
const strategyNames = { MERGE_COMMIT: 'Merge commit', SQUASH: 'Squash', REBASE: 'Rebase', FAST_FORWARD_ONLY: 'Fast-forward only' };
const mergeOutcomes = {
  CLEAN: 'Git can combine these commits without conflicts.', CONFLICT: 'These commits have merge conflicts.',
  ALREADY_INCLUDED: 'The target already contains the source.', UNRELATED: 'These commits have no common ancestor.',
  LIMIT_EXCEEDED: 'These changes exceed the merge preview limit.', UNAVAILABLE: 'Git merge preview unavailable.',
  NOT_CHECKED: 'Git preview is unavailable for the permitted strategies.',
};

function renderMergeAssessment(assessment, revision, href, setupRepository) {
  const panel = el('section', { attributes: { 'data-review-merge-assessment': '', 'aria-label': 'Merge assessment' } });
  const development = panel.ownerDocument.querySelector('meta[name="magrathea-web-access"]')?.content === 'open';
  panel.append(el('strong', { text: assessment.actorMayMerge ? 'You have merge permission.' : 'You do not have merge permission.' }),
    el('p', { text: 'Policy strategies: ' + assessment.strategies.map(strategy => strategyNames[strategy]).join(', ') }));
  if (assessment.actorMayMerge) {
    panel.append(el('p', { text: mergeOutcomes[assessment.git] }));
    if (assessment.conflictPaths?.length) {
      const files = el('ul', { attributes: { 'data-merge-conflicts': '', 'aria-label': 'Conflicting paths' } });
      for (const path of assessment.conflictPaths) {
        const item = el('li');
        item.append(el('code', { text: path }));
        files.append(item);
      }
      panel.append(files);
    }
    if (assessment.conflictsTruncated) panel.append(el('p', {
      text: 'The preview shows only some conflicting paths.', attributes: { 'data-merge-conflicts-limited': '' },
    }));
    if (href && assessment.git !== 'NOT_CHECKED') panel.append(el('a', { text: 'Compare assessed commits', attributes: { href } }));
    if (assessment.git === 'CONFLICT' && revision && development) {
      const resolution = el('details', { className: 'merge-resolution', attributes: { 'data-merge-resolution': '' } });
      resolution.append(el('summary', { text: 'Resolve locally' }), reviewWorktree(revision.source, revision.target),
        el('p', { text: 'Resolve the conflicts and commit in that worktree. Push the result to the pull request’s source branch, then refresh the review.' }));
      panel.append(resolution);
    }
  } else if (setupRepository && development) {
    const setup = el('details', { className: 'review-merge-setup', attributes: { 'data-merge-permission-setup': '' } });
    setup.append(el('summary', { text: 'Enable merge permission for development' }),
      el('p', { text: 'Stop the development server, run this command from the project directory, then reload this review.' }),
      el('code', { text: 'bash scripts/dev-web.sh --acknowledge-single-operator --enable-review-merge ' + setupRepository }));
    panel.append(setup);
  }
  return panel;
}

function mergeControls(router, page, refresh) {
  const offer = page.merge;
  const controls = el('div', { className: 'review-merge-controls' });
  const begin = button('Merge pull request', () => {
    const submit = button('Confirm merge', async () => {
      submit.disabled = true;
      cancel.disabled = true;
      try {
        await router.confirmReviewMerge(offer);
      } catch (error) {
        if (!controls.isConnected) return;
        const changed = error?.status === 409;
        const message = changed ? 'The review changed. Check the latest requirements before merging.'
          : 'Merge result unconfirmed. Retry the same submission or refresh the review.';
        controls.replaceChildren(el('p', { text: message, attributes: { role: 'alert' } }));
        if (!changed && ![403,404].includes(error?.status)) {
          submit.disabled = false;
          submit.textContent = 'Retry confirmed merge';
          controls.append(submit);
        }
        controls.append(button('Refresh review', refresh));
      }
    }, { 'data-confirm-merge': '' });
    const cancel = button('Cancel', () => { controls.replaceChildren(begin); begin.focus(); }, { 'data-cancel-merge': '' });
    controls.replaceChildren(el('p', { text: 'Merge ' + page.sourceRef.replace(/^refs\/heads\//, '') + ' into '
        + page.targetRef.replace(/^refs\/heads\//, '') + ' with a merge commit.' }),
      commit('Source', offer.submission.source), commit('Target', offer.submission.target), submit, cancel);
    submit.focus({ preventScroll: true });
  }, { 'data-merge-request': '' });
  controls.append(begin);
  return controls;
}

function recoveryControl(router, offer) {
  const panel = el('div', { className: 'review-merge-controls' });
  const retry = button('Recover confirmed merge', async () => {
    retry.disabled = true;
    try {
      await router.confirmReviewMerge(offer);
    } catch {
      if (!panel.isConnected) return;
      message.textContent = 'The original publication could not be confirmed. Recovery is still pending.';
      retry.disabled = false;
    }
  }, { 'data-recover-merge': '' });
  const message = el('p', { text: 'Check whether Git published your confirmed merge.', attributes: { role: 'status' } });
  panel.append(message, retry);
  return panel;
}

function checkResult(item) {
  const row = el('article', { attributes: { 'data-review-check': '' } });
  row.append(el('strong', { text: item.name }), el('p', { text: labels[item.status] + ' · ' + labels[item.validity] }));
  if (item.source) row.append(commit('Tested source', item.source));
  if (item.reporter) row.append(el('p', { text: 'Reported by ' + item.reporter }));
  return row;
}

export function createReviewChecksView(router, pageHref, after) {
  const section = el('section', { className: 'review-checks', attributes: { 'aria-labelledby': 'review-checks-title', tabindex: '-1' } });
  const content = el('div');
  section.append(el('h3', { id: 'review-checks-title', text: 'Recorded checks' }), content);
  const first = () => el('a', { text: 'First checks', attributes: { href: pageHref(), 'data-first-review-checks': '' } });
  async function load(restoreFocus = false) {
    content.replaceChildren(el('p', { text: 'Reading checks…', attributes: { role: 'status' } }));
    if (restoreFocus) section.focus({ preventScroll: true });
    try {
      const page = await router.readReviewEvidence();
      if (!section.isConnected) return;
      const rows = [];
      rows.push(page.current ? commit('Current source', page.current.source)
        : el('p', { text: 'Current branch commits are unavailable.' }));
      if (page.requirements.checks?.length) {
        const list = el('ul', { attributes: { 'aria-label': 'Required checks' } });
        for (const check of page.requirements.checks) list.append(el('li', { text: check.name + ' · ' + labels[check.status] }));
        rows.push(list);
      }
      if (page.localCheckReport && globalThis.document?.querySelector?.('meta[name="magrathea-web-access"]')?.content === 'open') {
        rows.push(developmentCheckReport(page.localCheckReport));
      }
      if (!page.items.length) rows.push(el('p', { text: after ? 'No further check results.' : 'No check results recorded.' }));
      rows.push(...page.items.map(checkResult));
      if (after || page.next) {
        const pages = el('nav', { className: 'review-page-links', attributes: { 'aria-label': 'Check pages' } });
        if (after) pages.append(first());
        if (page.next) pages.append(el('a', { text: 'Next checks',
          attributes: { href: pageHref(page.next.name), 'data-next-review-checks': '' } }));
        rows.push(pages);
      }
      content.replaceChildren(...rows);
    } catch (error) {
      if (!section.isConnected) return;
      const issue = repositoryReadIssue(error);
      const reference = error?.problemInstance;
      const retryable = reference || issue === 'review-read-unavailable';
      const missing = issue === 'review-check-page-unavailable';
      content.replaceChildren(createStatusPanel({ tone: 'danger', role: 'alert', title: 'Checks unavailable',
        message: reference ? ERROR_REFERENCE_GUIDANCE : retryable ? 'The review store is temporarily busy.'
          : missing ? 'The selected check page is no longer available.' : 'The check results could not be loaded.',
        ...(retryable ? { actionLabel: 'Try again', onAction: () => load(true) } : {}),
      }));
      if (missing) content.append(first());
      if (reference) content.append(createErrorReference(reference, 'data-review-checks-reference'));
    }
  }
  void load();
  return section;
}

export function createReviewEvidenceView(router, compareHref) {
  const details = el('details', { className: 'review-evidence', attributes: { 'data-review-evidence': '' } });
  const group = el('div', { className: 'review-status' });
  const summary = el('section', { className: 'review-requirements', attributes: {
    'aria-label': 'Merge requirements', 'data-review-requirements': '', tabindex: '-1',
  } });
  const panel = el('div', { attributes: { 'data-review-evidence-results': '', tabindex: '-1' } });
  const assessment = el('div');
  group.append(summary, assessment, details);
  details.append(el('summary', { text: 'Review status' }), panel);
  let sequence = 0;
  let continuationRetry = false;

  async function load(after, confirmation, summaryOnly = false) {
    const request = ++sequence;
    continuationRetry = false;
    const document = group.ownerDocument;
    const ownedFocus = panel.contains(document.activeElement) || summary.contains(document.activeElement);
    const restoreFocus = node => {
      if (ownedFocus && document.activeElement === document.body) node?.focus({ preventScroll: true });
    };
    assessment.replaceChildren();
    summary.replaceChildren(el('p', { text: 'Reading merge requirements…' }));
    panel.replaceChildren(el('p', { text: 'Reading review status…', attributes: { role: 'status' } }));
    try {
      const page = await router.readReviewEvidence(after);
      if (sequence !== request || !group.isConnected) return;
      showRequirements(summary, page.requirements, page.viewerApprovedCurrentRevision);
      if (page.localCheckReport && globalThis.document?.querySelector?.('meta[name="magrathea-web-access"]')?.content === 'open') {
        summary.append(developmentCheckReport(page.localCheckReport));
      }
      const comparison = page.current && compareHref({ base: page.current.target, head: page.current.source, method: 'merge-base' });
      if (page.mergeAssessment) assessment.append(renderMergeAssessment(page.mergeAssessment, page.current, comparison, page.mergeSetupRepository));
      if (page.recover) assessment.append(recoveryControl(router, page.recover));
      if (page.merge) assessment.append(mergeControls(router, page, () => load(after)));
      if (summaryOnly) {
        restoreFocus(summary);
        return;
      }
      const content = [];
      if (confirmation) content.push(el('p', { text: confirmation, attributes: { role: 'status' } }));
      if (page.current) {
        const current = el('div', { attributes: { 'data-evidence-current': '' } });
        current.append(commit('Current source', page.current.source), commit('Current target', page.current.target));
        if (comparison) current.append(el('a', { text: 'Compare current commits', attributes: { href: comparison } }));
        const changes = changesSinceApproval(page, compareHref);
        if (changes) current.append(changes);
        if (page.approve && !page.viewerApprovedCurrentRevision) {
          const approve = button('Approve this revision', async () => {
            approve.disabled = true;
            try {
              await router.approveReviewRevision(page.approve, page.current);
              if (request === sequence) await load(undefined, 'Approval recorded.');
            } catch (error) {
              if (request === sequence) await load(after, error?.status === 409 ? 'The review changed. Inspect the current commits before approving.'
                : 'Approval could not be confirmed. Check the current review status.');
            }
          }, { 'data-approve-revision': '' });
          current.append(approve);
        }
        content.push(current);
      } else {
        content.push(el('p', { text: 'Current branch commits are unavailable.' }));
      }
      if (!page.items.length) content.push(el('p', { text: after ? 'No further evidence.' : 'No approvals or check results recorded.' }));
      for (const item of page.items) {
        const row = el('article', { attributes: { 'data-evidence-kind': item.kind } });
        row.append(el('strong', { text: (item.kind === 'APPROVAL' ? 'Review by ' : 'Check · ') + item.name }),
          el('p', { text: labels[item.status] + ' · ' + labels[item.validity] }));
        if (item.source) row.append(commit(item.kind === 'APPROVAL' ? 'Reviewed source' : 'Tested source', item.source));
        if (item.target) row.append(commit('Reviewed target', item.target));
        if (item.kind === 'CHECK' && item.reporter) row.append(el('p', { text: 'Reported by ' + item.reporter }));
        content.push(row);
      }
      if (after) content.push(button('First results', () => load()));
      if (page.next) content.push(button('Next results', () => load(page.next)));
      content.push(button('Refresh review status', () => load(after)));
      panel.replaceChildren(...content);
      restoreFocus(panel);
    } catch (error) {
      if (request !== sequence || !group.isConnected) return;
      showRequirements(summary, { state: 'UNAVAILABLE' });
      const reference = error?.problemInstance;
      if (reference || repositoryReadIssue(error) === 'review-read-unavailable') {
        continuationRetry = after != null;
        const status = createStatusPanel({
          tone: 'danger', role: 'alert', title: 'Review status unavailable',
          message: reference ? ERROR_REFERENCE_GUIDANCE : 'The review store is temporarily busy.',
          actionLabel: 'Try again', onAction: () => load(after, confirmation, summaryOnly),
        });
        status.setAttribute('data-review-evidence-retry', '');
        const failurePanel = summaryOnly ? summary : panel;
        failurePanel.replaceChildren(status);
        if (reference) failurePanel.append(createErrorReference(reference, 'data-review-evidence-reference'));
        if (summaryOnly) panel.replaceChildren();
        restoreFocus(status.querySelector('button'));
      } else {
        panel.replaceChildren(el('p', { text: 'Review status unavailable.', attributes: { role: 'alert' } }),
          button('Reload review status', () => load()));
      }
    }
  }
  details.addEventListener('toggle', () => { if (details.open && !continuationRetry) void load(); });
  void load(undefined, undefined, true);
  return group;
}

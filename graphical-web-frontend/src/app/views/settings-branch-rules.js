import { branchDeletionOffer, canDeleteMergedBranch } from '../repository-branch-creation.js';
import { branchRules } from './branch-rules.js';
import { appendViewChildren, createViewElement } from './shell-components.js';

function webDeletionStatus(branch, main, offer) {
  if (branch.ref === main.fullRefName) return 'The current default is protected from web deletion.';
  if (branch.policy.directPush === 'blocked') return 'The profile blocks web deletion.';
  if (!offer?.names?.has(branch.label)) return 'Current repository access does not offer web deletion.';
  if (canDeleteMergedBranch(branch, main, offer)) return 'Merged deletion is available in Branches.';
  if (branch.divergence?.status === 'exact' && Number.isSafeInteger(branch.divergence.ahead)
    && branch.divergence.ahead > 0) return 'Git shows commits outside the current default.';
  if (branch.divergence?.status === 'unrelated') return 'Git shows unrelated histories.';
  return 'Git ancestry is unavailable for web deletion.';
}

export function createSettingsBranchRules(state, window, main) {
  const status = state.branchInventory.representation.branchPolicy;
  const section = createViewElement('section', { attributes: {
    'data-settings-branch-rules': '', 'aria-labelledby': 'settings-branch-rules-title',
  } });
  section.append(createViewElement('h3', { text: 'Branch rules', attributes: { id: 'settings-branch-rules-title' } }));
  if (status !== 'profile-applied') {
    const text = status === 'no-profile' ? 'This repository has no Governance profile.' : 'Branch rules unavailable.';
    return appendViewChildren(section, createViewElement('p', { text, attributes: { 'data-settings-branch-policy-status': '' } }));
  }

  if (!window.options.length) return appendViewChildren(section, createViewElement('p', { text: 'No branches in this window.' }));
  const offer = branchDeletionOffer(state);
  const list = createViewElement('ul', { className: 'settings-branch-rules-list' });
  for (const branch of window.options) {
    const rule = branchRules(branch.policy);
    const details = createViewElement('details', { attributes: { 'data-settings-branch-rule': branch.ref } });
    appendViewChildren(details, createViewElement('summary', { text: branch.label }));
    if (rule) {
      appendViewChildren(details, rule.map(text => createViewElement('p', { text })),
        branch.policy.pullRequestMerge == null ? createViewElement('p', { text: 'Pull request merge rule is undeclared.' }) : null,
        createViewElement('p', { text: webDeletionStatus(branch, main, offer) }));
    } else {
      details.append(createViewElement('p', { text: 'Branch rules unavailable.' }));
    }
    list.append(appendViewChildren(createViewElement('li'), details));
  }
  return appendViewChildren(section, list, createViewElement('p', {
    text: 'Separate force-update and deletion rules are unspecified.',
  }));
}

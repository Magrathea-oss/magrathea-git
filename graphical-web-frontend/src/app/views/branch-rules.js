const MERGE_STRATEGY = {
  'merge-commit': 'Merge commit', squash: 'Squash', rebase: 'Rebase', 'fast-forward-only': 'Fast-forward only',
};

export function branchRules(policy) {
  if (!['blocked', 'permitted'].includes(policy?.directPush)) return null;
  const push = policy.directPush === 'blocked' ? 'Direct push blocked by policy.' : 'Direct push permitted by policy.';
  const merge = policy.pullRequestMerge;
  if (merge == null) return [push];
  if (![merge.requiredApprovals, merge.requiredChecks].every(count => Number.isSafeInteger(count) && count >= 0)
    || !Array.isArray(merge.strategies) || !merge.strategies.length
    || !merge.strategies.every(strategy => Object.hasOwn(MERGE_STRATEGY, strategy))) return null;
  const plural = (count, noun) => `${count} ${noun}${count === 1 ? '' : 's'}`;
  return [push, `Pull request merge requires ${plural(merge.requiredApprovals, 'approval')} and ${plural(merge.requiredChecks, 'required check')}.`,
    `Available merge strategies are ${merge.strategies.map(strategy => MERGE_STRATEGY[strategy]).join(', ')}.`];
}

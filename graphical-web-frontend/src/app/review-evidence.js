import { conversationResource } from './review-conversation.js';
import { isRecordedCommit } from './review-opening.js';

export function evidenceResource(detail, collection) {
  return reviewChildResource(detail, collection, 'evidence', 'urn:magrathea-git:rel:review-evidence');
}

export function reviewChecksResource(detail, collection) {
  return reviewChildResource(detail, collection, 'checks', 'urn:magrathea-git:rel:review-checks');
}

function reviewChildResource(detail, collection, child, relation) {
  const conversation = conversationResource(detail, collection);
  const link = detail?._links?.[relation]?.href;
  if (!conversation || typeof link !== 'string' || !link.trim()) return null;
  try {
    const url = new URL(child, conversation);
    return new URL(link, conversation).href === url.href ? url : null;
  } catch { return null; }
}

function matchesPageLink(href, resource, cursor) {
  if (typeof href !== 'string') return false;
  try {
    const target = new URL(href, resource);
    if (target.origin !== resource.origin || target.pathname !== resource.pathname || target.hash || target.username || target.password) return false;
    if (!cursor) return !target.search;
    return target.searchParams.size === 2 && target.searchParams.get('afterKind') === cursor.kind
      && target.searchParams.get('afterName') === cursor.name;
  } catch { return false; }
}

const unavailableRequirements = { state: 'UNAVAILABLE' };
const noticeStates = ['NO_POLICY', 'UNAVAILABLE', 'NO_RULE', 'UNDECLARED_TARGET', 'CLOSED', 'MERGED', 'REVISION_UNAVAILABLE'];
const checkStates = ['SUCCESS', 'PENDING', 'FAILURE', 'MISSING', 'STALE', 'UNVERIFIED'];

export function reviewRequirements(raw, current) {
  if (!raw || typeof raw !== 'object') return unavailableRequirements;
  const policy = raw.policy;
  if (policy != null && (!isRecordedCommit(policy.commit) || !Number.isSafeInteger(policy.bindingRevision) || policy.bindingRevision < 1
      || typeof policy.family !== 'string' || !policy.family.trim() || typeof policy.version !== 'string' || !policy.version.trim())) return unavailableRequirements;
  if (noticeStates.includes(raw.state)) {
    if (['NO_RULE', 'UNDECLARED_TARGET', 'REVISION_UNAVAILABLE'].includes(raw.state) && !policy) return unavailableRequirements;
    if (raw.state === 'NO_POLICY' && policy) return unavailableRequirements;
    return { state: raw.state, policy };
  }
  if (!['MET', 'OUTSTANDING'].includes(raw.state) || !current || !policy || !Array.isArray(raw.checks)
      || !Number.isSafeInteger(raw.minimumApprovals) || raw.minimumApprovals < 0
      || !Number.isSafeInteger(raw.currentApprovals) || raw.currentApprovals < 0) return unavailableRequirements;
  const names = new Set();
  for (const check of raw.checks) {
    if (typeof check?.name !== 'string' || !check.name.trim() || names.has(check.name) || !checkStates.includes(check.status)) return unavailableRequirements;
    names.add(check.name);
  }
  const complete = raw.currentApprovals >= raw.minimumApprovals && raw.checks.every(check => check.status === 'SUCCESS');
  return (raw.state === 'MET') === complete ? raw : unavailableRequirements;
}

const mergeStrategies = new Set(['MERGE_COMMIT', 'SQUASH', 'REBASE', 'FAST_FORWARD_ONLY']);
const gitOutcomes = new Set(['CLEAN', 'CONFLICT', 'ALREADY_INCLUDED', 'UNRELATED', 'LIMIT_EXCEEDED', 'UNAVAILABLE']);

function mergeAssessment(raw, requirements) {
  if (!raw || !['MET', 'OUTSTANDING', 'REVISION_UNAVAILABLE'].includes(requirements.state) || typeof raw.actorMayMerge !== 'boolean'
      || !Array.isArray(raw.strategies) || !raw.strategies.length || raw.strategies.some(s => !mergeStrategies.has(s))
      || new Set(raw.strategies).size !== raw.strategies.length) return null;
  const checked = raw.actorMayMerge && raw.strategies.includes('MERGE_COMMIT');
  if (checked ? !gitOutcomes.has(raw.git) : raw.git !== 'NOT_CHECKED') return null;
  if (checked && requirements.state === 'REVISION_UNAVAILABLE' && raw.git !== 'UNAVAILABLE') return null;
  const { conflictPaths, conflictsTruncated } = raw;
  if (conflictPaths !== undefined || conflictsTruncated !== undefined) {
    if (raw.git !== 'CONFLICT' || typeof conflictsTruncated !== 'boolean' || !Array.isArray(conflictPaths)
      || conflictPaths.length > 32 || (!conflictPaths.length && !conflictsTruncated)) return null;
    const utf8 = new TextEncoder();
    if (new Set(conflictPaths).size !== conflictPaths.length
      || conflictPaths.some(path => typeof path !== 'string' || !path || path.includes('\0') || utf8.encode(path).length > 4096)) return null;
  }
  return raw;
}

export function reviewEvidencePage(page, route, resource, after) {
  if (!page || page.repositoryId !== route.repositoryId || page.pullRequestId !== route.pullRequestId
      || page.after?.kind !== after?.kind || page.after?.name !== after?.name || !matchesPageLink(page._links?.self?.href, resource, after)
      || !Array.isArray(page.items) || page.items.length > 25) return null;
  const current = page.current;
  if (current != null && (!isRecordedCommit(current.source) || !isRecordedCommit(current.target))) return null;
  const previousApproval = page.previousApproval;
  if (previousApproval != null && (!current || !isRecordedCommit(previousApproval.source) || !isRecordedCommit(previousApproval.target)
    || page.viewerApprovedCurrentRevision === true
    || (current.source === previousApproval.source && current.target === previousApproval.target))) return null;
  const seen = new Set();
  for (const row of page.items) {
    if (typeof row?.name !== 'string' || !row.name || !['CURRENT','STALE','UNAVAILABLE','UNVERIFIED'].includes(row.validity)) return null;
    if (row.kind === 'APPROVAL' ? row.status !== 'APPROVED'
      : row.kind !== 'CHECK' || !['SUCCESS','FAILURE','PENDING'].includes(row.status)) return null;
    if (row.validity === 'CURRENT' && (!current || row.source !== current.source || (row.kind === 'APPROVAL' && row.target !== current.target))) return null;
    const key = row.kind + '/' + row.name;
    if (seen.has(key)) return null;
    seen.add(key);
  }
  const approve = page._links?.['urn:magrathea-git:rel:approve-revision'];
  if (approve !== undefined && (!current || approve?.href !== resource.href + '/approval')) return null;
  const next = page._links?.next;
  const last = page.items.at(-1);
  if (next !== undefined && (page.items.length !== 25 || !matchesPageLink(next?.href, resource, last))) return null;
  const requirements = reviewRequirements(page.requirements, current);
  const reportableNames = new Set(Array.isArray(page.reportableRequiredChecks) ? page.reportableRequiredChecks : []);
  const names = requirements.checks?.map(check => check.name).filter(name => reportableNames.has(name)) ?? [];
  const localCheckReport = current && names.length
    ? { repositoryId: route.repositoryId, pullRequestId: route.pullRequestId, source: current.source, names } : null;
  const assessment = mergeAssessment(page.mergeAssessment, requirements);
  const link = page._links?.['urn:magrathea-git:rel:merge-pull-request']?.href;
  const policy = requirements.policy;
  const pending = page.pendingMerge;
  const recover = !['CLOSED', 'MERGED', 'NO_POLICY'].includes(requirements.state) && link === new URL('merge', resource).href && pending?.strategy === 'MERGE_COMMIT'
    && isRecordedCommit(pending.source) && isRecordedCommit(pending.target)
    && Number.isSafeInteger(pending.bindingRevision) && pending.bindingRevision > 0
    && /^sha256:[a-f0-9]{64}$/.test(pending.semanticHash)
    ? { href: link, submission: { source: pending.source, target: pending.target, bindingRevision: pending.bindingRevision,
      semanticHash: pending.semanticHash, strategy: pending.strategy } } : undefined;
  const merge = !pending && link === new URL('merge', resource).href && requirements.state === 'MET' && assessment?.actorMayMerge
    && assessment.git === 'CLEAN' && assessment.strategies.includes('MERGE_COMMIT') && /^sha256:[a-f0-9]{64}$/.test(policy?.semanticHash)
    ? { href: link, submission: { source: current.source, target: current.target, bindingRevision: policy.bindingRevision,
      semanticHash: policy.semanticHash, strategy: 'MERGE_COMMIT' } } : undefined;
  return { current, previousApproval, viewerApprovedCurrentRevision: current != null && page.viewerApprovedCurrentRevision === true,
    requirements, localCheckReport, merge, recover, mergeAssessment: assessment, items: page.items, approve: approve?.href,
    next: next && { kind: last.kind, name: last.name } };
}

export function matchesApproval(receipt, route, revision) {
  return receipt?.repositoryId === route.repositoryId && receipt.pullRequestId === route.pullRequestId
    && isRecordedCommit(revision.source) && isRecordedCommit(revision.target)
    && receipt.revision?.source === revision.source && receipt.revision?.target === revision.target
    && typeof receipt.reviewer === 'string' && receipt.reviewer.length > 0;
}


export function matchesMergeReceipt(receipt, route, submission, targetRef) {
  return receipt?.repositoryId === route.repositoryId && receipt.pullRequestId === route.pullRequestId
    && typeof targetRef === 'string' && receipt.targetRef === targetRef && receipt.newObjectId !== submission.target
    && receipt.oldObjectId === submission.target && isRecordedCommit(receipt.newObjectId)
    && Array.isArray(receipt.parentObjectIds) && receipt.parentObjectIds.length === 2
    && receipt.parentObjectIds[0] === submission.target && receipt.parentObjectIds[1] === submission.source
    && receipt.bindingRevision === submission.bindingRevision && receipt.semanticHash === submission.semanticHash
    && receipt.strategy === submission.strategy;
}

// Presentation projection of one authorized, bounded ref-discovery response.
// Names describe current refs; only commit object IDs select immutable content.
const COMMIT_ID = /^[0-9a-f]{40}$/u;
export const BRANCH_ACTIVITY_TEMPLATE_SUFFIX = '{?branchLimit,q,activity,cursor,activityAsOf}';
export const BRANCH_INTEGRATION_TEMPLATE_SUFFIX = '{?branchLimit,q,activity,cursor,activityAsOf,integration}';
export const BRANCH_INTEGRATION_FILTERS = ['all', 'merged', 'unmerged'];
const BRANCH_NAME_TEMPLATE_SUFFIX = '{?branchLimit,q,cursor}';
export const BRANCH_ACTIVITY_FILTERS = ['all', 'active', 'stale'];
export const TAG_ORDER_TEMPLATE_SUFFIX = '{?tagLimit,q,cursor,order}';
export const TAG_REACHABILITY_TEMPLATE_SUFFIX = '{?tagLimit,q,cursor,order,mergedInto}';
export const TAG_EXACT_OBJECT_TEMPLATE_SUFFIX = '{?tagLimit,q,cursor,order,mergedInto,pointsAt}';
const TAG_NAME_TEMPLATE_SUFFIX = '{?tagLimit,q,cursor}';
const UTC_DAY = /^[0-9]{4}-[0-9]{2}-[0-9]{2}$/u;

export function branchActivityDate(value) {
  if (typeof value !== 'string' || !UTC_DAY.test(value)) return false;
  const date = new Date(value);
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

export function branchInventoryTemplateSuffix(template) {
  if (typeof template !== 'string') return null;
  return [BRANCH_INTEGRATION_TEMPLATE_SUFFIX, BRANCH_ACTIVITY_TEMPLATE_SUFFIX, BRANCH_NAME_TEMPLATE_SUFFIX]
    .find(suffix => template.endsWith(suffix)) ?? null;
}

export function tagInventoryTemplateSuffix(template) {
  if (typeof template !== 'string') return null;
  return [TAG_EXACT_OBJECT_TEMPLATE_SUFFIX, TAG_REACHABILITY_TEMPLATE_SUFFIX, TAG_ORDER_TEMPLATE_SUFFIX, TAG_NAME_TEMPLATE_SUFFIX]
    .find(suffix => template.endsWith(suffix)) ?? null;
}

export function repositoryRevisions(repository, envelope, query, scope = 'combined') {
  const snapshot = envelope?.representation;
  if (envelope?.loading || envelope?.offline || !snapshot
    || snapshot.repositoryId !== repository?.repositoryId
    || snapshot.canonicalPath !== repository?.canonicalPath || snapshot.query !== query) return null;
  const branchActivity = scope === 'branches' ? snapshot.activity : undefined;
  if (scope === 'branches' && ((envelope.activity ?? 'all') !== (branchActivity ?? 'all')
    || (branchActivity != null && (!BRANCH_ACTIVITY_FILTERS.includes(branchActivity)
      || !branchActivityDate(snapshot.activityAsOf))))) return null;
  const integration = snapshot.integration ?? 'all';
  if (scope === 'branches' && (!BRANCH_INTEGRATION_FILTERS.includes(integration)
    || (envelope.integration ?? 'all') !== integration)) return null;
  if (scope === 'tags' && (envelope.order ?? 'name') !== (snapshot.order ?? 'name')) return null;
  const seen = new Set();
  const groups = [];
  const windows = [];
  if (scope !== 'tags') windows.push(['branches', 'refs/heads/']);
  if (scope !== 'branches') windows.push(['tags', 'refs/tags/']);
  for (const [name, prefix] of windows) {
    const page = snapshot[name];
    if (!Number.isInteger(page?.limit) || page.limit < 1 || page.limit > 64
      || !Array.isArray(page.items) || page.items.length > page.limit
      || typeof page.hasMore !== 'boolean') return null;
    const options = [];
    for (const item of page.items) {
      if (typeof item?.fullRefName !== 'string' || !item.fullRefName.startsWith(prefix)
        || item.shortName !== item.fullRefName.slice(prefix.length) || !item.shortName
        || seen.has(item.fullRefName) || (query != null && !item.shortName.includes(query))) return null;
      seen.add(item.fullRefName);
      const tag = name === 'tags';
      if (tag && (!['annotated', 'lightweight'].includes(item.form)
        || !['commit', 'tree', 'blob'].includes(item.peeledType))) return null;
      const commitId = tag ? item.fullPeeledOid : item.fullCommitOid;
      if (typeof commitId !== 'string' || !COMMIT_ID.test(commitId)) return null;
      const selectable = !tag || item.peeledType === 'commit';
      const option = {
        ref: item.fullRefName, commitId, selectable,
        label: tag ? `${item.shortName} · ${item.form}${selectable ? '' : ` · ${item.peeledType} (unavailable)`}`
          : item.shortName,
      };
      if (scope === 'branches') {
        option.divergence = item.divergence;
        if (snapshot.branchPolicy === 'profile-applied') option.policy = item.policy;
        if (branchActivity != null) {
          const label = item.activity?.status;
          const date = item.activity?.committedAt;
          if (!['active', 'stale', 'unavailable'].includes(label)
            || (label === 'unavailable' ? date != null : typeof date !== 'string' || !Number.isFinite(Date.parse(date)))
            || (branchActivity !== 'all' && (label !== branchActivity || item.fullRefName === snapshot.defaultBranch?.fullRefName))) return null;
          option.activity = item.activity;
        }
      }
      if (scope === 'tags') {
        const annotated = item.form === 'annotated';
        if (typeof item.fullDirectOid !== 'string' || !COMMIT_ID.test(item.fullDirectOid)) return null;
        if (annotated) {
          if (typeof item.annotation?.message !== 'string') return null;
          const taggedAt = item.annotation.taggedAt;
          if (taggedAt != null && (typeof taggedAt !== 'string' || !Number.isFinite(Date.parse(taggedAt)))) return null;
          const signaturePresent = item.annotation.signaturePresent;
          if (signaturePresent != null && typeof signaturePresent !== 'boolean') return null;
        } else if (item.annotation != null || item.fullDirectOid !== commitId) return null;
        Object.assign(option, {
          annotation: item.annotation, targetType: item.peeledType, directOid: item.fullDirectOid,
          name: item.shortName, form: item.form,
        });
        if (item.governedDeleteAvailable === true) option.governedDeleteAvailable = true;
        if (snapshot.tagPolicy === 'profile-applied') {
          if (!['blocked', 'permitted'].includes(item.policy?.directPush)) return null;
          option.directPush = item.policy.directPush;
        }
      }
      options.push(option);
    }
    groups.push({ name, options, truncated: page.hasMore, limit: page.limit });
  }
  return groups;
}

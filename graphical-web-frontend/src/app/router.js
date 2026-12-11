import { branchCreationResource, branchDeletionResource, canDeleteMergedBranch, defaultBranchChangeResource } from './repository-branch-creation.js';
import { validateTagAudit } from './repository-tag-audit.js';
import { annotatedTagResource, deleteTagResource, governedDeleteResource, lightweightTagResource, tagAuditResource } from './repository-tag-mutations.js';
import { entryFileReadHref, exactEntryReadHref, fileBrowseTemplate, fileDownloadTemplate, fileRawTemplate, fileTemplate,
  linkedEntryReadHref, linkedEntryResource, rawFileHref,
  selectedCommitMailboxPatch, selectedCommitPatch, selectedSourceArchive, selectedTagSourceArchive, sourceArchiveTemplate, submoduleBrowseTemplate } from './file-download.js';
import { reviewersPage, reviewersResource } from './reviewers.js';
import { evidenceResource, reviewChecksResource, reviewEvidencePage } from './review-evidence.js';
import { closeReviewResource } from './review-closing.js';
import { threadResource, threadPage } from './review-threads.js';
import { reviewCurrentLocation, reviewFileLocationResource, reviewFilesResource, reviewFilesPage, reviewFilesUrl,
  reviewPatchSummaryUrl, reviewPatchUrl } from './review-files.js';
import { reviewCommitsResource, reviewCommitsPage, reviewCommitsUrl } from './review-commits.js';
import { reviewOpeningHref } from './review-opening.js';
import { conversationResource, conversationPage, commentSubmissionResource } from './review-conversation.js';
import { fileLineHref, sourceLines } from './source-lines.js';
import { fileChangeSelection, fileUploadOperation, hasFileDestinationPath, newFileOperation } from './repository-file-edit.js';
import { decodeBase64Utf8, selectProjectDescriptionCandidate } from './repository-code-overview.js';
import { repositoryOnboarding } from './repository-onboarding.js';
import { repositoryStatistics } from './repository-statistics.js';
import { languageMeasurement } from './repository-languages.js';
import { pushActivityPage } from './push-activity.js';
import { reviewActivityPage } from './review-activity.js';
import { BRANCH_ACTIVITY_FILTERS, BRANCH_INTEGRATION_FILTERS, branchActivityDate, repositoryRevisions } from './repository-revisions.js';
import { branchReviewPage, branchReviewTemplate } from './branch-pull-requests.js';
import { commitReviewLink, commitReviewPage } from './commit-pull-requests.js';
import { commitContainmentLink, commitContainmentPage } from './commit-containment.js';
import { supportsCommitDetailFilePages } from './hal-client.js';
import { mergeCombinedDiffLink, mergeCombinedDiffResult } from './commit-merge-diff.js';
import { fileReviewLink, fileReviewPage, fileReviewRequest } from './file-pull-requests.js';
import {
  projectBreadcrumbLabels,
  projectGroupLocalLabel,
  projectRepositoryLocalName,
} from './local-label-projection.js';
import { format, isRepositoryActivityRoute, isRepositoryAnalyticsRoute, isRepositoryCodeOverview, parse } from './route-codec.js';
import { nextReviewPage, reviewCollectionHref } from './pull-request-page.js';
import { canRetryRepositoryRead, repositoryReadIssue } from './repository-read-problem.js';

// router.js — canonical browser-location orchestration over live HAL resources.
// Browser-facing hashes contain stable identity only. Network requests continue
// to use HAL relations and the existing HAL client boundary.

const REPOSITORIES_NAVIGATION_REL = 'urn:magrathea-git:rel:repositories-navigation';
const CREATE_ROOT_GROUP_REL = 'urn:magrathea-git:rel:create-root-group';
const CREATE_SUBGROUP_REL = 'urn:magrathea-git:rel:create-subgroup';
const CREATE_REPOSITORY_REL = 'urn:magrathea-git:rel:create-repository';
const CODE_TREE_REL = 'urn:magrathea-git:rel:code-tree';
const COMMITS_REL = 'urn:magrathea-git:rel:commits';
const PULL_REQUESTS_REL = 'urn:magrathea-git:rel:pull-requests';
const REFS_REL = 'urn:magrathea-git:rel:repository-refs';
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/u;
const MAX_GROUP_ANCESTORS = 32;

function nonBlankString(value) {
  if (typeof value !== 'string') return null;
  const normalized = value.trim();
  return normalized === '' ? null : normalized;
}

function canonicalUuid(value) {
  const candidate = nonBlankString(value);
  return candidate != null && UUID_PATTERN.test(candidate) ? candidate : null;
}

function emptyRootRepresentation() {
  return { groups: [] };
}

function emptyGroupRepresentation(groupHref, groupId = null) {
  const representation = { children: [] };
  if (groupId != null) representation.groupId = groupId;
  if (nonBlankString(groupHref) != null) {
    representation._links = { self: { href: groupHref } };
  }
  return representation;
}

// advertisedHref — the exact href advertised for a HAL rel, or null when the
// current representation advertises no usable affordance.
function advertisedHref(representation, rel) {
  const links = representation?._links;
  if (!Object.prototype.hasOwnProperty.call(links ?? {}, rel)) return null;
  const advertised = links[rel];
  const candidates = Array.isArray(advertised) ? advertised : [advertised];
  const link = candidates.find((candidate) => nonBlankString(candidate?.href) != null);
  return link?.href ?? null;
}

// This relation addresses one already-known review; it does not authorize listing.
export function individualReviewBase(repository) {
  const link = repository?._links?.['urn:magrathea-git:rel:pull-request-detail'];
  const suffix = '{/pullRequestId}';
  if (link?.templated !== true || typeof link.href !== 'string' || !link.href.endsWith(suffix)
      || typeof repository.repositoryId !== 'string') return null;
  try {
    const origin = globalThis.location?.origin ?? 'http://localhost';
    const url = new URL(link.href.slice(0, -suffix.length), origin);
    if (url.origin !== origin || url.username || url.password || url.search || url.hash
        || url.pathname !== `/api/repositories/${repository.repositoryId}/pull-requests`) return null;
    return url.href;
  } catch { return null; }
}

function individualReviewResourceBase(code) {
  return code?.reviewDetailBase ?? code?.pullRequests;
}

export function recoverableReviewCollection(repository) {
  const link = repository?._links?.['urn:magrathea-git:rel:recover-pull-requests'];
  if (typeof link?.href !== 'string' || link.templated !== false
      || typeof repository.repositoryId !== 'string') return null;
  try {
    const origin = globalThis.location?.origin ?? 'http://localhost';
    const url = new URL(link.href, origin);
    if (url.origin !== origin || url.username || url.password || url.search || url.hash
        || url.pathname !== `/api/repositories/${repository.repositoryId}/pull-requests`) return null;
    return url.href;
  } catch { return null; }
}

export function recoverableReviewSearch(repository, base) {
  const link = repository?._links?.['urn:magrathea-git:rel:recover-search-pull-requests'];
  const suffix = '{?state,q,cursor}';
  if (!base || link?.templated !== true || typeof link.href !== 'string' || !link.href.endsWith(suffix)) return null;
  try {
    const url = new URL(link.href.slice(0, -suffix.length), globalThis.location?.origin ?? 'http://localhost');
    return url.href === base && !url.username && !url.password && !url.search && !url.hash ? link.href : null;
  } catch { return null; }
}

function hrefPath(href) {
  const candidate = nonBlankString(href);
  if (candidate == null) return null;
  try {
    return new URL(candidate, 'http://forge.invalid').pathname.replace(/\/$/u, '') || '/';
  } catch {
    return candidate.split(/[?#]/u)[0]?.replace(/\/$/u, '') ?? null;
  }
}

function isGroupsRootHref(href) {
  return hrefPath(href) === '/api/groups';
}

function identityFromApiHref(href, resource) {
  const path = hrefPath(href);
  if (path == null) return null;
  const match = path.match(new RegExp(`^/api/${resource}/([0-9a-f-]+)(?:/.*)?$`, 'u'));
  return canonicalUuid(match?.[1]);
}

function groupIdOf(group) {
  return canonicalUuid(group?.groupId)
    ?? identityFromApiHref(advertisedHref(group, 'self'), 'groups');
}

function repositoryIdOf(repository) {
  return canonicalUuid(repository?.repositoryId)
    ?? identityFromApiHref(advertisedHref(repository, 'self'), 'repositories');
}

function groupApiHref(groupId) {
  return `/api/groups/${groupId}`;
}

function repositoryApiHref(repositoryId) {
  return `/api/repositories/${repositoryId}`;
}

function selectedGroupCanonicalPath(group) {
  return nonBlankString(group?.route) ?? nonBlankString(group?.canonicalRoute);
}

function groupLabelIssue(group, projection = projectGroupLocalLabel(group)) {
  if (projection.status !== 'available') {
    return `Group display label is unavailable (${projection.reason}).`;
  }
  const canonicalPath = selectedGroupCanonicalPath(group);
  if (canonicalPath == null) return null;
  const breadcrumbs = projectBreadcrumbLabels(canonicalPath);
  if (breadcrumbs.status !== 'available'
    || breadcrumbs.labels.at(-1) !== projection.localLabel) {
    return 'Group display label does not match its canonical path.';
  }
  return null;
}

function repositoryLabelIssue(repository, projection = projectRepositoryLocalName(repository)) {
  return projection.status === 'available'
    ? null
    : `Repository display name is unavailable (${projection.reason}).`;
}

function localGroupTitle(group) {
  const projection = projectGroupLocalLabel(group);
  return groupLabelIssue(group, projection) == null
    ? projection.localLabel
    : 'Group label unavailable';
}

function localRepositoryTitle(repository) {
  const projection = projectRepositoryLocalName(repository);
  return projection.status === 'available'
    ? projection.localName
    : 'Repository name unavailable';
}

function combineContextErrors(...messages) {
  const unique = [...new Set(messages.filter((message) => nonBlankString(message) != null))];
  return unique.length === 0 ? null : unique.join(' ');
}

function groupPathLabels(group) {
  const canonicalPath = selectedGroupCanonicalPath(group);
  if (canonicalPath == null) return null;
  const projection = projectBreadcrumbLabels(canonicalPath);
  return projection.status === 'available' ? projection.labels : null;
}

function groupChainIssue(chain) {
  for (let index = 0; index < chain.length; index += 1) {
    const group = chain[index];
    const labelIssue = groupLabelIssue(group);
    if (labelIssue != null) return labelIssue;
    if (index === 0) continue;
    const parentLabels = groupPathLabels(chain[index - 1]);
    const childLabels = groupPathLabels(group);
    if (parentLabels != null && childLabels != null
      && (childLabels.length !== parentLabels.length + 1
        || !parentLabels.every((label, position) => childLabels[position] === label))) {
      return 'Group canonical path does not match its resolved parent context.';
    }
  }
  return null;
}

function repositoryNamespaceIssue(repository, parentGroup) {
  const repositoryProjection = projectRepositoryLocalName(repository);
  if (repositoryProjection.status !== 'available' || parentGroup == null) return null;
  const namespace = repositoryProjection.canonicalContext.owningNamespace;
  if (namespace == null) return null;
  const namespaceProjection = projectBreadcrumbLabels(namespace);
  const parentLabels = groupPathLabels(parentGroup);
  if (namespaceProjection.status !== 'available' || parentLabels == null) return null;
  return namespaceProjection.labels.length === parentLabels.length
    && parentLabels.every((label, index) => namespaceProjection.labels[index] === label)
    ? null
    : 'Repository canonical namespace does not match its resolved parent context.';
}

function descriptorHref(descriptor) {
  if (descriptor == null) return null;
  try {
    return format(descriptor);
  } catch {
    return null;
  }
}

function repositoryRoute(repositoryId, kind = 'repository-code', extra = {}) {
  if (canonicalUuid(repositoryId) == null) return null;
  const descriptor = { kind, repositoryId, ...extra };
  return descriptorHref(descriptor) == null ? null : descriptor;
}

function groupRoute(groupId, after = null) {
  if (canonicalUuid(groupId) == null) return null;
  return { kind: 'group', groupId, ...(after == null ? {} : { after }) };
}

function groupRepositoryPage(href, groupId) {
  if (nonBlankString(href) == null || canonicalUuid(groupId) == null) return null;
  try {
    const origin = globalThis.location?.origin;
    const link = new URL(href, origin ?? 'http://forge.invalid');
    if ((origin && link.origin !== origin) || link.pathname !== groupApiHref(groupId) + '/repositories'
      || link.hash || link.username || link.password) return null;
    const after = link.searchParams.get('after');
    const descriptor = groupRoute(groupId, after);
    if (link.search !== (after == null ? '' : '?after=' + after) || descriptorHref(descriptor) == null) return null;
    return { descriptor, href };
  } catch {
    return null;
  }
}

function fileSearchProjection(candidate, route) {
  const { repositoryId, commitId, term, path: scope, page = 1 } = route;
  if (candidate?.repositoryId !== repositoryId || candidate.commitId !== commitId || candidate.q !== term
      || candidate.path !== scope
      || !Array.isArray(candidate.paths) || candidate.paths.length > 50
      || !['COMPLETE', 'MORE_MATCHES', 'WORK_LIMIT'].includes(candidate.status)
      || new Set(candidate.paths).size !== candidate.paths.length) return null;
  const { previousPage, nextPage } = candidate;
  if (candidate.page !== undefined || page > 1) {
    if (candidate.page !== page || previousPage !== (page > 1 ? page - 1 : undefined)
        || nextPage !== (candidate.status === 'MORE_MATCHES' ? page + 1 : undefined)
        || (page > 1 && (candidate.paths.length === 0 || candidate.status === 'WORK_LIMIT'))
        || (nextPage !== undefined && (nextPage > 200 || candidate.paths.length !== 50))) return null;
  } else if (previousPage !== undefined || nextPage !== undefined) return null;

  const { entries, paths, status } = candidate;
  if (entries !== undefined && (!Array.isArray(entries) || entries.length !== paths.length)) return null;
  const matches = [];
  for (const [index, path] of paths.entries()) {
    if (typeof path !== 'string' || (scope !== undefined && path !== scope && !path.startsWith(scope + '/'))) return null;
    let kind = 'repository-blob';
    let label;
    if (entries !== undefined) {
      const entry = entries[index];
      if (entry?.path !== path) return null;
      const resource = linkedEntryResource(entry.kind);
      if (resource) {
        if (!linkedEntryReadHref(entry, repositoryId, commitId)) return null;
        kind = `repository-${resource}`;
        label = resource === 'symlink' ? 'Symbolic link' : 'Submodule';
      } else if (!['BLOB', 'EXECUTABLE_BLOB'].includes(entry.kind) || !entryFileReadHref(entry, repositoryId, commitId)) {
        return null;
      }
    }
    const href = descriptorHref({ kind, repositoryId, commitId, pathSegments: path.split('/') });
    if (!href) return null;
    matches.push({ path, href, label });
  }
  return { matches, status, previousPage, nextPage };
}

function codeSearchProjection(candidate, route) {
  const { repositoryId, commitId, term, path, match } = route;
  if (candidate?.repositoryId !== repositoryId || candidate.commitId !== commitId || candidate.q !== term
      || candidate.path !== path || candidate.match !== match
      || !Array.isArray(candidate.matches) || candidate.matches.length > 50
      || !['COMPLETE', 'MORE_MATCHES', 'WORK_LIMIT'].includes(candidate.status)
      || (candidate.status === 'MORE_MATCHES' && candidate.matches.length !== 50)) return null;
  const locations = new Set();
  const matches = [];
  for (const row of candidate.matches) {
    if (typeof row?.path !== 'string' || !Number.isSafeInteger(row.line) || row.line < 1
        || (path !== undefined && row.path !== path && !row.path.startsWith(path + '/'))
        || typeof row.preview !== 'string' || [...row.preview].length > 256 || !row.preview.includes(term)) return null;
    const href = descriptorHref({ kind: 'repository-blob', repositoryId, commitId,
      pathSegments: row.path.split('/'), lineStart: row.line });
    if (!href || locations.has(href)) return null;
    locations.add(href);
    matches.push({ path: row.path, line: row.line, preview: row.preview, href });
  }
  return { matches, status: candidate.status };
}

function matchesCommitSearch(page, route) {
  if (!page || ['repositoryId', 'commitId', 'author', 'message', 'since', 'until', 'traversal', 'cursor', 'path',
    'changedText', 'patchPattern', 'changedObject', 'commitType', 'excludeCommit', 'pathHistory']
    .some(key => page[key] !== route[key])
      || page.ancestryPath !== (route.ancestryPath === 'true' ? true : undefined)
      || !Array.isArray(page.commits) || page.commits.length > 16
      || !['COMPLETE', 'MORE', 'LIMIT_REACHED'].includes(page.status)) return false;
  if (page.status === 'MORE') {
    if (!page.nextCursor || page.nextCursor === route.cursor || !descriptorHref({ ...route, cursor: page.nextCursor })) return false;
  } else if (page.nextCursor != null) return false;
  const oid = value => typeof value === 'string' && /^[0-9a-f]{40}$/u.test(value);
  return page.commits.every(commit => oid(commit?.objectId) && commit.objectId !== route.excludeCommit
    && Array.isArray(commit.parents) && commit.parents.every(oid)
    && (route.commitType === undefined || (commit.parents.length > 1) === (route.commitType === 'merges')))
    && new Set(page.commits.map(commit => commit.objectId)).size === page.commits.length;
}

function matchesBlame(page, route) {
  const { repositoryId, commitId, pathSegments, start, mode, movement, whitespace, traversal } = route;
  if (page?.repositoryId !== repositoryId || page.commitId !== commitId || page.path !== pathSegments.join('/')
      || page.start !== start || page.mode !== mode || page.movement !== movement || page.whitespace !== whitespace
      || page.traversal !== traversal || !Array.isArray(page.lines)) return false;
  if (page.status !== 'TEXT') return ['BINARY', 'TOO_LARGE', 'INVALID_IGNORE_FILE', 'WORK_LIMIT'].includes(page.status)
    && page.lines.length === 0 && page.nextStart == null && page.totalLines == null;
  const total = page.totalLines;
  if (!Number.isSafeInteger(total) || total < 0 || total > 16384 || start > Math.max(1, total)
      || page.lines.length !== Math.min(64, total - start + 1)
      || page.nextStart !== (total - start >= 64 ? start + 64 : undefined)) return false;
  const validFile = (id, path) => typeof path === 'string' && descriptorHref({
    kind: 'repository-blob', repositoryId, commitId: id, pathSegments: path.split('/'),
  }) != null;
  return page.lines.every((row, index) => row?.number === start + index && typeof row.text === 'string'
    && Number.isSafeInteger(row.sourceLine) && row.sourceLine > 0 && validFile(row.objectId, row.sourcePath)
    && typeof row.ignored === 'boolean' && typeof row.unblamable === 'boolean'
    && (row.previous == null || validFile(row.previous.objectId, row.previous.path)));
}

function matchesFileHistory(page, route) {
  const { repositoryId, commitId, pathSegments, since, until, cursor, traversal } = route;
  if (page?.repositoryId !== repositoryId || page.commitId !== commitId || page.path !== pathSegments.join('/')
    || page.since !== since || page.until !== until || page.cursor !== cursor || page.traversal !== traversal
    || !Array.isArray(page.entries) || page.entries.length > 16
    || !['COMPLETE', 'MORE', 'LIMIT_REACHED'].includes(page.status)) return false;
  if (page.status === 'MORE') {
    if (!page.nextCursor || page.nextCursor === cursor || !descriptorHref({ ...route, cursor: page.nextCursor })) return false;
  } else if (page.nextCursor != null) return false;
  return page.entries.every(entry => {
    if (typeof entry?.path !== 'string' || !['ADD', 'MODIFY', 'DELETE', 'RENAME', 'MERGE'].includes(entry.change)) return false;
    if (entry.blobId != null && !/^[0-9a-f]{40}$/u.test(entry.blobId)) return false;
    return descriptorHref({ kind: 'repository-blob', repositoryId, commitId: entry.commit?.objectId,
      pathSegments: entry.path.split('/') }) != null;
  });
}

function routeSection(descriptor) {
  switch (descriptor?.kind) {
    case 'repository-compare':
    case 'repository-commits':
    case 'repository-revision-commits':
    case 'repository-revision-graph':
    case 'repository-commit':
      return 'commits';
    case 'repository-review-conversation':
    case 'repository-pull-requests':
    case 'repository-pull-request':
      return 'pull-requests';
    default:
      return 'code';
  }
}

function hasLanguagesPanel(route) {
  return isRepositoryCodeOverview(route) || isRepositoryAnalyticsRoute(route);
}

function matchesCommitAuthors(report, route) {
  if (report?.repositoryId !== route.repositoryId || report.commitId !== route.commitId
    || typeof report.computedAt !== 'string' || !Number.isFinite(Date.parse(report.computedAt))
    || report.windowLimit !== 128 || !Number.isInteger(report.sampledCommits)
    || report.sampledCommits < 1 || report.sampledCommits > report.windowLimit
    || typeof report.moreHistory !== 'boolean' || (report.moreHistory && report.sampledCommits !== report.windowLimit)
    || !Number.isInteger(report.unattributedCommits) || report.unattributedCommits < 0
    || !Array.isArray(report.authors) || report.authors.length > report.sampledCommits) return false;
  const names = new Set();
  let total = report.unattributedCommits;
  for (const row of report.authors) {
    if (typeof row?.name !== 'string' || !row.name.trim() || names.has(row.name)
      || !Number.isInteger(row.commits) || row.commits < 1 || row.commits > report.sampledCommits) return false;
    names.add(row.name);
    total += row.commits;
  }
  return total === report.sampledCommits;
}

function matchesWeeklyActivity(activity, report) {
  if (!Array.isArray(activity?.weeks) || activity.weeks.length !== 12 || !activity.outside) return false;
  const dates = new Set();
  for (const week of activity.weeks) {
    if (typeof week?.weekStart !== 'string' || !/^(?:\d{4}|[+-]\d{4,9})-\d{2}-\d{2}$/u.test(week.weekStart)
      || dates.has(week.weekStart)) return false;
    dates.add(week.weekStart);
  }
  const sums = Array(report.authors.length).fill(0);
  let total = 0;
  for (const bucket of [...activity.weeks, activity.outside]) {
    if (!Number.isInteger(bucket.totalCommits) || bucket.totalCommits < 0 || bucket.totalCommits > report.sampledCommits
      || !Array.isArray(bucket.authorCommits) || bucket.authorCommits.length !== sums.length) return false;
    let attributed = 0;
    for (const [index, count] of bucket.authorCommits.entries()) {
      if (!Number.isInteger(count) || count < 0 || count > bucket.totalCommits) return false;
      sums[index] += count;
      attributed += count;
    }
    if (attributed > bucket.totalCommits) return false;
    total += bucket.totalCommits;
  }
  return total === report.sampledCommits && sums.every((count, index) => count === report.authors[index].commits);
}

function historyCursorFor(route) {
  if (route?.kind === 'repository-revision-commits' || route?.kind === 'repository-revision-graph') return route.cursor;
  return undefined;
}

function comparisonPageMatches(value, expectedPage, side) {
  if (value.commitPage !== expectedPage || !Array.isArray(value.commits)) return false;
  if ((value.commitSide ?? 'head') !== side) return false;
  const count = side === 'base' ? value.behind : value.ahead;
  const previous = expectedPage > 1 ? expectedPage - 1 : undefined;
  if (count == null) {
    return expectedPage === 1 && value.commits.length === 0 && value.previousCommitPage == null && value.nextCommitPage == null;
  }
  const remaining = count - (expectedPage - 1) * 32;
  const next = remaining > 32 ? expectedPage + 1 : undefined;
  return Number.isInteger(count) && count <= 2048 && remaining >= (expectedPage > 1 ? 1 : 0)
    && value.commits.length === Math.min(remaining, 32) && value.previousCommitPage === previous && value.nextCommitPage === next;
}

function comparisonPatchEquivalenceMatches(value, selection) {
  const marks = value.patchEquivalence;
  if (selection === undefined) return marks === undefined;
  if (!marks || !Array.isArray(marks.commits) || marks.commits.length > value.commits.length) return false;
  if (marks.status !== 'AVAILABLE') {
    return ['LIMIT_EXCEEDED', 'UNAVAILABLE'].includes(marks.status) && marks.commits.length === 0;
  }
  const ordered = value.commits.map(commit => commit?.objectId).filter(oid => marks.commits.includes(oid));
  return marks.commits.length === ordered.length && marks.commits.every((oid, index) => typeof oid === 'string'
    && /^[0-9a-f]{40}$/u.test(oid) && oid === ordered[index]) && new Set(marks.commits).size === marks.commits.length;
}

function comparisonAncestorMatches(value, method, base, ancestor) {
  const choices = value.mergeBases;
  if (choices !== undefined && (value.graphStatus !== 'MULTIPLE_BASES' || value.mergeBase !== undefined
    || !Array.isArray(choices) || choices.length < 2 || choices.length > 2048
    || !choices.every(oid => typeof oid === 'string' && /^[0-9a-f]{40}$/u.test(oid))
    || new Set(choices).size !== choices.length)) return false;
  if (value.ancestor !== ancestor) return false;
  if (ancestor !== undefined && method !== 'merge-base') return false;
  if (ancestor !== undefined && value.mergeBase !== ancestor && !choices?.includes(ancestor)) return false;
  return value.diffBase === (method === 'direct' ? base : ancestor ?? value.mergeBase);
}

function comparisonFilesMatch(value, expectedPage, hasBase = value.diffBase != null) {
  if (value.filePage !== expectedPage || !Array.isArray(value.changes) || value.changes.length > 32
    || typeof value.fileTraversalLimited !== 'boolean') return false;
  const stats = value.patchLineStats;
  if (stats !== undefined && (!stats || !hasBase || value.fileTraversalLimited || typeof value.downloadPatch !== 'string'
    || !Number.isSafeInteger(stats.additions) || stats.additions < 0
    || !Number.isSafeInteger(stats.deletions) || stats.deletions < 0)) return false;
  const previous = expectedPage > 1 ? expectedPage - 1 : undefined;
  if (value.previousFilePage !== previous || (expectedPage > 1 && value.changes.length === 0)) return false;
  if (!hasBase) {
    return expectedPage === 1 && value.changes.length === 0 && !value.fileTraversalLimited
      && value.changedFilesTotal == null && value.nextFilePage == null;
  }
  if (value.fileTraversalLimited) {
    return value.changedFilesTotal == null && (value.nextFilePage == null
      || (value.changes.length === 32 && expectedPage < 128 && value.nextFilePage === expectedPage + 1));
  }
  const remaining = value.changedFilesTotal - (expectedPage - 1) * 32;
  return Number.isInteger(value.changedFilesTotal) && value.changedFilesTotal <= 4096 && remaining >= 0
    && value.changes.length === Math.min(remaining, 32)
    && value.nextFilePage === (remaining > 32 ? expectedPage + 1 : undefined);
}

function withRoute(state, descriptor) {
  return {
    ...state,
    route: descriptor ?? null,
    routeHref: descriptorHref(descriptor),
  };
}

function rootCrumb() {
  return {
    title: 'Groups',
    kind: 'groups',
    href: '#/groups',
    resourceHref: '/api/groups',
  };
}

function groupCrumb(group) {
  const groupId = groupIdOf(group);
  const descriptor = groupRoute(groupId);
  return {
    title: localGroupTitle(group),
    kind: 'group',
    groupId,
    href: descriptorHref(descriptor),
    resourceHref: advertisedHref(group, 'self') ?? (groupId == null ? null : groupApiHref(groupId)),
    representation: group,
  };
}

function repositoryCrumb(repository, descriptor) {
  const repositoryId = repositoryIdOf(repository);
  const resolvedDescriptor = descriptor
    ?? repositoryRoute(repositoryId, 'repository-code');
  return {
    title: localRepositoryTitle(repository),
    kind: 'repository',
    repositoryId,
    href: descriptorHref(resolvedDescriptor),
    resourceHref: advertisedHref(repository, 'self')
      ?? (repositoryId == null ? null : repositoryApiHref(repositoryId)),
    representation: repository,
  };
}

function repositoryNavigation(representation) {
  const links = representation?._links;
  if (!Object.prototype.hasOwnProperty.call(links ?? {}, REPOSITORIES_NAVIGATION_REL)) {
    return null;
  }
  return {
    href: advertisedHref(representation, REPOSITORIES_NAVIGATION_REL),
  };
}

// The repository-listing representation advertises a canonical
// /groups/{id}/repositories surface. Its parent group remains a separate API
// resource and a separate canonical browser destination.
function groupContextHref(repository) {
  const href = repositoryNavigation(repository)?.href
    ?? advertisedHref(repository, CREATE_REPOSITORY_REL);
  if (nonBlankString(href) == null) return null;
  const group = href.replace(/\/repositories\/?(?:\?.*)?$/u, '');
  return group === href ? null : group;
}

function parentGroupIdOf(repository) {
  return canonicalUuid(repository?.parentGroupId)
    ?? identityFromApiHref(
      repositoryNavigation(repository)?.href
        ?? advertisedHref(repository, CREATE_REPOSITORY_REL),
      'groups',
    );
}

function repositoryIdentity(repository) {
  const repositoryId = nonBlankString(repository?.repositoryId);
  const selfHref = advertisedHref(repository, 'self');
  if (repositoryId == null && selfHref == null) return null;
  return { repositoryId, selfHref };
}

function sameRepositoryIdentity(repository, expected) {
  if (expected == null) return true;
  const current = repositoryIdentity(repository);
  if (current == null) return false;
  if (expected.repositoryId != null) {
    return current.repositoryId === expected.repositoryId;
  }
  return expected.selfHref != null && current.selfHref === expected.selfHref;
}

function fetchedDetailMatchesSelection(selected, fetched) {
  const selectedIdentity = repositoryIdentity(selected);
  if (selectedIdentity == null) return false;
  const fetchedIdentity = repositoryIdentity(fetched);
  if (fetchedIdentity == null) return false;
  if (selectedIdentity.repositoryId != null) {
    return fetchedIdentity.repositoryId === selectedIdentity.repositoryId;
  }
  return selectedIdentity.selfHref === fetchedIdentity.selfHref;
}

function treeCommitId(tree) {
  return nonBlankString(tree?.commitId) ?? nonBlankString(tree?.capturedTip);
}

function emptyResultEnvelope() {
  return { representation: null, offline: false, loading: false };
}

function resultFromFailure(error) {
  const issue = repositoryReadIssue(error);
  const failureReference = error?.problemInstance;
  return {
    representation: null, offline: true,
    ...(issue ? { issue } : {}), ...(failureReference ? { failureReference } : {}),
  };
}

function relationWithFallback(primary, fallback, rel) {
  return advertisedHref(primary, rel) ?? advertisedHref(fallback, rel);
}

function groupDestination(destination) {
  if (typeof destination === 'string') {
    if (isGroupsRootHref(destination)) return { root: true };
    const groupId = identityFromApiHref(destination, 'groups');
    return {
      root: false,
      groupId,
      href: destination,
      representation: null,
    };
  }
  const representation = destination && typeof destination === 'object' ? destination : null;
  const groupId = groupIdOf(representation);
  return {
    root: false,
    groupId,
    href: advertisedHref(representation, 'self')
      ?? (groupId == null ? null : groupApiHref(groupId)),
    representation,
  };
}

export function createRouter({ rootEl, halClient, render, routeHistory = null }) {
  // rootEl remains part of the application composition contract even though the
  // router delegates all DOM writes to render.
  void rootEl;

  let state = null;
  let pageSequence = 0;
  let activePageToken = 0;
  let treeSequence = 0;
  let commitsSequence = 0;
  let commitDetailSequence = 0;
  let descriptionSequence = 0;
  let blobSequence = 0;
  let pullRequestsSequence = 0;
  let pullRequestDetailSequence = 0;
  let stopHistory = () => {};
  let started = false;
  let languageRefreshTimer = null;
  let languageRefreshRequest = null;

  function navigate(nextState) {
    if (nextState.routeHref !== state?.routeHref && (nextState.statistics || nextState.refSearch)) {
      nextState = { ...nextState, statistics: undefined, refSearch: undefined };
    }
    state = nextState;
    render(state);
  }

  function beginPageNavigation() {
    cancelLanguageRefresh();
    activePageToken = ++pageSequence;
    treeSequence += 1;
    commitsSequence += 1;
    descriptionSequence += 1;
    blobSequence += 1;
    pullRequestsSequence += 1;
    pullRequestDetailSequence += 1;
    return activePageToken;
  }

  function pageIsCurrent(pageToken) {
    return pageToken === activePageToken;
  }

  function repositoryPageIsCurrent(pageToken, identity) {
    return pageIsCurrent(pageToken)
      && state?.kind === 'repositories'
      && sameRepositoryIdentity(state.representation, identity);
  }

  function updateRepositoryState(pageToken, identity, update) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return false;
    navigate(update(state));
    return true;
  }

  function publishRoute(descriptor, mode) {
    if (descriptor == null || mode === 'none') return descriptorHref(descriptor);
    if (mode === 'replace') return routeHistory?.replace?.(descriptor) ?? descriptorHref(descriptor);
    return routeHistory?.push?.(descriptor) ?? descriptorHref(descriptor);
  }

  async function fetchGroup(groupHref, groupId = null) {
    try {
      return { representation: await halClient.fetchHref(groupHref), offline: false };
    } catch {
      return {
        representation: emptyGroupRepresentation(groupHref, groupId),
        offline: true,
      };
    }
  }

  async function fetchRoot() {
    try {
      return { representation: await halClient.fetchRoot(), offline: false };
    } catch {
      return { representation: emptyRootRepresentation(), offline: true };
    }
  }

  async function fetchReposOrNull(group, groupHref, page) {
    if (isGroupsRootHref(groupHref)) return null;
    const advertised = repositoryNavigation(group);
    try {
      if (page != null) {
        const result = page.href != null ? await halClient.fetchHref(page.href) : await halClient.fetchRepos(groupHref, page.after);
        const returned = groupRepositoryPage(advertisedHref(result, 'self'), groupIdOf(group));
        return returned != null && returned.descriptor.after === page.after
          && Array.isArray(result.repositories) ? result : null;
      }
      if (advertised !== null) {
        return advertised.href == null ? null : await halClient.fetchHref(advertised.href);
      }
      // The backend group detail can omit repository navigation; the HAL client
      // owns the documented group repository-listing fallback.
      return await halClient.fetchRepos(groupHref);
    } catch {
      return null;
    }
  }

  async function resolveGroupContext(knownGroups, pageToken, owningGroupId = null) {
    const chain = [...knownGroups];
    const seen = new Set(chain.map(groupIdOf));
    let contextError = null;
    let contextRead = null;

    while (true) {
      const relation = chain.length === 0 ? owningGroupId : chain[0].parentGroupId;
      const parentId = canonicalUuid(relation);
      if (nonBlankString(relation) != null && parentId == null) {
        contextError = 'Namespace parent identity is invalid.';
        break;
      }
      if (parentId == null) break;
      if (seen.has(parentId)) {
        contextError = 'Namespace parent cycle detected.';
        break;
      }
      if (chain.length > MAX_GROUP_ANCESTORS) {
        contextError = `Namespace ancestry exceeds ${MAX_GROUP_ANCESTORS} groups.`;
        break;
      }
      seen.add(parentId);

      let parent;
      const href = groupApiHref(parentId);
      try {
        parent = await halClient.fetchHref(href, { readProblem: owningGroupId != null });
      } catch (error) {
        if (!pageIsCurrent(pageToken)) return { stale: true };
        contextError = chain.length === 0 ? 'Repository parent group could not be loaded.' : 'Namespace parent context could not be loaded.';
        if (owningGroupId != null) {
          const { issue, failureReference } = resultFromFailure(error);
          if (issue === 'missing' || issue === 'access-denied') contextError = 'A namespace group is unavailable.';
          contextRead = { issue, failureReference, ...(failureReference ? { retryHref: href, knownGroups: chain } : {}) };
        }
        break;
      }
      if (!pageIsCurrent(pageToken)) return { stale: true };
      if (groupIdOf(parent) !== parentId) {
        contextError = chain.length === 0 ? 'Repository parent response did not match the requested identity.'
          : 'Namespace parent response did not match the requested identity.';
        break;
      }
      chain.unshift(parent);
    }

    return {
      stale: false,
      chain,
      breadcrumbs: [rootCrumb(), ...chain.map(groupCrumb)],
      contextError: combineContextErrors(contextError, groupChainIssue(chain)),
      contextRead,
    };
  }

  async function resolveRepositoryContext(repository, descriptor, pageToken, knownGroups = []) {
    const parentGroupId = parentGroupIdOf(repository);
    if (parentGroupId == null) {
      return {
        stale: false,
        parentGroup: null,
        breadcrumbs: [rootCrumb(), repositoryCrumb(repository, descriptor)],
        contextError: combineContextErrors(
          nonBlankString(repository?.parentGroupId) != null
            ? 'Repository parent identity is invalid.'
            : 'Repository parent context is unavailable.',
          repositoryLabelIssue(repository),
        ),
      };
    }

    const groupContext = await resolveGroupContext(knownGroups, pageToken, parentGroupId);
    if (groupContext.stale) return groupContext;
    const parentGroup = groupContext.chain.at(-1) ?? null;
    return {
      stale: false,
      parentGroup,
      breadcrumbs: [
        ...groupContext.breadcrumbs,
        repositoryCrumb(repository, descriptor),
      ],
      contextError: combineContextErrors(
        groupContext.contextError,
        repositoryLabelIssue(repository),
        repositoryNamespaceIssue(repository, parentGroup),
      ),
      contextRead: groupContext.contextRead,
    };
  }

  function repositoryState({
    repository,
    fallback,
    title,
    trail,
    loading,
    descriptor,
    parentGroup = null,
    contextError = null,
    contextRead = null,
  }) {
    const resolved = repository ?? fallback ?? {};
    const parentHref = advertisedHref(parentGroup, 'self');
    const languageHref = advertisedHref(resolved, 'urn:magrathea-git:rel:languages');
    const reviewRecovery = recoverableReviewCollection(resolved);
    return withRoute({
      kind: 'repositories',
      title: localRepositoryTitle(resolved),
      representation: resolved,
      languages: languageHref && hasLanguagesPanel(descriptor) ? { loading: true } : undefined,
      offline: false,
      loading,
      breadcrumbs: Array.isArray(trail) ? trail : [],
      parentGroup,
      contextError,
      contextRead,
      groupHref: contextRead && !parentGroup ? null : parentHref ?? groupContextHref(resolved) ?? groupContextHref(fallback),
      repositoriesNavigation: repositoryNavigation(resolved)
        ?? repositoryNavigation(fallback),
      create: {
        repository: relationWithFallback(resolved, fallback, CREATE_REPOSITORY_REL),
      },
      code: {
        tree: relationWithFallback(resolved, fallback, CODE_TREE_REL),
        branchFeed: advertisedHref(repository, 'urn:magrathea-git:rel:branch-feed'),
        languages: languageHref,
        commitAuthors: advertisedHref(repository, 'urn:magrathea-git:rel:commit-authors'),
        pushActivity: advertisedHref(repository, 'urn:magrathea-git:rel:push-activity'),
        reviewActivity: advertisedHref(repository, 'urn:magrathea-git:rel:review-activity'),
        statistics: advertisedHref(resolved, 'urn:magrathea-git:rel:statistics'),
        commitSearch: advertisedHref(repository, 'urn:magrathea-git:rel:commit-search'),
        fileSearch: advertisedHref(repository, 'urn:magrathea-git:rel:file-search'),
        codeSearch: advertisedHref(repository, 'urn:magrathea-git:rel:code-search'),
        blame: advertisedHref(repository, 'urn:magrathea-git:rel:blame'),
        fileBrowse: fileBrowseTemplate(repository),
        submoduleBrowse: submoduleBrowseTemplate(repository),
        symlinkBrowse: fileTemplate(repository, 'symlink'),
        fileDownload: fileDownloadTemplate(repository),
        fileRaw: fileRawTemplate(repository),
        sourceArchive: sourceArchiveTemplate(repository),
        sourceArchiveTarGz: sourceArchiveTemplate(repository, undefined, 'tar.gz'),
        fileHistory: advertisedHref(repository, 'urn:magrathea-git:rel:file-history'),
        compare: advertisedHref(repository, 'urn:magrathea-git:rel:compare'),
        commitDetail: advertisedHref(repository, 'urn:magrathea-git:rel:commit-detail'),
        commitLookup: advertisedHref(repository, 'urn:magrathea-git:rel:commit-lookup'),
        commits: relationWithFallback(resolved, fallback, COMMITS_REL),
        pullRequests: relationWithFallback(resolved, fallback, PULL_REQUESTS_REL),
        reviewDetailBase: individualReviewBase(resolved),
        reviewRecovery,
        reviewRecoverySearch: recoverableReviewSearch(resolved, reviewRecovery),
        closedPullRequests: advertisedHref(resolved, 'urn:magrathea-git:rel:closed-pull-requests'),
        mergedPullRequests: advertisedHref(resolved, 'urn:magrathea-git:rel:merged-pull-requests'),
        reviewSearch: advertisedHref(resolved, 'urn:magrathea-git:rel:search-pull-requests'),
        branches: advertisedHref(repository, 'urn:magrathea-git:rel:repository-branches'),
        tags: advertisedHref(repository, 'urn:magrathea-git:rel:repository-tags'),
        refs: advertisedHref(repository, REFS_REL),
      },
      tree: emptyResultEnvelope(),
      rootTree: emptyResultEnvelope(),
      commits: emptyResultEnvelope(),
      pullRequests: emptyResultEnvelope(),
      projectDescription: emptyResultEnvelope(),
      section: routeSection(descriptor),
      selectedCommitId: descriptor?.commitId ?? null,
      selectionPinned: ['repository-raw-file', 'repository-file-tree', 'repository-file-search', 'repository-code-search',
        'repository-commit-search'].includes(descriptor?.kind) || descriptor?.kind?.startsWith('repository-revision-') === true
        || ['repository-blob', 'repository-submodule', 'repository-symlink', 'repository-tree'].includes(descriptor?.kind)
        || descriptor?.kind === 'repository-blame' || descriptor?.kind === 'repository-file-history',
      directoryPath: descriptor?.kind === 'repository-tree' ? descriptor.pathSegments.join('/') : '',
    }, descriptor);
  }

  // Home: render retained context immediately, then accept only the response for
  // this navigation request. /api/groups is always the root collection and never
  // participates in group repository fallback construction.
  async function goHomeInternal(mode = 'push', navigationError = null) {
    const descriptor = { kind: 'groups' };
    publishRoute(descriptor, mode);
    const pageToken = beginPageNavigation();
    const retainedRoot = state?.kind === 'groups'
      && state?.route?.kind === 'groups'
      && Array.isArray(state.representation?.groups)
      ? state.representation
      : emptyRootRepresentation();
    navigate(withRoute({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation: retainedRoot,
      offline: false,
      loading: true,
      navigationError,
      breadcrumbs: [rootCrumb()],
      create: { rootGroup: advertisedHref(retainedRoot, CREATE_ROOT_GROUP_REL) },
    }, descriptor));

    const { representation, offline } = await fetchRoot();
    if (!pageIsCurrent(pageToken)) return;
    navigate(withRoute({
      kind: 'groups',
      href: null,
      title: 'Groups',
      representation,
      offline,
      loading: false,
      navigationError,
      breadcrumbs: [rootCrumb()],
      create: { rootGroup: advertisedHref(representation, CREATE_ROOT_GROUP_REL) },
    }, descriptor));
  }

  async function goHome() {
    return goHomeInternal('push');
  }

  // Group: load the selected stable identity, then reconstruct its canonical
  // parent trail from bounded, cycle-protected group representations.
  async function goGroupInternal(destination, title, trail = [], mode = 'push', page = null) {
    const target = groupDestination(destination);
    if (target.root) return goHomeInternal(mode);

    const descriptor = groupRoute(target.groupId, page?.after);
    publishRoute(descriptor, mode);
    const sameGroup = state?.kind === 'groups'
      && target.groupId != null
      && groupIdOf(state.representation) === target.groupId
      && state.route?.after === descriptor?.after;
    const retained = sameGroup ? state : null;
    const pageToken = beginPageNavigation();
    const pageTitle = localGroupTitle(target.representation ?? retained?.representation);
    const suppliedBreadcrumbs = Array.isArray(trail) && trail.length > 0
      ? trail
      : [rootCrumb()];
    const loadingRepresentation = retained?.representation
      ?? target.representation
      ?? emptyGroupRepresentation(target.href, target.groupId);
    const loadingState = withRoute({
      kind: 'groups',
      href: target.href,
      title: pageTitle,
      representation: loadingRepresentation,
      offline: false,
      loading: true,
      breadcrumbs: suppliedBreadcrumbs,
      groupHref: target.href,
    }, descriptor);
    if (retained?.repositories != null) loadingState.repositories = retained.repositories;
    navigate(loadingState);

    if (nonBlankString(target.href) == null) {
      if (pageIsCurrent(pageToken)) {
        navigate({
          ...loadingState,
          loading: false,
          offline: true,
          contextError: 'Group resource relation is unavailable.',
        });
      }
      return;
    }

    const { representation: group, offline } = await fetchGroup(target.href, target.groupId);
    if (!pageIsCurrent(pageToken)) return;
    if (target.groupId != null
      && groupIdOf(group) != null
      && groupIdOf(group) !== target.groupId) {
      navigate({
        ...loadingState,
        loading: false,
        offline: true,
        contextError: 'Group response did not match the requested identity.',
      });
      return;
    }
    if (offline) {
      navigate({
        ...loadingState,
        title: localGroupTitle(group),
        representation: group,
        loading: false,
        offline: true,
      });
      return;
    }

    const context = await resolveGroupContext([group], pageToken);
    if (context.stale || !pageIsCurrent(pageToken)) return;
    const repos = await fetchReposOrNull(group, target.href, page);
    if (!pageIsCurrent(pageToken)) return;
    navigate(withRoute({
      kind: 'groups',
      href: target.href,
      title: localGroupTitle(group),
      representation: group,
      repositories: repos,
      offline: false,
      loading: false,
      breadcrumbs: context.breadcrumbs,
      contextError: context.contextError,
      create: {
        subgroup: advertisedHref(group, CREATE_SUBGROUP_REL),
        repository: advertisedHref(repos, CREATE_REPOSITORY_REL),
      },
      groupHref: advertisedHref(group, 'self') ?? target.href,
    }, descriptor));
  }

  async function goGroup(destination, title, trail = []) {
    return goGroupInternal(destination, title, trail, 'push');
  }

  function currentGroupRepositoryPage(href) {
    if (state?.route?.kind !== 'group' || !['next', 'first'].some(rel => advertisedHref(state.repositories, rel) === href)) {
      return null;
    }
    return groupRepositoryPage(href, state.route.groupId);
  }

  function groupRepositoryPageHref(href) {
    return descriptorHref(currentGroupRepositoryPage(href)?.descriptor);
  }

  async function goGroupRepositoryPage(href) {
    const page = currentGroupRepositoryPage(href);
    if (page == null) return;
    return goGroupInternal(state.representation, state.title, state.breadcrumbs, 'push', { href, after: page.descriptor.after });
  }

  async function fetchTreeResult(href, path, { commitId = state?.selectedCommitId, cursor, signal, includeLastChanges = false } = {}) {
    if (nonBlankString(href) == null || typeof halClient?.fetchTree !== 'function') {
      return resultFromFailure();
    }
    try {
      const representation = await halClient.fetchTree(href, path, commitId ?? undefined, cursor, signal, includeLastChanges);
      if (commitId != null && (representation?.commitId !== commitId
        || representation?.repositoryId !== state?.representation?.repositoryId
        || representation?.treePath !== path || representation?.page?.cursor !== cursor)) return resultFromFailure();
      return {
        representation,
        offline: false,
      };
    } catch (error) {
      return resultFromFailure(error);
    }
  }

  function commitHistoryRequest() {
    return {
      href: state?.code?.commits,
      repositoryId: state?.representation?.repositoryId,
      ref: repositoryOnboarding(state?.representation, state?.refs).ref,
      commitId: state?.selectedCommitId,
      cursor: historyCursorFor(state.route),
    };
  }

  async function fetchCommitsResult(request) {
    const { href, repositoryId, ref, commitId, cursor } = request;
    if (nonBlankString(href) == null || typeof halClient?.fetchCommits !== 'function') return resultFromFailure();
    try {
      const representation = await halClient.fetchCommits(href, ref, commitId ?? undefined, cursor);
      if ((commitId != null && (representation?.capturedTip !== commitId || representation?.repositoryId !== repositoryId))
        || representation?.page?.cursor !== cursor) return resultFromFailure();
      return { representation, offline: false };
    } catch (error) {
      const failure = resultFromFailure(error);
      return failure.issue || failure.failureReference ? { ...failure, request } : failure;
    }
  }

  async function settleCommits(pageToken, identity, requestId, request) {
    const result = await fetchCommitsResult(request);
    if (!repositoryPageIsCurrent(pageToken, identity) || requestId !== commitsSequence
      || state.code?.commits !== request.href || state.selectedCommitId !== request.commitId
      || historyCursorFor(state.route) !== request.cursor) return;
    navigate({ ...state, commits: { ...result, loading: false } });
  }

  function currentDescriptionSource(request, href) {
    const currentRoot = state?.rootTree?.representation;
    const candidate = selectProjectDescriptionCandidate(currentRoot);
    return href === state.code?.fileBrowse
      && state.representation?.repositoryId === request.repositoryId
      && currentRoot?.repositoryId === request.repositoryId
      && treeCommitId(currentRoot) === request.commitId
      && candidate?.path === request.path;
  }

  async function loadProjectDescription(pageToken, identity, rootTree) {
    const candidate = selectProjectDescriptionCandidate(rootTree);
    if (candidate == null) {
      updateRepositoryState(pageToken, identity, (current) => ({
        ...current,
        projectDescription: emptyResultEnvelope(),
      }));
      return;
    }

    const request = {
      repositoryId: nonBlankString(state?.representation?.repositoryId),
      commitId: treeCommitId(rootTree),
      path: candidate.path,
    };
    await readProjectDescription(pageToken, identity, request, state.code?.fileBrowse);
  }

  async function readProjectDescription(pageToken, identity, request, href) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const { repositoryId, commitId, path } = request;
    const requestId = ++descriptionSequence;
    const canFetch = repositoryId != null && commitId != null
      && nonBlankString(href) != null && currentDescriptionSource(request, href)
      && typeof halClient?.fetchFile === 'function';
    updateRepositoryState(pageToken, identity, (current) => ({
      ...current,
      projectDescription: {
        representation: undefined,
        offline: !canFetch,
        loading: canFetch,
        request,
      },
    }));
    if (!canFetch) return;

    let result = resultFromFailure();
    try {
      const representation = await halClient.fetchFile(repositoryId, commitId, path, href);
      if (representation?.repositoryId === repositoryId && representation.commitId === commitId && representation.path === path) {
        result = { representation, offline: false };
      }
    } catch (error) {
      result = resultFromFailure(error);
      if (error?.status === 413) result.tooLarge = true;
      if (canRetryRepositoryRead(result.issue, result.failureReference)) result.retryHref = href;
    }
    if (!repositoryPageIsCurrent(pageToken, identity) || requestId !== descriptionSequence
      || !currentDescriptionSource(request, href)) return;
    navigate({ ...state, projectDescription: { ...result, loading: false, request } });
  }

  async function fetchPullRequestsResult(href, repositoryId) {
    if (nonBlankString(href) == null
      || typeof halClient?.fetchPullRequests !== 'function') {
      return {
        ...resultFromFailure(),
        ...(nonBlankString(href) == null && repositoryId != null
          && state?.representation?.repositoryId === repositoryId
          && state.representation.reviewCollectionAccess === 'denied'
          ? { setupRepositoryId: repositoryId } : {}),
      };
    }
    try {
      return {
        representation: await halClient.fetchPullRequests(href),
        offline: false,
      };
    } catch (error) {
      const issue = repositoryReadIssue(error);
      return {
        ...resultFromFailure(),
        ...(issue === 'review-collection-unavailable' ? { issue } : {}),
        ...(error?.problemInstance ? { failureReference: error.problemInstance } : {}),
        ...(error?.status === 403 && repositoryId != null ? { setupRepositoryId: repositoryId } : {}),
      };
    }
  }

  function currentReviewCollectionHref() {
    const normal = reviewCollectionHref(state?.code, state?.route);
    if (normal) return normal;
    const route = state?.route;
    if (route?.kind !== 'repository-pull-requests' || route.after == null || !state?.code?.reviewRecovery) return null;
    const base = state.code.reviewRecovery;
    if (route.reviewState == null && route.reviewQuery == null) return base;
    if (!state.code.reviewRecoverySearch) return null;
    return reviewCollectionHref({
      pullRequests: base,
      closedPullRequests: `${base}?state=closed`,
      mergedPullRequests: `${base}?state=merged`,
      reviewSearch: state.code.reviewRecoverySearch,
    }, route);
  }

  function pullRequestsRequestIsCurrent(pageToken, identity, requestId, href) {
    return repositoryPageIsCurrent(pageToken, identity)
      && requestId === pullRequestsSequence
      && currentReviewCollectionHref() === href;
  }

  async function settlePullRequests(pageToken, identity, requestId, href, after = null, requestHref = href) {
    const result = await fetchPullRequestsResult(requestHref, canonicalUuid(state?.representation?.repositoryId));
    if (!pullRequestsRequestIsCurrent(
      pageToken,
      identity,
      requestId,
      href,
    ) || (after != null && (state.route?.kind !== 'repository-pull-requests' || state.route.after !== after))) return;
    const listing = result.representation;
    const title = state.route?.reviewQuery ?? null;
    const collection = state.route?.reviewState ?? 'open';
    const structured = collection !== 'open' || title != null;
    const statuses = { open: ['OPEN'], closed: ['CLOSED', 'MERGED'], merged: ['MERGED'] }[collection];
    const invalid = listing != null && (listing.repositoryId !== state.representation?.repositoryId
      || !Array.isArray(listing.pullRequests) || (listing.page?.after ?? null) !== after
      || (structured ? listing.state : listing.state ?? 'open') !== collection || (listing.q ?? null) !== title
      || (structured && (listing.pullRequests.length > 50 || listing.pullRequests.some(row =>
        typeof row?.pullRequestId !== 'string' || !row.pullRequestId || typeof row.title !== 'string'
          || !statuses.includes(row.status)))));
    let restoredCode = state.code;
    if (!invalid && listing != null && state.code?.reviewRecovery && !state.code?.pullRequests) {
      try {
        const self = advertisedHref(state.representation, 'self');
        if (!self) throw new Error('Missing repository self link');
        const fresh = await halClient.fetchHref(self, { readProblem: true });
        if (!pullRequestsRequestIsCurrent(pageToken, identity, requestId, href)) return;
        const freshCollection = advertisedHref(fresh, PULL_REQUESTS_REL);
        if (fresh?.repositoryId !== state.representation?.repositoryId
            || !freshCollection || new URL(freshCollection, globalThis.location?.origin ?? 'http://localhost').href
              !== state.code.reviewRecovery) throw new Error('Collection admission changed');
        restoredCode = {
          ...state.code,
          pullRequests: freshCollection,
          closedPullRequests: advertisedHref(fresh, 'urn:magrathea-git:rel:closed-pull-requests'),
          mergedPullRequests: advertisedHref(fresh, 'urn:magrathea-git:rel:merged-pull-requests'),
          reviewSearch: advertisedHref(fresh, 'urn:magrathea-git:rel:search-pull-requests'),
          reviewRecovery: null,
          reviewRecoverySearch: null,
        };
      } catch {
        if (!pullRequestsRequestIsCurrent(pageToken, identity, requestId, href)) return;
        navigate({ ...state, pullRequests: { ...resultFromFailure(), loading: false } });
        return;
      }
    }
    navigate({
      ...state,
      code: restoredCode,
      pullRequests: {
        ...(invalid ? resultFromFailure() : result),
        ...(result.issue === 'review-collection-unavailable' || result.failureReference
          ? { retryRequest: { href, requestHref, after } } : {}),
        loading: false,
      },
    });
  }

  async function loadRepositoryRefs(pageToken, identity) {
    const href = state?.code?.refs;
    if (!href || typeof halClient?.fetchRefs !== 'function') return;
    const pending = { representation: null, offline: false, loading: true };
    navigate({ ...state, refs: pending });
    let result;
    try {
      result = { representation: await halClient.fetchRefs(href), offline: false };
    } catch (error) {
      result = resultFromFailure(error);
      if (canRetryRepositoryRead(result.issue, result.failureReference)) result.retryHref = href;
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.refs === pending && state.code?.refs === href) {
      navigate({ ...state, refs: { ...result, loading: false } });
    }
  }

  function capturedDefaultCommit(onboarding) {
    if (onboarding.detachedCommitId != null) return onboarding.detachedCommitId;
    const tip = state.refs?.representation?.defaultBranch?.fullCommitOid;
    return onboarding.status === 'populated' && typeof tip === 'string' && /^[0-9a-f]{40}$/u.test(tip) ? tip : null;
  }

  // The root supplies the Code selection when revision discovery is temporarily unavailable.
  async function loadDefaultRepositoryCode(pageToken, identity) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const routeHref = state.routeHref;
    await loadRepositoryRefs(pageToken, identity);
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== routeHref) return;
    const onboarding = repositoryOnboarding(state.representation, state.refs);
    if (onboarding.status === 'empty' && state.selectedCommitId == null) return;
    const defaultCommit = capturedDefaultCommit(onboarding);
    if (state.selectedCommitId == null && defaultCommit != null) {
      navigate({ ...state, selectedCommitId: defaultCommit,
        selectionPinned: state.selectionPinned || onboarding.detachedCommitId != null });
    }
    const treeHref = state?.code?.tree;
    const commitsRequest = commitHistoryRequest();
    const waitForRoot = state.route?.kind === 'repository-code' && commitsRequest.commitId == null
      && state.refs?.retryHref != null;
    const pullRequestsHref = state?.code?.pullRequests;
    const treeRequestId = ++treeSequence;
    const commitsRequestId = ++commitsSequence;
    const pullRequestsRequestId = ++pullRequestsSequence;
    descriptionSequence += 1;
    blobSequence += 1;

    navigate({
      ...state,
      tree: {
        representation: null,
        offline: false,
        loading: nonBlankString(treeHref) != null,
      },
      rootTree: {
        representation: null,
        offline: false,
        loading: nonBlankString(treeHref) != null,
      },
      commits: {
        representation: null,
        offline: false,
        loading: nonBlankString(commitsRequest.href) != null,
      },
      pullRequests: {
        representation: null,
        offline: false,
        loading: nonBlankString(pullRequestsHref) != null,
      },
      projectDescription: emptyResultEnvelope(),
      blob: undefined,
      commitDetail: state.route?.kind === 'repository-commit' ? state.commitDetail : undefined,
    });

    const settleTree = async () => {
      const treeResult = await fetchTreeResult(treeHref, '', { includeLastChanges: true });
      const treeCurrent = repositoryPageIsCurrent(pageToken, identity)
        && treeRequestId === treeSequence
        && state?.code?.tree === treeHref;
      if (!treeCurrent) return;
      const settleFallbackHistory = waitForRoot && commitsRequestId === commitsSequence && state.selectedCommitId == null;
      const tree = treeResult.representation;
      const rootCommit = settleFallbackHistory && tree?.repositoryId === commitsRequest.repositoryId && tree?.treePath === ''
        && typeof tree.commitId === 'string' && /^[0-9a-f]{40}$/u.test(tree.commitId) ? tree.commitId : null;
      navigate({
        ...state,
        tree: { ...treeResult, loading: false },
        rootTree: { ...treeResult, loading: false },
        ...(rootCommit != null ? { selectedCommitId: rootCommit, selectionPinned: true } : {}),
      });
      await Promise.all([
        settleFallbackHistory ? settleCommits(pageToken, identity, commitsRequestId,
          rootCommit == null ? commitsRequest : { ...commitsRequest, commitId: rootCommit }) : null,
        tree != null ? loadProjectDescription(pageToken, identity, tree) : null,
      ]);
    };

    await Promise.all([
      settleTree(),
      waitForRoot ? null : settleCommits(pageToken, identity, commitsRequestId, commitsRequest),
      settlePullRequests(
        pageToken,
        identity,
        pullRequestsRequestId,
        pullRequestsHref,
      ),
    ]);
  }

  async function recoverInitialCodeAfterRefs(pageToken, identity, route, routeHref) {
    if (route.kind !== 'repository-code' || !repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== routeHref
      || state.selectedCommitId != null || state.tree?.issue !== 'snapshot-object-unavailable') return;
    if (['access-denied', 'missing'].includes(state.refs?.issue)) {
      commitsSequence += 1;
      const concealed = { representation: null, offline: true, loading: false };
      navigate({ ...state, tree: concealed, rootTree: concealed, commits: concealed });
      return;
    }

    const commitId = capturedDefaultCommit(repositoryOnboarding(state.representation, state.refs));
    if (commitId == null) return;
    const reloadHistory = state.commits?.representation?.capturedTip !== commitId;
    navigate({ ...state, selectedCommitId: commitId, selectionPinned: true,
      ...(reloadHistory ? { commits: emptyResultEnvelope() } : {}) });
    const root = openDirectory('', 'none', route);
    await Promise.all([root, reloadHistory ? ensureCommits(pageToken, identity) : null]);
  }

  async function loadCommitDetail(pageToken, identity, descriptor) {
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(descriptor)) return;
    const { repositoryId, objectId, parentId, whitespace, filePage, fileFilter, copies, context } = descriptor;
    const requestId = ++commitDetailSequence;
    const template = state.code?.commitDetail;
    let representation = null;
    let issue;
    let failureReference;
    navigate({ ...state, commitDetail: { objectId, representation: null, loading: true, offline: false } });
    if (template) {
      try {
        const detail = await halClient.fetchCommitDetail(template, objectId, parentId, whitespace, filePage, fileFilter, copies, context);
        const parents = detail?.parents;
        if (detail?.repositoryId === repositoryId && detail?.objectId === objectId && Array.isArray(parents)
          && Array.isArray(detail.changes) && typeof detail.message === 'string'
          && detail.whitespace === whitespace
          && detail.fileFilter === fileFilter
          && detail.context === context
          && detail.copies === copies && (detail.copyDetectionLimited === undefined || (copies != null && detail.copyDetectionLimited === true))
          && (supportsCommitDetailFilePages(template) ? comparisonFilesMatch(detail, filePage ?? 1, true) : filePage == null)
          && detail.base === (parentId ?? parents[0]) && (parentId == null || parents.includes(parentId))) {
          representation = detail;
        }
      } catch (error) {
        issue = repositoryReadIssue(error);
        failureReference = error?.problemInstance;
      }
    } else if (parentId == null && whitespace == null && filePage == null && fileFilter == null && copies == null && context == null) {
      representation = state.commits?.representation?.commits?.find(commit => commit.objectId === objectId) ?? null;
    }
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(descriptor)
      || requestId !== commitDetailSequence) return;
    navigate({ ...state, commitDetail: {
      objectId, representation, ...(issue ? { issue } : {}), ...(failureReference ? { failureReference } : {}),
      offline: representation == null, loading: false,
    } });
  }

  async function loadCommitContainment(kind, direction) {
    if (state?.route?.kind !== 'repository-commit' || typeof halClient?.fetchHref !== 'function') return;
    const detail = state.commitDetail;
    const previous = detail?.containment?.[kind];
    const href = direction ? previous?.page?.[direction] : commitContainmentLink(detail?.representation, kind);
    if (!href || previous?.loading) return;
    const token = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const pending = { loading: true, direction };
    navigate({ ...state, commitDetail: { ...detail, containment: { ...detail.containment, [kind]: pending } } });
    let page = null;
    let status;
    try {
      const response = await halClient.fetchHref(href, { readProblem: true });
      page = commitContainmentPage(response, detail.representation, kind, href);
    } catch (error) {
      status = error?.status;
    }
    if (repositoryPageIsCurrent(token, identity) && state.commitDetail?.containment?.[kind] === pending) {
      const current = state.commitDetail;
      navigate({ ...state, commitDetail: { ...current, containment: { ...current.containment, [kind]: { page, status } } } });
    }
  }

  async function toggleMergeCombinedDiff() {
    if (state?.route?.kind !== 'repository-commit' || typeof halClient?.fetchHref !== 'function') return;
    const detail = state.commitDetail;
    const href = mergeCombinedDiffLink(detail?.representation);
    if (!href || detail.combinedDiff?.loading) return;
    if (detail.combinedDiff?.diff) {
      navigate({ ...state, commitDetail: { ...detail, combinedDiff: null } });
      return;
    }
    const token = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const pending = { loading: true };
    navigate({ ...state, commitDetail: { ...detail, combinedDiff: pending } });
    let diff = null;
    let status;
    let issue;
    try {
      diff = mergeCombinedDiffResult(await halClient.fetchHref(href, { readProblem: true }), detail.representation);
    } catch (error) {
      status = error?.status;
      issue = repositoryReadIssue(error);
    }
    if (repositoryPageIsCurrent(token, identity) && state.commitDetail?.combinedDiff === pending) {
      navigate({ ...state, commitDetail: { ...state.commitDetail, combinedDiff: { diff, status, issue } } });
    }
  }

  async function loadCommitReviews(direction) {
    if (state?.route?.kind !== 'repository-commit' || typeof halClient?.fetchHref !== 'function') return;
    const detail = state.commitDetail;
    const initialLink = commitReviewLink(detail?.representation);
    if (!initialLink) return;
    if (direction == null && detail.reviews) {
      navigate({ ...state, commitDetail: { ...detail, reviews: null } });
      return;
    }
    const continuation = direction === 'retry' ? detail.reviews?.retry
      : direction === 'next' ? detail.reviews?.page?.next : null;
    if ((direction === 'next' || direction === 'retry') && !continuation) return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const pending = { after: continuation?.after ?? null, loading: true };
    navigate({ ...state, commitDetail: { ...detail, reviews: pending } });
    let page = null;
    let retry = null;
    let failureReference;
    try {
      const response = await halClient.fetchHref(continuation?.href ?? initialLink, { readProblem: true });
      page = commitReviewPage(response, detail.representation, pending.after);
    } catch (error) {
      failureReference = error?.problemInstance;
      if (failureReference || repositoryReadIssue(error) === 'review-collection-unavailable') {
        retry = continuation ?? { href: initialLink, after: null };
      }
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.commitDetail?.reviews === pending) {
      navigate({ ...state, commitDetail: { ...state.commitDetail, reviews: { after: pending.after, page, retry, failureReference } } });
    }
  }

  function setCommitDiffLayout(layout) {
    if (state?.route?.kind === 'repository-commit' && (layout === 'unified' || layout === 'split')) {
      navigate({ ...state, commitDiffLayout: layout });
    }
  }

  async function loadBlobDestination(pageToken, identity, descriptor, resource = state.code?.fileBrowse) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const repositoryId = descriptor.repositoryId;
    const commitId = descriptor.commitId;
    const requestedPath = descriptor.pathSegments.join('/');
    const requestId = ++blobSequence;
    const canFetch = typeof halClient?.fetchFile === 'function';
    navigate({
      ...state,
      section: 'code',
      blob: { representation: null, offline: !canFetch, loading: canFetch },
      fileReviews: undefined,
    });
    if (!canFetch) return;

    let representation;
    let source;
    let offline = false;
    let tooLarge = false;
    let lineLimit = false;
    let readFailure;
    let filePreview;
    const template = state.code?.fileRaw;
    try {
      representation = await halClient.fetchFile(repositoryId, commitId, requestedPath, resource);
      if (representation?.repositoryId === repositoryId && representation.commitId === commitId && representation.path === requestedPath) {
        source = sourceLines(decodeBase64Utf8(representation.content), requestedPath);
      }
    } catch (error) {
      readFailure = error;
      tooLarge = error?.status === 413;
      offline = !tooLarge;
      if (tooLarge) filePreview = error.filePreview;
      if (tooLarge && descriptor.lineStart && template && repositoryPageIsCurrent(pageToken, identity)
          && requestId === blobSequence && state.routeHref === descriptorHref(descriptor)) {
        try {
          source = sourceLines(await halClient.fetchRawFile(template, commitId, requestedPath), requestedPath);
        } catch (failure) {
          readFailure = failure;
          lineLimit = failure?.status === 413;
          offline = !lineLimit;
          tooLarge = lineLimit;
        }
      }
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== blobSequence
      || state?.routeHref !== descriptorHref(descriptor)) return;

    const issue = repositoryReadIssue(readFailure);
    const failureReference = readFailure?.problemInstance;
    const responsePath = typeof representation?.path === 'string' ? representation.path : null;
    const responseCommitId = nonBlankString(representation?.commitId);
    const responseRepositoryId = nonBlankString(representation?.repositoryId);
    const identityMismatch = representation == null
      || ((resource != null || responsePath != null) && responsePath !== requestedPath)
      || ((resource != null || responseCommitId != null) && responseCommitId !== commitId)
      || ((resource != null || responseRepositoryId != null) && responseRepositoryId !== repositoryId);
    const reportedFile = identityMismatch ? filePreview : representation;
    const blobId = !offline && reportedFile?.repositoryId === repositoryId && reportedFile.commitId === commitId
      && reportedFile.path === requestedPath && typeof reportedFile.blobId === 'string' && /^[0-9a-f]{40}$/u.test(reportedFile.blobId)
      ? reportedFile.blobId : undefined;
    navigate({
      ...state,
      blob: {
        representation: identityMismatch ? null : representation,
        offline: offline || (!tooLarge && identityMismatch) || (descriptor.lineStart != null && source === undefined && !tooLarge),
        source, lineLimit,
        ...(blobId ? { blobId } : {}),
        ...(issue ? { issue } : {}),
        ...(failureReference ? { failureReference } : {}),
        ...(resource && canRetryRepositoryRead(issue, failureReference) ? { retryResource: resource } : {}),
        ...(tooLarge ? { tooLarge: true, replacement: readFailure?.fileReplacement } : {}),
        loading: false,
      },
      ...(issue === 'access-denied' ? {
        tree: resultFromFailure(),
        rootTree: resultFromFailure(),
        projectDescription: resultFromFailure(),
      } : {}),
    });
  }

  async function loadFileReviews(target, direction) {
    const file = state?.blob?.representation;
    const resource = fileReviewLink(file, state?.route);
    if (!resource || typeof halClient?.fetchHref !== 'function') return false;
    const current = state.fileReviews?.target === target ? state.fileReviews : null;
    const position = direction === 'next' ? current?.page?.next : direction === 'retry' ? current?.retry : null;
    if (direction !== 'first' && !position) return false;
    const after = position?.after ?? null;
    const href = position?.href ?? fileReviewRequest(resource, target);
    const address = state.routeHref;
    const token = activePageToken;
    const pending = { target, targets: state.fileReviews?.targets, loading: true };
    navigate({ ...state, fileReviews: pending });
    let page = null;
    let retry;
    let failureReference;
    try {
      page = fileReviewPage(await halClient.fetchHref(href, { readProblem: true }), file, target, after);
    } catch (failure) {
      const issue = repositoryReadIssue(failure);
      failureReference = failure?.problemInstance;
      if (issue === 'review-collection-unavailable' || canRetryRepositoryRead(issue, failureReference)) {
        retry = { href, after };
      }
    }
    if (!pageIsCurrent(token) || state.routeHref !== address || state.fileReviews !== pending) return false;
    navigate({ ...state, fileReviews: { ...pending, page, retry, failureReference, loading: false } });
    return true;
  }

  async function openFileReviews() {
    if (!fileReviewLink(state?.blob?.representation, state?.route) || state.fileReviews) return;
    const address = state.routeHref;
    const token = activePageToken;
    const template = state.code?.refs;
    const targets = state.refs?.representation;
    const pending = { targets, targetsLoading: !targets && Boolean(template) };
    navigate({ ...state, fileReviews: pending });
    if (!pending.targetsLoading) return;
    let refs;
    try {
      refs = await halClient.fetchRefs(template);
    } catch {
      refs = null;
    }
    if (!pageIsCurrent(token) || state.routeHref !== address || state.fileReviews !== pending) return;
    navigate({ ...state, fileReviews: { targets: refs } });
  }

  async function loadPullRequests(pageToken, identity, after = null, advertisedPage = null) {
    if (!repositoryPageIsCurrent(pageToken, identity)
      || state?.pullRequests?.representation != null
      || state?.pullRequests?.loading === true) return;
    const href = currentReviewCollectionHref();
    const requestId = ++pullRequestsSequence;
    const canFetch = nonBlankString(href) != null
      && typeof halClient?.fetchPullRequests === 'function';
    navigate({
      ...state,
      section: 'pull-requests',
      pullRequests: { representation: null, offline: !canFetch, loading: canFetch,
        ...(!canFetch && nonBlankString(href) == null
          && state?.representation?.reviewCollectionAccess === 'denied'
          && canonicalUuid(state?.representation?.repositoryId) != null
          ? { setupRepositoryId: state.representation.repositoryId } : {}),
      },
    });
    if (!canFetch) return;
    const cursorParameter = state.route?.reviewState != null || state.route?.reviewQuery != null ? '&cursor=' : '?after=';
    const requestHref = advertisedPage ?? (after == null ? href : href + cursorParameter + encodeURIComponent(after));
    await settlePullRequests(pageToken, identity, requestId, href, after, requestHref);
  }

  async function loadPullRequestDetail(pageToken, identity, pullRequestId) {
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const href = individualReviewResourceBase(state?.code);
    const requestId = ++pullRequestDetailSequence;
    const canFetch = nonBlankString(href) != null
      && nonBlankString(pullRequestId) != null
      && typeof halClient?.fetchPullRequest === 'function';
    navigate({
      ...state,
      section: 'pull-requests',
      pullRequestDetail: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (!canFetch) return;

    let representation;
    let offline = false;
    let issue;
    let failureReference;
    try {
      representation = await halClient.fetchPullRequest(href, pullRequestId);
    } catch (error) {
      representation = null;
      offline = true;
      issue = repositoryReadIssue(error);
      failureReference = error?.problemInstance;
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== pullRequestDetailSequence
      || individualReviewResourceBase(state?.code) !== href) return;

    const responseId = nonBlankString(String(representation?.pullRequestId ?? ''));
    const responseRepositoryId = nonBlankString(representation?.repositoryId);
    const identityMismatch = representation == null
      || responseId !== pullRequestId || responseRepositoryId !== state?.representation?.repositoryId;
    navigate({
      ...state,
      pullRequestDetail: {
        representation: identityMismatch ? null : representation,
        ...(issue ? { issue } : {}),
        ...(failureReference ? { failureReference } : {}),
        offline: offline || identityMismatch,
        loading: false,
      },
    });
  }

  async function loadFileSearch(pageToken, identity, route) {
    const code = route.kind === 'repository-code-search';
    const key = code ? 'codeSearch' : 'fileSearch';
    const template = state.code?.[key];
    if (!template || !route.term) return;
    navigate({ ...state, [key]: { loading: true } });
    let result;
    let issue;
    let failureReference;
    try {
      if (code) {
        const candidate = await halClient.fetchCodeSearch(template, {
          repositoryId: route.repositoryId, commitId: route.commitId, q: route.term, path: route.path, match: route.match,
        });
        result = codeSearchProjection(candidate, route);
      } else {
        const candidate = await halClient.fetchFileSearch(template, {
          commitId: route.commitId, q: route.term, path: route.path, page: route.page,
        });
        result = fileSearchProjection(candidate, route);
      }
    } catch (error) {
      issue = repositoryReadIssue(error);
      failureReference = error?.problemInstance;
    }
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(route)) return;
    navigate({ ...state, [key]: {
      result, ...(issue ? { issue } : {}), ...(failureReference ? { failureReference } : {}),
      loading: false, offline: result == null,
    } });
  }

  async function loadCommitSearch(pageToken, identity, route, retrying = false) {
    const { commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern,
      changedObject, commitType, excludeCommit, pathHistory, ancestryPath } = route;
    const template = state.code?.commitSearch;
    navigate({ ...state, commitSearch: { loading: true, retrying } });
    let page = null;
    let failure;
    if (template) {
      try {
        const result = await halClient.fetchCommitSearch(template, {
          commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern, changedObject,
          ...(commitType ? { commitType } : {}),
          ...(excludeCommit ? { excludeCommit } : {}),
          ...(pathHistory ? { pathHistory } : {}),
          ...(ancestryPath ? { ancestryPath } : {}),
        });
        if (matchesCommitSearch(result, route)) page = result;
      } catch (error) {
        failure = error;
      }
    }
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(route)) return;
    const result = page == null ? resultFromFailure(failure) : { representation: page, offline: false };
    navigate({ ...state, commitSearch: { ...result, loading: false } });
  }

  async function loadFileInspection(pageToken, identity, descriptor) {
    const { commitId, pathSegments, since, until, cursor, traversal, start, mode, movement, whitespace } = descriptor;
    const path = pathSegments.join('/');
    const isBlame = descriptor.kind === 'repository-blame';
    const key = isBlame ? 'blame' : 'fileHistory';
    const template = state.code?.[key];
    navigate({ ...state, [key]: { loading: true } });
    let page = null;
    let failure;
    if (template) {
      try {
        if (isBlame) {
          const result = await halClient.fetchBlame(template, { commitId, path, start, mode, movement, whitespace, traversal });
          if (matchesBlame(result, descriptor)) page = result;
        } else {
          const result = await halClient.fetchFileHistory(template, { commitId, path, since, until, cursor, traversal });
          if (matchesFileHistory(result, descriptor)) page = result;
        }
      } catch (error) {
        failure = error;
      }
    }
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(descriptor)) return;
    const result = page == null ? resultFromFailure(failure) : { representation: page, offline: false };
    navigate({ ...state, [key]: { ...result, loading: false } });
  }

  async function loadComparisonPage(pageToken, identity, descriptor, retrying = false) {
    const { base, head, method, ancestor, commitPage, filePage, copies, path, whitespace, context, commitSide,
      patchEquivalence, renames, repositoryId } = descriptor;
    if (!state.code?.compare) {
      navigate({ ...state, comparison: { offline: true } });
      return;
    }
    const template = state.code.compare;
    const refsHref = state.code.refs;
    navigate({ ...state, comparison: { loading: true } });
    const [refs, result] = await Promise.allSettled([
      refsHref && !retrying ? halClient.fetchRefs(refsHref) : null,
      base ? halClient.fetchComparison(template, base, head, method, commitPage, filePage, copies, path, whitespace, context,
        commitSide, ancestor, ...(renames ? [patchEquivalence, renames] : patchEquivalence ? [patchEquivalence] : [])) : null,
    ]);
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(descriptor)) return;
    const value = result.status === 'fulfilled' ? result.value : null;
    const failure = result.status === 'rejected' ? result.reason : undefined;
    const issue = repositoryReadIssue(failure);
    const failureReference = failure?.problemInstance;
    const matches = value?.repositoryId === repositoryId && value?.base === base && value?.head === head
      && value.method === method && value.copies === copies && value.renames === renames
      && value.path === path && value.whitespace === whitespace
      && value.context === context
      && (value.copyDetectionLimited === undefined || (['detect', 'all'].includes(copies) && value.copyDetectionLimited === true))
      && comparisonPageMatches(value, commitPage ?? 1, commitSide ?? 'head') && comparisonFilesMatch(value, filePage ?? 1)
      && (renames !== 'off' || (!value.renameDetectionLimited && value.changes.every(row => !['RENAME', 'COPY'].includes(row.change))))
      && comparisonPatchEquivalenceMatches(value, patchEquivalence)
      && comparisonAncestorMatches(value, method, base, ancestor);
    let refSnapshot = state.refs;
    if (issue === 'access-denied') refSnapshot = resultFromFailure();
    else if (!retrying) refSnapshot = { representation: refs.value ?? null, offline: refs.status === 'rejected', loading: false };
    navigate({ ...state, refs: refSnapshot,
      comparison: {
        representation: matches ? value : null, ...(issue ? { issue } : {}), ...(failureReference ? { failureReference } : {}),
        offline: Boolean(base) && !matches, loading: false,
      },
    });
  }

  async function loadConversation(pageToken, identity, route) {
    const current = () => repositoryPageIsCurrent(pageToken, identity) && state.routeHref === descriptorHref(route);
    navigate({ ...state, conversation: { loading: true } });
    await loadPullRequestDetail(pageToken, identity, route.pullRequestId);
    if (!current()) return;
    let detail = state.pullRequestDetail;
    const collection = individualReviewResourceBase(state.code);
    const resource = conversationResource(detail?.representation, collection);
    let page = null;
    let issue = detail?.issue;
    let failureReference = detail?.failureReference;
    if (resource) {
      const href = new URL(resource);
      if (route.after) href.searchParams.set('after', route.after);
      try {
        page = conversationPage(await halClient.fetchHref(href.href, { readProblem: true }), route, resource);
      } catch (error) {
        issue = repositoryReadIssue(error);
        failureReference = error?.problemInstance;
        if (issue === 'missing' && current()) {
          // A missing cursor and a concealed repository share the same HTTP outcome.
          await loadPullRequestDetail(pageToken, identity, route.pullRequestId);
          if (!current()) return;
          detail = state.pullRequestDetail;
          issue = detail?.issue ?? issue;
          failureReference = detail?.failureReference;
        }
      }
    }
    if (current()) {
      if (issue === 'access-denied') {
        concealDeniedReview();
        return;
      }
      const submitHref = page && commentSubmissionResource(detail?.representation, collection);
      navigate({
        ...state,
        conversation: {
          page, submitHref, loading: false,
          ...(issue ? { issue } : {}),
          ...(failureReference ? { failureReference } : {}),
        },
      });
    }
  }

  async function readFileTreeWindow(path, cursor, signal) {
    if (state?.route?.kind !== 'repository-file-tree') return resultFromFailure();
    const route = state.route;
    const href = state.code?.tree;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const result = await fetchTreeResult(href, path, { commitId: route.commitId, cursor, signal });
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== descriptorHref(route) || state.code?.tree !== href) {
      return resultFromFailure();
    }
    return result;
  }

  async function loadRawFile(pageToken, identity, route) {
    const template = state.code?.fileRaw;
    if (!template) return;
    const pending = { loading: true };
    navigate({ ...state, rawFile: pending });
    let result;
    try {
      result = { text: await halClient.fetchRawFile(template, route.commitId, route.pathSegments.join('/')) };
    } catch (error) {
      result = { ...resultFromFailure(error), status: error?.status };
      if (canRetryRepositoryRead(result.issue, result.failureReference)) result.retryHref = template;
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === descriptorHref(route)
      && state.rawFile === pending && state.code?.fileRaw === template) {
      navigate({ ...state, rawFile: { ...result, loading: false } });
    }
  }

  async function loadLinkedEntry(pageToken, identity, route) {
    const { repositoryId, commitId, pathSegments } = route;
    const path = pathSegments.join('/');
    const resource = route.kind === 'repository-symlink' ? 'symlink' : 'submodule';
    const template = state.code?.[resource + 'Browse'];
    const href = exactEntryReadHref(resource, rawFileHref(template, commitId, path), repositoryId, commitId, path);
    if (!href) return;
    const pending = { loading: true };
    navigate({ ...state, [resource]: pending });
    let result;
    try {
      const entry = await halClient.fetchHref(href, { readProblem: true });
      const exact = entry?.repositoryId === repositoryId && entry.commitId === commitId && entry.path === path
        && /^[0-9a-f]{40}$/u.test(entry.objectId)
        && exactEntryReadHref(resource, entry._links?.self?.href, repositoryId, commitId, path) != null;
      const metadata = exact && (resource === 'symlink' ? validSymlink(entry) : validSubmodule(entry));
      result = exact && metadata ? { representation: entry } : resultFromFailure();
    } catch (error) {
      result = resultFromFailure(error);
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === descriptorHref(route)
      && state[resource] === pending && state.code?.[resource + 'Browse'] === template) {
      navigate({ ...state, [resource]: { ...result, loading: false } });
    }
  }

  function validSubmodule(entry) {
    return entry.metadataStatus === 'CONFIGURED'
      ? typeof entry.name === 'string' && entry.name.length > 0 && typeof entry.url === 'string' && entry.url.trim() !== ''
      : ['UNCONFIGURED', 'UNAVAILABLE'].includes(entry.metadataStatus) && entry.name == null && entry.url == null;
  }

  function validSymlink(entry) {
    if (!['RESOLVED', 'EXTERNAL', 'MISSING', 'LIMIT_REACHED', 'UNAVAILABLE'].includes(entry.status)
      || (typeof entry.target !== 'string' && (entry.status !== 'UNAVAILABLE' || entry.target != null))) return false;
    return entry.status === 'RESOLVED'
      ? typeof entry.destination?.path === 'string' && ['TREE', 'BLOB', 'EXECUTABLE_BLOB', 'GITLINK'].includes(entry.destination.kind)
      : entry.destination == null;
  }

  async function loadRepositoryDestination(pageToken, identity, descriptor) {
    if (['repository-branches', 'repository-settings'].includes(descriptor?.kind)) return loadBranchInventory('');
    if (descriptor?.kind === 'repository-tags') return loadTagInventory('');
    if (descriptor?.kind === 'repository-blob') return loadBlobDestination(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-raw-file') return loadRawFile(pageToken, identity, descriptor);
    if (['repository-submodule', 'repository-symlink'].includes(descriptor?.kind)) return loadLinkedEntry(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-file-tree') {
      navigate({ ...state, fileTree: { loading: true } });
      const result = await readFileTreeWindow('');
      if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === descriptorHref(descriptor)) {
        navigate({ ...state, fileTree: { ...result, loading: false } });
      }
      return;
    }
    if (descriptor?.kind === 'repository-tree') {
      await Promise.all([loadRepositoryRefs(pageToken, identity), openDirectory(descriptor.pathSegments.join('/'), 'none', descriptor)]);
      return;
    }
    if (descriptor?.kind === 'repository-pull-request') {
      await Promise.all([
        loadRepositoryRefs(pageToken, identity),
        loadPullRequestDetail(pageToken, identity, descriptor.pullRequestId),
      ]);
      return;
    }
    if (descriptor?.kind === 'repository-review-conversation') return loadConversation(pageToken, identity, descriptor);
    if (['repository-file-search', 'repository-code-search'].includes(descriptor?.kind)) return loadFileSearch(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-commit-search') return loadCommitSearch(pageToken, identity, descriptor);
    if (isRepositoryAnalyticsRoute(descriptor)) return loadAnalyticsActivity(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-revision-authors') return loadCommitAuthors(pageToken, identity, descriptor.commitId);
    if (isRepositoryActivityRoute(descriptor)) return loadRepositoryActivity(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-revision-graph') return ensureCommits(pageToken, identity);
    if (['repository-file-history', 'repository-blame'].includes(descriptor?.kind)) return loadFileInspection(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-compare') return loadComparisonPage(pageToken, identity, descriptor);
    if (descriptor?.kind === 'repository-commit' && state.code?.commitDetail) {
      await Promise.all([loadDefaultRepositoryCode(pageToken, identity), loadCommitDetail(pageToken, identity, descriptor)]);
      return;
    }
    if (descriptor?.kind === 'repository-pull-requests'
        && (descriptor.after != null || descriptor.reviewState != null || descriptor.reviewQuery != null)) {
      await loadPullRequests(pageToken, identity, descriptor.after);
      return;
    }
    await loadDefaultRepositoryCode(pageToken, identity);
    if (!repositoryPageIsCurrent(pageToken, identity)) return;

    switch (descriptor?.kind) {
      case 'repository-commit':
        await loadCommitDetail(pageToken, identity, descriptor);
        break;
      case 'repository-pull-requests':
        // An unborn repository can skip the initial collection read. A settled failure stays available for explicit retry.
        if (state.pullRequests?.offline !== true) await loadPullRequests(pageToken, identity);
        break;
      default:
        break;
    }
  }

  async function loadAnalyticsActivity(pageToken, identity, route) {
    if (route.commitId != null || !state.code?.commitAuthors) return loadCommitAuthors(pageToken, identity, route.commitId);

    navigate({ ...state, commitAuthors: { loading: true } });
    await loadRepositoryRefs(pageToken, identity);
    if (!repositoryPageIsCurrent(pageToken, identity)) return;
    const { representation, refs } = state;
    if (concealDeniedAnalytics(pageToken, identity, refs?.issue)) return;
    const branch = repositoryOnboarding(representation, refs);
    if (branch.status === 'unavailable' || branch.detachedCommitId != null) {
      navigate({ ...state, commitAuthors: { ...refs, defaultBranchUnavailable: true } });
      return;
    }
    const commitId = refs.representation.defaultBranch.fullCommitOid;
    if (commitId == null) {
      navigate({ ...state, commitAuthors: { unborn: true } });
    } else if (typeof commitId === 'string' && /^[0-9a-f]{40}$/u.test(commitId)) {
      await loadCommitAuthors(pageToken, identity, commitId);
    } else {
      navigate({ ...state, commitAuthors: { defaultBranchUnavailable: true } });
    }
  }

  function concealDeniedAnalytics(pageToken, identity, issue) {
    if (issue !== 'access-denied' || !isRepositoryAnalyticsRoute(state.route)) return false;
    const concealed = updateRepositoryState(pageToken, identity, current => withRoute({
      kind: 'repositories', title: 'Repository', breadcrumbs: [rootCrumb()], loading: false, offline: true,
    }, current.route));
    if (concealed) cancelLanguageRefresh();
    return concealed;
  }

  async function loadCommitAuthors(pageToken, identity, commitId) {
    const href = state.code?.commitAuthors;
    if (!href || commitId == null) {
      navigate({ ...state, commitAuthors: resultFromFailure() });
      return;
    }
    const routeHref = state.routeHref;
    const repositoryId = repositoryIdOf(state.representation);
    const pending = { loading: true };
    navigate({ ...state, commitAuthors: pending });
    let result;
    try {
      const report = await halClient.fetchCommitAuthors(href, commitId);
      result = matchesCommitAuthors(report, { repositoryId, commitId })
        ? { representation: { ...report, activity: matchesWeeklyActivity(report.activity, report) ? report.activity : null } }
        : resultFromFailure();
    } catch (error) {
      result = { ...resultFromFailure(error), limitReached: error?.status === 413 };
      if (canRetryRepositoryRead(result.issue, result.failureReference)) {
        result.retryHref = href;
        result.retryCommitId = commitId;
      }
    }
    if (state.commitAuthors === pending && state.routeHref === routeHref
      && !concealDeniedAnalytics(pageToken, identity, result.issue)) {
      updateRepositoryState(pageToken, identity, current => ({ ...current, commitAuthors: result }));
    }
  }

  async function loadRepositoryActivity(pageToken, identity, route) {
    const reviews = route.kind === 'repository-review-activity';
    const resource = reviews ? 'reviewActivity' : 'pushActivity';
    const validate = reviews ? reviewActivityPage : pushActivityPage;
    const href = state.code?.[resource];
    const pending = { loading: true };
    navigate({ ...state, [resource]: pending });
    let result = resultFromFailure();
    if (href) {
      try {
        const page = validate(await halClient.fetchRepositoryActivity(href, route.before), route);
        if (page) result = { representation: page };
      } catch (error) {
        result = resultFromFailure(error);
        if ((reviews && result.issue === 'review-collection-unavailable') || canRetryRepositoryRead(result.issue, result.failureReference)) {
          result.retryHref = href;
        }
      }
    }
    if (state[resource] === pending && state.routeHref === descriptorHref(route)) {
      updateRepositoryState(pageToken, identity, current => ({ ...current, [resource]: result }));
    }
  }

  // Repository: resolve the selected summary through its advertised self link,
  // reconstruct canonical namespace context, then restore the exact route-owned
  // section/detail without accepting identity drift.
  function goRepositoryInternal(
    selected,
    title,
    trail = [],
    descriptor = null,
    mode = 'push',
  ) {
    const selectedRepositoryId = repositoryIdOf(selected);
    const resolvedDescriptor = descriptor
      ?? repositoryRoute(selectedRepositoryId, 'repository-code');
    publishRoute(resolvedDescriptor, mode);
    const selfHref = advertisedHref(selected, 'self')
      ?? (selectedRepositoryId == null ? null : repositoryApiHref(selectedRepositoryId));
    return openRepositoryDetail({ selected, title, trail, selfHref, descriptor: resolvedDescriptor });
  }

  async function openRepositoryDetail(request) {
    const { selected, title, trail, selfHref, descriptor: resolvedDescriptor } = request;
    const pageToken = beginPageNavigation();
    const selectedIdentity = repositoryIdentity(selected);
    const loadingTrail = Array.isArray(trail) && trail.length > 0
      ? trail
      : [rootCrumb(), repositoryCrumb(selected, resolvedDescriptor)];
    const unavailable = withRoute({
      kind: 'repositories', title: 'Repository', breadcrumbs: [rootCrumb()], loading: false, offline: true,
    }, resolvedDescriptor);
    const opening = repositoryState({
      repository: selected,
      fallback: selected,
      title,
      trail: unavailable.breadcrumbs,
      loading: selfHref != null,
      descriptor: resolvedDescriptor,
    });
    navigate({ ...opening, openingRepository: true });

    if (selfHref == null) {
      navigate({
        ...opening,
        loading: false,
        offline: true,
        contextError: 'Repository resource relation is unavailable.',
      });
      return;
    }

    let detail;
    try {
      detail = await halClient.fetchHref(selfHref, { readProblem: true });
    } catch (error) {
      if (pageIsCurrent(pageToken)) {
        const { failureReference } = resultFromFailure(error);
        const failed = error?.status == null ? { ...opening, loading: false, offline: true } : unavailable;
        navigate({ ...failed, failureReference,
          ...(failureReference ? { repositoryDetailRetry: request } : {}) });
      }
      return;
    }
    if (!pageIsCurrent(pageToken)) return;

    const resolved = detail && typeof detail === 'object' ? detail : selected;
    if (resolved !== selected && !fetchedDetailMatchesSelection(selected, resolved)) {
      navigate({ ...opening, loading: false, offline: true });
      return;
    }

    const detailLoading = repositoryState({
      repository: resolved,
      fallback: selected,
      title,
      trail: loadingTrail,
      loading: true,
      descriptor: resolvedDescriptor,
    });
    navigate(detailLoading);

    const context = await resolveRepositoryContext(resolved, resolvedDescriptor, pageToken);
    if (context.stale || !pageIsCurrent(pageToken)) return;
    const resolvedState = repositoryState({
      repository: resolved,
      fallback: selected,
      title,
      trail: context.breadcrumbs,
      loading: false,
      descriptor: resolvedDescriptor,
      parentGroup: context.parentGroup,
      contextError: context.contextError,
      contextRead: context.contextRead,
    });
    navigate(resolvedState);
    const resolvedIdentity = repositoryIdentity(resolved) ?? selectedIdentity;
    const languageHref = resolvedState.code?.languages;
    const languageRead = resolvedState.languages ? readRepositoryPanel(languageHref) : null;
    if (languageRead && isRepositoryAnalyticsRoute(resolvedDescriptor)) {
      await Promise.all([
        loadRepositoryDestination(pageToken, resolvedIdentity, resolvedDescriptor),
        settleLanguages(pageToken, resolvedIdentity, resolvedState.languages, languageHref, languageRead),
      ]);
      scheduleLanguageRefresh(pageToken, resolvedIdentity, languageHref);
      return;
    }
    await loadRepositoryDestination(pageToken, resolvedIdentity, resolvedDescriptor);
    if (languageRead) {
      await settleLanguages(pageToken, resolvedIdentity, resolvedState.languages, languageHref, languageRead);
    }
  }

  async function retryNamespaceContext(pageToken, identity, route, routeHref) {
    const { representation, contextRead } = state;
    if (!repositoryPageIsCurrent(pageToken, identity) || route.repositoryId !== repositoryIdOf(representation)
      || contextRead?.retryHref == null) return false;
    const { knownGroups, retryHref } = contextRead;
    const owningGroup = parentGroupIdOf(representation);
    const expected = knownGroups.length === 0 ? owningGroup : canonicalUuid(knownGroups[0].parentGroupId);
    if (expected == null || groupApiHref(expected) !== retryHref) return false;

    const pending = { loading: true };
    navigate({ ...state, contextRead: pending });
    const context = await resolveRepositoryContext(representation, route, pageToken, knownGroups);
    if (context.stale || !repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== routeHref
      || state.contextRead !== pending) return false;
    const { parentGroup, breadcrumbs, contextError, contextRead: result } = context;
    const groupHref = advertisedHref(parentGroup, 'self') ?? (parentGroup == null ? null : groupContextHref(representation));
    navigate({ ...state, parentGroup, groupHref, breadcrumbs, contextError, contextRead: result });
    return true;
  }

  async function toggleStatistics() {
    const href = state?.code?.statistics;
    if (!href || !isRepositoryCodeOverview(state.route)) return;
    if (state.statistics) {
      navigate({ ...state, statistics: undefined });
      return;
    }
    await loadStatistics(activePageToken, repositoryIdentity(state.representation), href);
  }

  async function loadStatistics(pageToken, identity, href) {
    const id = repositoryIdOf(state.representation);
    const pending = { loading: true };
    navigate({ ...state, statistics: pending });
    const { representation, ...status } = await readRepositoryPanel(href);
    if (state?.statistics === pending && state.code?.statistics === href) {
      const report = repositoryStatistics(representation, id);
      updateRepositoryState(pageToken, identity, current => ({ ...current, statistics: { ...status, report } }));
    }
  }

  async function readRepositoryPanel(href, signal) {
    try {
      const options = signal == null ? { readProblem: true } : { readProblem: true, signal };
      return { representation: await halClient.fetchHref(href, options), offline: false };
    } catch (error) {
      const result = resultFromFailure(error);
      return canRetryRepositoryRead(result.issue, result.failureReference) ? { ...result, retryHref: href } : result;
    }
  }

  async function settleLanguages(pageToken, identity, pending, href, read) {
    const languages = await read;
    if (state.languages === pending && state.code?.languages === href && hasLanguagesPanel(state.route)
      && !concealDeniedAnalytics(pageToken, identity, languages.issue)) {
      updateRepositoryState(pageToken, identity, current => ({ ...current, languages }));
    }
  }

  function canRefreshLanguages(pageToken, identity, href) {
    return started && repositoryPageIsCurrent(pageToken, identity) && !state.offline
      && isRepositoryAnalyticsRoute(state.route) && state.code?.languages === href && state.languages?.loading !== true;
  }

  function cancelLanguageRefresh() {
    clearTimeout(languageRefreshTimer);
    languageRefreshTimer = null;
    languageRefreshRequest?.abort();
    languageRefreshRequest = null;
  }

  function scheduleLanguageRefresh(pageToken, identity, href) {
    if (languageRefreshTimer != null || languageRefreshRequest != null || !canRefreshLanguages(pageToken, identity, href)) return;
    languageRefreshTimer = setTimeout(() => {
      languageRefreshTimer = null;
      void refreshLanguagePanel(pageToken, identity, href);
    }, 15_000);
  }

  async function refreshLanguagePanel(pageToken, identity, href) {
    if (!canRefreshLanguages(pageToken, identity, href)) return;
    const previous = state.languages;
    const controller = new AbortController();
    languageRefreshRequest = controller;
    const next = await readRepositoryPanel(href, controller.signal);
    if (languageRefreshRequest !== controller) return;
    languageRefreshRequest = null;
    if (!canRefreshLanguages(pageToken, identity, href)) return;
    if (state.languages === previous && !sameLanguageMeasurement(previous, next, identity.repositoryId)) {
      await settleLanguages(pageToken, identity, previous, href, next);
    }
    scheduleLanguageRefresh(pageToken, identity, href);
  }

  function sameLanguageMeasurement(previous, next, repositoryId) {
    const before = languageMeasurement(previous?.representation, repositoryId);
    const after = languageMeasurement(next?.representation, repositoryId);
    return before != null && after != null && ['branch', 'commitId', 'status', 'computedAt'].every(key => before[key] === after[key]);
  }

  async function goRepository(repository, title, trail = []) {
    return goRepositoryInternal(repository, title, trail, null, 'push');
  }

  function selectedDestination(kind) {
    const id = repositoryIdOf(state?.representation);
    return !state?.selectionPinned || state?.selectedCommitId == null ? repositoryRoute(id, kind)
      : repositoryRoute(id, kind.replace('repository-', 'repository-revision-'), { commitId: state.selectedCommitId });
  }

  async function selectRevision(commitId, { root = false } = {}) {
    if (state?.kind !== 'repositories') return;
    const repositoryId = repositoryIdOf(state.representation);
    const descriptor = !root && state.route?.kind === 'repository-tree'
      ? repositoryRoute(repositoryId, 'repository-tree', { commitId, pathSegments: state.route.pathSegments })
      : repositoryRoute(repositoryId, 'repository-revision-code', { commitId });
    if (descriptor == null) return;
    await goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
  }

  async function lookupCommit(prefix) {
    const href = state?.code?.commitLookup;
    if (!href || typeof halClient?.fetchCommitLookup !== 'function' || !/^[0-9a-f]{4,39}$/u.test(prefix)) return 'unavailable';
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const repositoryId = repositoryIdOf(state.representation);
    const routeHref = state.routeHref;
    const isCurrent = () => repositoryPageIsCurrent(pageToken, identity) && state.routeHref === routeHref;
    let result;
    try {
      result = await halClient.fetchCommitLookup(href, prefix);
    } catch (error) {
      return isCurrent() ? repositoryReadIssue(error) ?? 'unavailable' : null;
    }
    if (!isCurrent()) return null;
    if (result?.repositoryId !== repositoryId || !/^[0-9a-f]{40}$/u.test(result.commitId)
      || !result.commitId.startsWith(prefix)) return 'unavailable';
    await selectRevision(result.commitId, { root: true });
    return null;
  }

  async function saveFileChange(selection, draft) {
    const { operation } = selection;
    const current = fileChangeSelection(state, operation);
    if (!current || typeof halClient?.commitFileChange !== 'function'
      || ['href', 'batchHref', 'branch', 'commitId', 'path'].some(key => current[key] !== selection[key])) return 'denied';
    const page = activePageToken;
    const routeHref = state.routeHref;
    const { repositoryId } = state.route;
    const { href, branch, commitId } = current;
    const creating = newFileOperation(operation);
    const uploading = fileUploadOperation(operation);
    const hasTargetPath = hasFileDestinationPath(operation);
    const batch = operation === 'upload' && Array.isArray(draft.files) && draft.files.length > 1;
    if (batch && !current.batchHref) return 'denied';
    if (!batch && (creating || hasTargetPath) && (typeof draft.path !== 'string' || draft.path.length === 0)) return 'invalid';
    const path = creating ? [current.path, draft.path].filter(Boolean).join('/') : current.path;
    const pathSegments = batch ? current.path.split('/').filter(Boolean) : (hasTargetPath ? draft.path : path).split('/');
    const resultKind = batch ? 'repository-tree' : 'repository-blob';
    if (commitId != null && !repositoryRoute(repositoryId, resultKind, { commitId, pathSegments })) return 'invalid';
    const fields = { branch, message: draft.message, ...(batch ? { directory: current.path } : { path }) };
    if (commitId != null) {
      fields.commitId = commitId;
      const selected = draft.destination;
      if (selected === 'new') {
        if (typeof draft.newBranch !== 'string' || draft.newBranch.length === 0
          || (current.newBranchNames != null && !current.newBranchNames.includes(draft.newBranch))) return 'invalid';
        fields.newBranch = draft.newBranch;
      } else {
        if (!current.branches.includes(selected)) return 'invalid';
        if (selected !== current.defaultBranch) fields.targetBranch = selected;
      }
    }
    if (hasTargetPath) fields.targetPath = draft.path;
    if (!uploading && !hasTargetPath && operation !== 'delete') fields.content = draft.content;
    if (uploading && !batch && !draft.blob) return 'invalid';
    let receipt;
    try {
      receipt = await halClient.commitFileChange(batch ? current.batchHref : href, repositoryId,
        batch ? 'upload-batch' : operation, fields, batch ? draft.files : draft.blob);
    } catch (error) {
      if (error?.status === 409) {
        if (error.problemType === 'urn:magrathea-git:problem:file-edit-no-changes') return 'no-change';
        if (error.problemType === 'urn:magrathea-git:problem:file-path-occupied') return 'occupied';
        if (error.problemType === 'urn:magrathea-git:problem:file-branch-changed') return 'branch-conflict';
        if (error.problemType === 'urn:magrathea-git:problem:file-branch-occupied') return 'branch-occupied';
        return 'conflict';
      }
      if (uploading && error?.status === 413) return 'too-large';
      if ([400, 413, 422].includes(error?.status)) return 'invalid';
      if ([401, 403, 404].includes(error?.status)) return 'denied';
      return 'unconfirmed';
    }
    if (pageIsCurrent(page) && state?.routeHref === routeHref) {
      const destination = operation === 'delete'
        ? repositoryRoute(repositoryId, 'repository-revision-code', { commitId: receipt.commitId })
        : repositoryRoute(repositoryId, resultKind, { commitId: receipt.commitId, pathSegments });
      const opening = goRepositoryInternal(state.representation, state.title, state.breadcrumbs, destination, 'push');
      const navigation = activePageToken;
      await opening;
      if (fields.newBranch && pageIsCurrent(navigation) && state?.routeHref === descriptorHref(destination)) {
        await showSavedBranch(navigation, state.routeHref, repositoryId, receipt.branch, current.defaultBranch);
      }
    }
    return 'saved';
  }

  async function showSavedBranch(page, routeHref, repositoryId, source, target) {
    const href = state.code?.pullRequests;
    let mayOpen = false;
    if (href && target && target !== source) {
      try {
        const listing = await halClient.fetchHref(href, { readProblem: true });
        mayOpen = reviewOpeningHref(listing, href, repositoryId) != null;
      } catch { /* A saved Git branch remains available when Code Review is unavailable. */ }
    }
    if (pageIsCurrent(page) && state.routeHref === routeHref) {
      navigate({ ...state, savedFileBranch: { source, target, mayOpen, routeHref } });
    }
  }

  async function startFileReview() {
    const draft = state?.savedFileBranch;
    if (!draft?.mayOpen || draft.routeHref !== state.routeHref) return;
    const repositoryId = state.representation.repositoryId;
    const descriptor = repositoryRoute(repositoryId, 'repository-pull-requests');
    const opening = goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
    const navigation = activePageToken;
    await opening;
    if (pageIsCurrent(navigation) && state.routeHref === descriptorHref(descriptor)) {
      navigate({ ...state, fileReviewDraft: { source: draft.source, target: draft.target } });
    }
  }

  function searchRefs(query, direction) {
    if (typeof query !== 'string' || !query.trim()) return;
    return loadRefPage('refSearch', 'refs', halClient?.fetchRefs, query, direction);
  }

  function retryRefSearch() {
    return fetchRefPage('refSearch', 'refs', halClient?.fetchRefs, state?.refSearch?.retryRequest);
  }

  function loadBranchInventory(query, direction, activity = state?.branchInventory?.activity ?? 'all', selectedIntegration) {
    if (!['repository-branches', 'repository-settings'].includes(state?.route?.kind)
      || typeof query !== 'string' || !BRANCH_ACTIVITY_FILTERS.includes(activity)) return;
    const currentIntegration = state.route.integration ?? 'all';
    const integration = selectedIntegration ?? currentIntegration;
    if (!BRANCH_INTEGRATION_FILTERS.includes(integration)) return;
    const term = query.trim() ? query : '';
    if (integration !== currentIntegration) {
      if (direction != null || state.route.kind !== 'repository-branches') return;
      const descriptor = repositoryRoute(state.route.repositoryId, 'repository-branches', integration === 'all' ? {} : { integration });
      if (!descriptor) return;
      publishRoute(descriptor, 'push');
      navigate(withRoute({ ...state, branchInventory: { query: term, activity, integration, loading: true }, branchReviews: null }, descriptor));
    }
    return loadRefPage('branchInventory', 'branches', halClient?.fetchBranches, term, direction, { activity, integration });
  }

  async function createBranch(fields) {
    const resource = branchCreationResource(state);
    if (!resource || typeof halClient?.createBranch !== 'function'
      || (resource.names && !resource.names.has(fields.name))) return 'denied';
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const location = state.routeHref;
    let outcome = 'created';
    let createdBranch;
    try {
      createdBranch = await halClient.createBranch(resource.href, state.route.repositoryId, fields);
    } catch (error) {
      outcome = { 400: 'invalid', 403: 'denied', 404: 'denied', 409: 'conflict', 422: 'start-unavailable' }[error?.status]
        ?? 'unconfirmed';
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === location
      && (outcome === 'created' || outcome === 'denied')) {
      const query = outcome === 'created' ? '' : state.branchInventory?.query ?? '';
      const activity = outcome === 'created' ? 'all' : state.branchInventory?.activity ?? 'all';
      navigate({ ...state, branchCreationStatus: outcome, createdBranch, branchDeletionStatus: undefined });
      await loadBranchInventory(query, undefined, activity);
    }
    return outcome;
  }

  async function deleteMergedBranch(selection) {
    const resource = branchDeletionResource(state);
    if (!resource || typeof halClient?.deleteMergedBranch !== 'function') return 'denied';
    const query = state.branchInventory?.query ?? '';
    const activity = state.branchInventory?.activity ?? 'all';
    const main = state.branchInventory?.representation?.defaultBranch;
    const [window] = repositoryRevisions(state.representation, state.branchInventory, query || undefined, 'branches') ?? [];
    if (!main || main.fullRefName !== selection.defaultRef || main.fullCommitOid !== selection.expectedDefaultObjectId
      || !window?.options.some(branch => branch.ref === selection.ref && branch.commitId === selection.expectedObjectId
        && canDeleteMergedBranch(branch, main, resource))) return 'conflict';

    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const location = state.routeHref;
    let outcome = 'deleted';
    try {
      await halClient.deleteMergedBranch(resource.href, state.route.repositoryId, selection);
    } catch (error) {
      outcome = { 400: 'invalid', 403: 'denied', 404: 'denied', 409: 'conflict', 422: 'not-integrated' }[error?.status]
        ?? 'unconfirmed';
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === location
      && ['deleted', 'denied', 'conflict', 'not-integrated'].includes(outcome)) {
      navigate({ ...state, branchDeletionStatus: outcome, branchCreationStatus: undefined, createdBranch: undefined });
      await loadBranchInventory(query, undefined, activity);
    }
    return outcome;
  }

  async function changeDefaultBranch(selection) {
    if (state?.route?.kind !== 'repository-settings' || typeof halClient?.changeDefaultBranch !== 'function') return 'denied';
    const resource = defaultBranchChangeResource(state);
    if (!resource) return 'denied';
    const query = state.branchInventory?.query ?? '';
    const main = state.branchInventory?.representation?.defaultBranch;
    const [window] = repositoryRevisions(state.representation, state.branchInventory, query || undefined, 'branches') ?? [];
    if (!window || !main || main.fullRefName !== selection.currentRef || (main.fullCommitOid ?? null) !== selection.currentObjectId) {
      return 'conflict';
    }
    if (selection.targetObjectId === null) {
      if (main.fullCommitOid != null) return 'conflict';
    } else if (!window.options.some(branch => branch.ref === selection.targetRef && branch.commitId === selection.targetObjectId
        && branch.ref !== main.fullRefName)) return 'conflict';
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const location = state.routeHref;
    let outcome = 'updated';
    try {
      await halClient.changeDefaultBranch(resource, state.route.repositoryId, selection);
    } catch (error) {
      outcome = { 400: 'invalid', 403: 'denied', 404: 'denied', 409: 'conflict' }[error?.status] ?? 'unconfirmed';
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === location) {
      navigate({ ...state, defaultBranchStatus: outcome });
      await loadBranchInventory(query);
    }
    return outcome;
  }

  function loadTagInventory(query, direction, selectedOrder, selectedMergedInto, selectedPointsAt) {
    if (state?.route?.kind !== 'repository-tags' || typeof query !== 'string') return;
    const currentOrder = state.route.tagOrder ?? 'name';
    const order = selectedOrder ?? currentOrder;
    if (!['name', 'version-desc', 'date-desc'].includes(order)) return;
    const currentMergedInto = state.route.mergedInto;
    const mergedInto = selectedMergedInto === undefined ? currentMergedInto : selectedMergedInto || undefined;
    const currentPointsAt = state.route.pointsAt;
    const pointsAt = selectedPointsAt === undefined ? currentPointsAt : selectedPointsAt || undefined;
    const term = query.trim() ? query : '';
    if (order !== currentOrder || mergedInto !== currentMergedInto || pointsAt !== currentPointsAt) {
      if (direction != null) return;
      const descriptor = repositoryRoute(state.route.repositoryId, 'repository-tags', {
        ...(order !== 'name' ? { tagOrder: order } : {}), ...(mergedInto ? { mergedInto } : {}),
        ...(pointsAt ? { pointsAt } : {}),
      });
      if (!descriptor) return;
      publishRoute(descriptor, 'push');
      navigate(withRoute({ ...state, tagInventory: { query: term, order, loading: true } }, descriptor));
    }
    return loadRefPage('tagInventory', 'tags', halClient?.fetchTags, term, direction, { order, mergedInto, pointsAt });
  }

  async function loadTagAudit(before) {
    const resource = tagAuditResource(state);
    if (!resource || typeof halClient?.fetchTagAudit !== 'function') return null;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const routeHref = state.routeHref;
    const repositoryId = state.route.repositoryId;
    const page = await halClient.fetchTagAudit(resource, before);
    if (!repositoryPageIsCurrent(pageToken, identity) || state.routeHref !== routeHref) return null;
    return validateTagAudit(page, repositoryId, before);
  }

  function createLightweightTag(fields) {
    return createTag(lightweightTagResource(state), fields, halClient?.createLightweightTag, 'created');
  }

  function createAnnotatedTag(fields) {
    return createTag(annotatedTagResource(state), fields, halClient?.createAnnotatedTag, 'annotated');
  }

  async function createTag(resource, fields, publish, success) {
    if (!resource || typeof publish !== 'function') return 'denied';
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const location = state.routeHref;
    let outcome = success;
    let createdTag;
    try {
      createdTag = await publish(resource, state.route.repositoryId, fields);
    } catch (error) {
      outcome = {
        400: 'invalid', 403: 'denied', 404: 'denied', 409: 'conflict', 422: 'missing-commit',
      }[error?.status] ?? 'unconfirmed';
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === location
      && (outcome === success || outcome === 'denied')) {
      const query = outcome === success ? '' : state.tagInventory?.query ?? '';
      navigate({ ...state, tagCreationStatus: outcome, createdTag, tagDeletionStatus: undefined });
      await loadTagInventory(query);
    }
    return outcome;
  }

  async function deleteTag(ref, expectedObjectId) {
    const resource = deleteTagResource(state);
    if (!resource) return 'denied';
    const query = state.tagInventory?.query ?? '';
    const [window] = repositoryRevisions(state.representation, state.tagInventory, query || undefined, 'tags') ?? [];
    const permitted = window?.options.some(tag => tag.ref === ref && tag.directOid === expectedObjectId
      && (!governedDeleteResource(state) || tag.governedDeleteAvailable && tag.directPush === 'permitted'));
    if (!permitted) return 'conflict';

    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const location = state.routeHref;
    let outcome = 'deleted';
    try {
      await halClient.deleteTag(resource, state.route.repositoryId, { ref, expectedObjectId });
    } catch (error) {
      outcome = { 400: 'invalid', 403: 'denied', 404: 'denied', 409: 'conflict' }[error?.status] ?? 'unconfirmed';
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.routeHref === location
      && ['deleted', 'denied', 'conflict'].includes(outcome)) {
      navigate({ ...state, tagDeletionStatus: outcome, tagCreationStatus: undefined, createdTag: undefined });
      await loadTagInventory(state.tagInventory?.query ?? '');
    }
    return outcome;
  }

  function retryRefInventory() {
    switch (state?.route?.kind) {
      case 'repository-branches':
      case 'repository-settings':
        return fetchRefPage('branchInventory', 'branches', halClient?.fetchBranches, state.branchInventory?.retryRequest);
      case 'repository-tags':
        return fetchRefPage('tagInventory', 'tags', halClient?.fetchTags, state.tagInventory?.retryRequest);
    }
  }

  async function loadBranchReviews(branch, action = false) {
    if (state?.route?.kind !== 'repository-branches' || typeof halClient?.fetchBranchReviews !== 'function') return;
    const inventory = state.branchInventory;
    const template = branchReviewTemplate(inventory?.representation);
    const [window] = repositoryRevisions(state.representation, inventory, inventory?.query || undefined, 'branches') ?? [];
    if (!template || !window?.options.some(row => row.ref === branch.ref && row.commitId === branch.commitId)) return;

    const current = state.branchReviews;
    const selected = branch.ref === current?.ref && branch.commitId === current?.commitId;
    if (selected && !action) {
      navigate({ ...state, branchReviews: null });
      return;
    }
    const continuation = selected ? (action === 'retry' ? current.retry : current.page?.next) : null;
    if (action && !continuation) return;

    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const { ref, commitId } = branch;
    const pending = { ref, commitId, loading: true };
    navigate({ ...state, branchReviews: pending });
    let page = null;
    let retry = null;
    let failureReference;
    try {
      const representation = await halClient.fetchBranchReviews(template, ref, commitId, continuation?.href);
      page = branchReviewPage(representation, inventory.representation, branch, continuation?.after ?? null);
    } catch (error) {
      failureReference = error?.problemInstance;
      if (failureReference || repositoryReadIssue(error) === 'review-collection-unavailable') {
        retry = continuation ?? { href: null, after: null };
      }
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state.branchInventory === inventory && state.branchReviews === pending) {
      navigate({ ...state, branchReviews: { ref, commitId, page, retry, failureReference } });
    }
  }

  function loadRefPage(field, relation, fetchPage, query, direction, { activity, order, integration, mergedInto, pointsAt } = {}) {
    const href = state?.code?.[relation];
    const current = state?.[field]?.representation;
    const continuation = direction == null ? null : advertisedHref(current, direction);
    if (direction != null && (!['next', 'prev'].includes(direction) || continuation == null
      || (current.query ?? '') !== query || !Number.isInteger(current.page)
      || (order != null && (current.order ?? 'name') !== order)
      || (field === 'tagInventory' && (current.mergedInto !== mergedInto || current.pointsAt !== pointsAt))
      || (activity != null && (current.activity ?? 'all') !== activity)
      || (integration != null && (current.integration ?? 'all') !== integration))) return;
    const expectedPage = direction == null ? 1 : current.page + (direction === 'next' ? 1 : -1);
    const asOf = direction != null && activity !== 'all' ? current?.activityAsOf : undefined;
    return fetchRefPage(field, relation, fetchPage, { href, query, continuation, expectedPage, activity, asOf, order, integration, mergedInto, pointsAt });
  }

  async function fetchRefPage(field, relation, fetchPage, request) {
    if (!request?.href || state?.kind !== 'repositories' || state.code?.[relation] !== request.href
        || typeof fetchPage !== 'function') return;
    const { href, query, continuation, expectedPage, activity, asOf, order, integration, mergedInto, pointsAt } = request;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const activitySelection = activity == null ? {} : { activity };
    const orderSelection = order == null ? {} : { order };
    const integrationSelection = integration == null ? {} : { integration };
    const pending = { query, loading: true, ...activitySelection, ...orderSelection, ...integrationSelection };
    navigate({ ...state, [field]: pending, ...(field === 'branchInventory' ? { branchReviews: null } : {}) });
    let result;
    try {
      const options = activity != null
        ? { activity, asOf, ...(integration && integration !== 'all' ? { integration } : {}) }
        : (order != null && order !== 'name') || mergedInto !== undefined || pointsAt !== undefined
          ? { ...(order !== 'name' ? { order } : {}), ...(mergedInto ? { mergedInto } : {}),
            ...(pointsAt ? { pointsAt } : {}) } : null;
      const representation = options ? await fetchPage(href, query, continuation, options) : await fetchPage(href, query, continuation);
      const matchesActivity = activity == null || ((representation?.activity ?? 'all') === activity
        && (activity === 'all' || (branchActivityDate(representation.activityAsOf)
          && (continuation == null || (asOf != null && representation.activityAsOf === asOf)))));
      const matchesOrder = order == null || (representation?.order ?? 'name') === order;
      const matchesTagScope = field !== 'tagInventory'
        || (representation?.mergedInto === mergedInto && representation?.pointsAt === pointsAt);
      const matchesIntegration = integration == null || (representation?.integration ?? 'all') === integration;
      result = representation?.page === expectedPage && matchesActivity && matchesOrder && matchesIntegration && matchesTagScope
        ? { representation } : resultFromFailure();
    } catch (error) {
      result = resultFromFailure(error);
      if (['storage-unavailable', 'snapshot-object-unavailable'].includes(result.issue) || result.failureReference) {
        result.retryRequest = request;
      }
    }
    if (repositoryPageIsCurrent(pageToken, identity) && state[field] === pending && state.code?.[relation] === href) {
      const concealRefs = field === 'refSearch' && (result.issue === 'access-denied' || result.issue === 'missing');
      navigate({ ...state, ...(concealRefs ? { refs: resultFromFailure() } : {}),
        [field]: { ...result, query, ...activitySelection, ...orderSelection, ...integrationSelection } });
    }
  }

  async function openDirectory(path, mode = 'push', destination) {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const treeHref = state?.code?.tree;
    const requestedPath = typeof path === 'string' ? path : '';
    const rootRequest = requestedPath === '' && destination?.kind !== 'repository-tree';
    const commitId = state.selectedCommitId ?? treeCommitId(state.tree?.representation);
    const descriptor = destination ?? (rootRequest || commitId == null ? selectedDestination('repository-code')
      : repositoryRoute(repositoryIdOf(state.representation), 'repository-tree', { commitId, pathSegments: requestedPath.split('/') }));
    if (commitId != null && !rootRequest && descriptor == null) return;
    publishRoute(descriptor, mode);
    const requestId = ++treeSequence;
    if (rootRequest) descriptionSequence += 1;
    blobSequence += 1;
    const canFetch = nonBlankString(treeHref) != null
      && typeof halClient?.fetchTree === 'function';
    navigate(withRoute({
      ...state,
      section: 'code',
      directoryPath: requestedPath,
      selectedCommitId: commitId,
      selectionPinned: state.selectionPinned || descriptor?.kind === 'repository-tree',
      tree: {
        representation: null,
        offline: false,
        loading: canFetch,
      },
      ...(rootRequest ? {
        rootTree: {
          representation: null,
          offline: false,
          loading: canFetch,
        },
        projectDescription: emptyResultEnvelope(),
      } : {}),
      blob: undefined,
      commitDetail: undefined,
    }, descriptor));

    const result = await fetchTreeResult(treeHref, requestedPath, { commitId, cursor: descriptor?.cursor, includeLastChanges: true });
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== treeSequence || state.routeHref !== descriptorHref(descriptor)
      || state?.code?.tree !== treeHref) return;
    navigate({
      ...state,
      tree: { ...result, loading: false },
      ...(rootRequest ? { rootTree: { ...result, loading: false } } : {}),
    });
    if (rootRequest && result.representation != null) {
      await loadProjectDescription(pageToken, identity, result.representation);
    }
  }

  async function downloadFile() {
    const route = state?.route;
    const template = state?.code?.fileDownload;
    if (route?.kind !== 'repository-blob' || !template || route.repositoryId !== repositoryIdOf(state.representation)) {
      throw new Error('File download unavailable');
    }
    const token = activePageToken;
    const native = globalThis.document?.querySelector?.('meta[name="magrathea-web-access"]')?.content === 'open';
    const attachment = await halClient.fetchFileDownload(
      template, { commitId: route.commitId, path: route.pathSegments.join('/') }, { native });
    if (!pageIsCurrent(token) || state.routeHref !== descriptorHref(route)) throw new Error('Selected file changed');
    return attachment;
  }

  function downloadCommitPatch(href) {
    return downloadSelectedCommitPatch(href, selectedCommitPatch);
  }

  function downloadCommitMailboxPatch(href) {
    return downloadSelectedCommitPatch(href, selectedCommitMailboxPatch);
  }

  async function downloadSelectedCommitPatch(href, selectedDownload) {
    if (!href || href !== selectedDownload(state)) throw new Error('Commit patch download unavailable');
    const token = activePageToken;
    const inspection = commitDetailSequence;
    const selectionIsCurrent = () => pageIsCurrent(token) && inspection === commitDetailSequence
      && href === selectedDownload(state);
    const attachment = await halClient.fetchGitPatch(href);
    if (!selectionIsCurrent()) throw new Error('Selected comparison changed');
    return { ...attachment, selectionIsCurrent };
  }

  function downloadSourceArchive(format = 'zip') {
    return downloadSelectedSourceArchive(format, () => selectedSourceArchive(state, format));
  }

  function downloadTagSourceArchive(format, exactRef, capturedCommit) {
    const tagWindow = state?.tagInventory;
    return downloadSelectedSourceArchive(format, () => {
      if (state?.tagInventory !== tagWindow) return null;
      const selected = selectedTagSourceArchive(state, format, exactRef);
      return selected?.commitId === capturedCommit ? selected : null;
    });
  }

  async function downloadSelectedSourceArchive(format, select) {
    const selection = select();
    if (!selection) throw new Error('Source archive unavailable');
    const token = activePageToken;
    const routeHref = state.routeHref;
    const native = globalThis.document?.querySelector?.('meta[name="magrathea-web-access"]')?.content === 'open';
    const attachment = await halClient.fetchSourceArchive(selection.template, selection, format, { native });
    const current = select();
    if (!pageIsCurrent(token) || state.routeHref !== routeHref || current?.commitId !== selection.commitId
        || current.path !== selection.path || current.template !== selection.template) throw new Error('Selected source changed');
    return attachment;
  }

  function selectFileLines(start, end = start) {
    const route = state?.route;
    const source = state?.blob?.source;
    if (route?.kind !== 'repository-blob' || !source || !Number.isSafeInteger(start)
        || !Number.isSafeInteger(end) || start < 1 || end < start || end > source.count) return;
    const selection = parse(fileLineHref(route, start, end));
    if (state.routeHref === descriptorHref(selection)) return;
    publishRoute(selection, 'push');
    navigate(withRoute(state, selection));
  }

  // Open a blob with exact repository, commit, and path identity. A canonical
  // route is pushed when the identity satisfies the route codec; legacy callers
  // with incomplete object IDs still receive the existing truthful API result.
  async function openFile(path, resource) {
    if (state?.kind !== 'repositories') return;
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    const repositoryId = nonBlankString(state?.representation?.repositoryId);
    const commitId = treeCommitId(state?.tree?.representation);
    const requestedPath = typeof path === 'string' && path.trim() !== '' ? path : null;
    const descriptor = repositoryId != null && commitId != null && requestedPath != null
      ? repositoryRoute(repositoryId, 'repository-blob', {
        commitId,
        pathSegments: requestedPath.split('/'),
      })
      : null;
    publishRoute(descriptor, 'push');
    if (descriptor != null) {
      navigate(withRoute({ ...state, section: 'code', selectedCommitId: commitId, selectionPinned: true }, descriptor));
      await loadBlobDestination(pageToken, identity, descriptor, resource);
      return;
    }

    const requestId = ++blobSequence;
    const hasIdentity = repositoryId != null && commitId != null && requestedPath != null;
    navigate({
      ...state,
      section: 'code',
      blob: { representation: null, offline: false, loading: hasIdentity },
    });
    if (!hasIdentity || typeof halClient?.fetchFile !== 'function') {
      if (repositoryPageIsCurrent(pageToken, identity) && requestId === blobSequence) {
        navigate({
          ...state,
          blob: { representation: null, offline: true, loading: false },
        });
      }
      return;
    }

    let representation;
    try {
      representation = await halClient.fetchFile(repositoryId, commitId, requestedPath, resource ?? state.code?.fileBrowse);
    } catch {
      representation = null;
    }
    if (!repositoryPageIsCurrent(pageToken, identity)
      || requestId !== blobSequence
      || state?.section !== 'code'
      || state?.representation?.repositoryId !== repositoryId
      || treeCommitId(state?.tree?.representation) !== commitId) return;

    const responsePath = typeof representation?.path === 'string' ? representation.path : null;
    const responseCommitId = nonBlankString(representation?.commitId);
    const identityMismatch = representation == null
      || (responsePath != null && responsePath !== requestedPath)
      || (responseCommitId != null && responseCommitId !== commitId);
    navigate({
      ...state,
      blob: {
        representation: identityMismatch ? null : representation,
        offline: identityMismatch,
        loading: false,
      },
    });
  }

  async function goCode() {
    if (state?.kind !== 'repositories') return;
    if ((state.route?.kind === 'repository-commits' && state.selectedCommitId == null)
      || isRepositoryActivityRoute(state.route) || isRepositoryAnalyticsRoute(state.route) || ['repository-revision-graph', 'repository-revision-authors'].includes(state.route?.kind)
      || (state.route?.kind === 'repository-revision-commits' && state.route.cursor != null)
      || state.route?.after != null || state.pullRequests?.representation?.page?.after != null
      || (['repository-pull-request', 'repository-blob'].includes(state.route?.kind) && !state.rootTree?.representation)
      || (state.code?.languages && !state.languages) ||
      ['repository-tree', 'repository-compare', 'repository-file-history', 'repository-blame', 'repository-commit-search', 'repository-file-search', 'repository-code-search', 'repository-file-tree', 'repository-raw-file', 'repository-review-conversation'].includes(state.route?.kind)) {
      return goRepositoryInternal(state.representation, state.title, state.breadcrumbs, selectedDestination('repository-code'), 'push');
    }
    const descriptor = selectedDestination('repository-code');
    publishRoute(descriptor, 'push');
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    const rootTree = state?.rootTree;
    navigate(withRoute({
      ...state,
      section: 'code',
      directoryPath: '',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
      ...(rootTree?.representation != null ? {
        tree: {
          representation: rootTree.representation,
          offline: rootTree.offline === true,
          loading: rootTree.loading === true,
        },
      } : {}),
    }, descriptor));
    if (rootTree?.representation == null && rootTree?.loading !== true) {
      await openDirectory('');
    }
  }

  async function ensureCommits(pageToken, identity, request = commitHistoryRequest()) {
    if (state?.commits?.representation != null) return;
    const requestId = ++commitsSequence;
    const canFetch = nonBlankString(request.href) != null && typeof halClient?.fetchCommits === 'function';
    navigate({
      ...state,
      commits: { representation: null, offline: !canFetch, loading: canFetch },
    });
    if (canFetch) await settleCommits(pageToken, identity, requestId, request);
  }

  async function goCommits() {
    if (state?.kind !== 'repositories') return;
    if (isRepositoryActivityRoute(state.route) || isRepositoryAnalyticsRoute(state.route) || ['repository-revision-graph', 'repository-revision-authors'].includes(state.route?.kind)
      || (state.route?.kind === 'repository-revision-commits' && state.route.cursor != null)
      || (['repository-pull-request', 'repository-blob'].includes(state.route?.kind) && !state.rootTree?.representation)
      || ['repository-tree', 'repository-compare', 'repository-file-history', 'repository-blame', 'repository-commit-search', 'repository-file-search', 'repository-code-search', 'repository-file-tree', 'repository-raw-file', 'repository-review-conversation'].includes(state.route?.kind)) {
      return goRepositoryInternal(state.representation, state.title, state.breadcrumbs, selectedDestination('repository-commits'), 'push');
    }
    const pendingDefaultCode = state.route?.kind === 'repository-code' && state.selectedCommitId == null
      && (state.refs?.loading === true || state.rootTree?.loading === true);
    const descriptor = selectedDestination('repository-commits');
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    if (pendingDefaultCode) treeSequence += 1;
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'commits',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
      ...(pendingDefaultCode ? {
        tree: emptyResultEnvelope(),
        rootTree: emptyResultEnvelope(),
        commits: emptyResultEnvelope(),
      } : {}),
    }, descriptor));
    await ensureCommits(pageToken, identity);
  }

  async function goCommitSearch(descriptor) {
    if (!state?.code?.commitSearch || descriptor.repositoryId !== repositoryIdOf(state.representation)
        || descriptor.kind !== 'repository-commit-search' || descriptorHref(descriptor) == null) return;
    await goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
  }

  async function goFileHistory(descriptor) {
    if (!state?.code?.fileHistory || descriptor.repositoryId !== repositoryIdOf(state.representation)
        || descriptor.kind !== 'repository-file-history' || descriptorHref(descriptor) == null) return;
    return goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
  }

  async function goCompare(selection = {}) {
    if (!state?.code?.compare) return false;
    const descriptor = repositoryRoute(repositoryIdOf(state.representation), 'repository-compare', selection);
    if (!descriptor) return false;
    const opening = goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
    const pageToken = activePageToken;
    await opening;
    return pageIsCurrent(pageToken) && state.routeHref === descriptorHref(descriptor);
  }

  async function goCommit(objectId, parentId, whitespace, filePage, fileFilter, copies, context) {
    if (state?.kind !== 'repositories') return;
    const repositoryId = repositoryIdOf(state.representation);
    const descriptor = repositoryRoute(repositoryId, 'repository-commit', { objectId,
      ...(parentId != null ? { parentId } : {}), ...(whitespace != null ? { whitespace } : {}),
      ...(filePage != null ? { filePage } : {}), ...(fileFilter != null ? { fileFilter } : {}),
      ...(copies != null ? { copies } : {}), ...(context != null ? { context } : {}) });
    if (descriptor == null) return;
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'commits',
      blob: undefined,
      pullRequestDetail: undefined,
      commitDetail: { objectId, representation: null, offline: false, loading: true },
    }, descriptor));
    if (!state.code?.commitDetail) await ensureCommits(pageToken, identity);
    await loadCommitDetail(pageToken, identity, descriptor);
  }

  async function nextPullRequests() {
    const id = state?.representation?.repositoryId;
    const next = nextReviewPage(state?.pullRequests?.representation, currentReviewCollectionHref(), id);
    if (!next) return;
    const descriptor = repositoryRoute(id, 'repository-pull-requests', {
      ...(state.route?.reviewState ? { reviewState: state.route.reviewState } : {}),
      ...(state.route?.reviewQuery != null ? { reviewQuery: state.route.reviewQuery } : {}),
      after: next.after,
    });
    if (!descriptor) return;
    publishRoute(descriptor, 'push');
    pullRequestDetailSequence += 1;
    navigate(withRoute({ ...state, section: 'pull-requests', pullRequests: emptyResultEnvelope(),
      pullRequestDetail: undefined }, descriptor));
    await loadPullRequests(activePageToken, repositoryIdentity(state.representation), next.after, next.href);
  }

  async function goPullRequests() {
    if (state?.kind !== 'repositories') return;
    const descriptor = repositoryRoute(
      repositoryIdOf(state.representation),
      'repository-pull-requests',
    );
    if (state.route?.kind === 'repository-blob' && !state.rootTree?.representation) {
      return goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
    }
    if (isRepositoryActivityRoute(state.route) || isRepositoryAnalyticsRoute(state.route) || ['repository-revision-graph', 'repository-revision-authors'].includes(state.route?.kind)
      || state.route?.reviewState != null || state.route?.reviewQuery != null
      || state.pullRequests?.representation?.page?.after != null || state.route?.after != null
      || ['repository-compare', 'repository-file-history', 'repository-blame', 'repository-commit-search', 'repository-file-search', 'repository-code-search', 'repository-file-tree', 'repository-raw-file', 'repository-review-conversation', 'repository-pull-request'].includes(state.route?.kind)) {
      return goRepositoryInternal(state.representation, state.title, state.breadcrumbs, selectedDestination('repository-pull-requests'), 'push');
    }
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    pullRequestDetailSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'pull-requests',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
    }, descriptor));
    if (state?.pullRequests?.representation != null
      || state?.pullRequests?.loading === true) return;
    await loadPullRequests(pageToken, identity);
  }

  async function searchReviewTitles(title) {
    if (state?.route?.kind !== 'repository-pull-requests') return;
    const descriptor = repositoryRoute(repositoryIdOf(state.representation), 'repository-pull-requests', {
      ...(state.route?.reviewState ? { reviewState: state.route.reviewState } : {}),
      reviewQuery: title,
    });
    if (descriptor && reviewCollectionHref(state.code, descriptor)) {
      await goRepositoryInternal(state.representation, state.title, state.breadcrumbs, descriptor, 'push');
    }
  }

  async function reviewBranchChoices() {
    const repository = state?.representation;
    const href = state?.code?.refs;
    if (state?.route?.kind !== 'repository-pull-requests' || !href) return null;
    const token = activePageToken;
    const snapshot = await halClient.fetchRefs(href);
    return pageIsCurrent(token) && snapshot?.repositoryId === repository.repositoryId
      && snapshot.canonicalPath === repository.canonicalPath ? snapshot : null;
  }

  async function createPullRequest(fields) {
    const repositoryId = state?.representation?.repositoryId;
    const href = reviewOpeningHref(state?.pullRequests?.representation, state?.code?.pullRequests, repositoryId);
    if (state?.route?.kind !== 'repository-pull-requests' || !href) throw new Error('Review opening unavailable');
    const token = activePageToken;
    const route = state.routeHref;
    const review = await halClient.createPullRequest(href, repositoryId, fields);
    if (!pageIsCurrent(token) || state.routeHref !== route) return;
    const detail = { kind: 'repository-pull-request', repositoryId, pullRequestId: review.pullRequestId };
    publishRoute(detail, 'push');
    await restoreRoute(detail);
  }

  async function openPullRequest(pullRequestId) {
    if (state?.kind !== 'repositories') return;
    const requestedId = nonBlankString(String(pullRequestId ?? ''));
    const descriptor = requestedId == null ? null : repositoryRoute(
      repositoryIdOf(state.representation),
      'repository-pull-request',
      { pullRequestId: requestedId },
    );
    if (descriptor == null) return;
    publishRoute(descriptor, 'push');
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    blobSequence += 1;
    navigate(withRoute({
      ...state,
      section: 'pull-requests',
      blob: undefined,
      commitDetail: undefined,
      pullRequestDetail: undefined,
    }, descriptor));
    await loadPullRequestDetail(pageToken, identity, requestedId);
  }

  async function restoreRoute(descriptor) {
    switch (descriptor.kind) {
      case 'groups':
        return goHomeInternal('none');
      case 'group':
        return goGroupInternal(
          {
            groupId: descriptor.groupId,
            _links: { self: { href: groupApiHref(descriptor.groupId) } },
          },
          null,
          [],
          'none',
          descriptor.after == null ? null : { after: descriptor.after },
        );
      default: {
        const selected = {
          repositoryId: descriptor.repositoryId,
          _links: { self: { href: repositoryApiHref(descriptor.repositoryId) } },
        };
        return goRepositoryInternal(selected, null, [], descriptor, 'none');
      }
    }
  }

  async function restoreHash(hash) {
    let descriptor;
    try {
      descriptor = parse(hash);
    } catch {
      routeHistory?.replace?.({ kind: 'groups' });
      return goHomeInternal(
        'none',
        'The requested browser location is invalid. The Groups collection was restored.',
      );
    }
    return restoreRoute(descriptor);
  }

  async function start() {
    if (!started) {
      stopHistory = routeHistory?.subscribe?.((hash) => {
        void restoreHash(hash);
      }) ?? (() => {});
      started = true;
    }
    const hash = routeHistory?.currentHash?.() ?? '';
    if (nonBlankString(hash) == null) {
      routeHistory?.replace?.({ kind: 'groups' });
      return goHomeInternal('none');
    }
    return restoreHash(hash);
  }

  function dispose() {
    cancelLanguageRefresh();
    stopHistory();
    stopHistory = () => {};
    started = false;
  }

  async function refreshCurrent() {
    if (state?.route != null) return restoreRoute(state.route);
    if (state?.kind === 'groups' && state?.href != null) {
      return goGroupInternal(state.href, state.title, state.breadcrumbs, 'none');
    }
    return goHomeInternal('none');
  }

  async function retryRepositoryRead(target, routeHref) {
    const route = state?.route;
    if (!route || routeHref !== state.routeHref) return false;
    if (target === 'repository-detail') {
      const request = state.repositoryDetailRetry;
      if (request == null) return false;
      await openRepositoryDetail(request);
      return state.routeHref === routeHref;
    }
    const pageToken = activePageToken;
    const identity = repositoryIdentity(state.representation);
    if (target === 'namespace-context') return retryNamespaceContext(pageToken, identity, route, routeHref);
    if (target === 'file' && route.kind === 'repository-blob'
      && canRetryRepositoryRead(state.blob?.issue, state.blob?.failureReference)) {
      await loadBlobDestination(pageToken, identity, route, state.blob.retryResource);
    } else if (target === 'raw-file' && route.kind === 'repository-raw-file'
      && state.rawFile?.retryHref != null && state.rawFile.retryHref === state.code?.fileRaw) {
      await loadRawFile(pageToken, identity, route);
    } else if (['submodule', 'symlink'].includes(target) && route.kind === 'repository-' + target
      && canRetryRepositoryRead(state[target]?.issue, state[target]?.failureReference)) {
      await loadLinkedEntry(pageToken, identity, route);
    } else if (target === 'about' && state.projectDescription?.retryHref != null
      && currentDescriptionSource(state.projectDescription.request, state.projectDescription.retryHref)) {
      const { request, retryHref } = state.projectDescription;
      await readProjectDescription(pageToken, identity, request, retryHref);
    } else if (target === 'file-search' && route.kind === 'repository-file-search'
      && canRetryRepositoryRead(state.fileSearch?.issue, state.fileSearch?.failureReference)) {
      await loadFileSearch(pageToken, identity, route);
    } else if (target === 'code-search' && route.kind === 'repository-code-search'
      && canRetryRepositoryRead(state.codeSearch?.issue, state.codeSearch?.failureReference)) {
      await loadFileSearch(pageToken, identity, route);
    } else if (target === 'commit-search' && route.kind === 'repository-commit-search'
      && canRetryRepositoryRead(state.commitSearch?.issue, state.commitSearch?.failureReference)) {
      await loadCommitSearch(pageToken, identity, route, true);
    } else if (target === 'push-activity' && route.kind === 'repository-activity'
      && state.pushActivity?.retryHref != null && state.pushActivity.retryHref === state.code?.pushActivity) {
      await loadRepositoryActivity(pageToken, identity, route);
    } else if (target === 'review-activity' && route.kind === 'repository-review-activity'
      && state.reviewActivity?.retryHref != null && state.reviewActivity.retryHref === state.code?.reviewActivity) {
      await loadRepositoryActivity(pageToken, identity, route);
    } else if (target === 'commit-authors' && (route.kind === 'repository-revision-authors' || isRepositoryAnalyticsRoute(route))) {
      const read = state.commitAuthors;
      if (read?.retryHref != null && read.retryHref === state.code?.commitAuthors && read.retryCommitId != null) {
        await loadCommitAuthors(pageToken, identity, read.retryCommitId);
      } else if (route.kind === 'repository-analytics' && read?.defaultBranchUnavailable
        && read.retryHref != null && read.retryHref === state.code?.refs) {
        await loadAnalyticsActivity(pageToken, identity, route);
      } else return false;
    } else if (target === 'comparison' && route.kind === 'repository-compare'
      && canRetryRepositoryRead(state.comparison?.issue, state.comparison?.failureReference)) {
      await loadComparisonPage(pageToken, identity, route, true);
    } else if (target === 'revisions' && (isRepositoryCodeOverview(route) || route.kind === 'repository-tree')
      && state.refs?.retryHref != null && state.refs.retryHref === state.code?.refs) {
      await loadRepositoryRefs(pageToken, identity);
      await recoverInitialCodeAfterRefs(pageToken, identity, route, routeHref);
    } else if (target === 'statistics' && isRepositoryCodeOverview(route)
      && state.statistics?.retryHref != null && state.statistics.retryHref === state.code?.statistics) {
      await loadStatistics(pageToken, identity, state.statistics.retryHref);
    } else if (target === 'languages' && hasLanguagesPanel(route)
      && state.languages?.retryHref != null && state.languages.retryHref === state.code?.languages) {
      const href = state.languages.retryHref;
      if (isRepositoryAnalyticsRoute(route)) cancelLanguageRefresh();
      const pending = { loading: true };
      navigate({ ...state, languages: pending });
      await settleLanguages(pageToken, identity, pending, href, readRepositoryPanel(href));
      scheduleLanguageRefresh(pageToken, identity, href);
    } else if (target === 'commit-history'
      && ['repository-commits', 'repository-revision-commits', 'repository-revision-graph'].includes(route.kind)
      && canRetryRepositoryRead(state.commits?.issue, state.commits?.failureReference) && state.commits.request != null
      && state.commits.request.href === state.code?.commits
      && state.commits.request.commitId === state.selectedCommitId) {
      await ensureCommits(pageToken, identity, state.commits.request);
    } else if (target === 'pull-requests' && route.kind === 'repository-pull-requests'
      && state.pullRequests?.retryRequest != null
      && state.pullRequests.retryRequest.href === currentReviewCollectionHref()
      && state.pullRequests.retryRequest.after === (route.after ?? null)) {
      const { after, requestHref } = state.pullRequests.retryRequest;
      await loadPullRequests(pageToken, identity, after, requestHref);
    } else if (target === 'commit-detail' && route.kind === 'repository-commit'
      && canRetryRepositoryRead(state.commitDetail?.issue, state.commitDetail?.failureReference)) {
      await loadCommitDetail(pageToken, identity, route);
    } else if (target === 'review-detail' && route.kind === 'repository-pull-request'
      && (state.pullRequestDetail?.issue === 'review-read-unavailable' || state.pullRequestDetail?.failureReference)) {
      await loadPullRequestDetail(pageToken, identity, route.pullRequestId);
    } else if (target === 'conversation' && route.kind === 'repository-review-conversation'
      && (state.conversation?.issue === 'review-read-unavailable' || state.conversation?.failureReference)) {
      await loadConversation(pageToken, identity, route);
    } else if (target === 'file-inspection' && (
      (route.kind === 'repository-file-history' && canRetryRepositoryRead(state.fileHistory?.issue, state.fileHistory?.failureReference))
      || (route.kind === 'repository-blame' && canRetryRepositoryRead(state.blame?.issue, state.blame?.failureReference)))) {
      await loadFileInspection(pageToken, identity, route);
    } else if (target === 'tree' && canRetryRepositoryRead(state.tree?.issue, state.tree?.failureReference)
        && (route.kind === 'repository-tree' || isRepositoryCodeOverview(route))) {
      await openDirectory(route.kind === 'repository-tree' ? route.pathSegments.join('/') : '', 'none', route);
    } else {
      return false;
    }
    return pageIsCurrent(pageToken) && state.routeHref === routeHref;
  }

  // Create actions post through the advertised mutation affordance, then reload
  // the exact context captured when the action began without creating a duplicate
  // browser-history entry.
  function reviewerContext(expected) {
    const route = state?.route;
    const resource = reviewersResource(state?.pullRequestDetail?.representation, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource || resource.href !== expected) throw new Error('Reviewers unavailable');
    return { route, resource, token: activePageToken };
  }

  async function readReviewers(expected, query = {}) {
    const { route, resource, token } = reviewerContext(expected);
    const detail = state.pullRequestDetail.representation;
    const identity = repositoryIdentity(state.representation);
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    for (const [key, value] of Object.entries(query)) resource.searchParams.set(key, value);
    let representation;
    try {
      representation = await halClient.fetchHref(resource.href, { readProblem: true });
    } catch (error) {
      if (current() && [401, 403, 404, 409].includes(error?.status)) {
        await loadPullRequestDetail(token, identity, route.pullRequestId);
      }
      throw error;
    }
    const page = reviewersPage(representation, route, 'subject' in query);
    if (!page || !current()) throw new Error('Reviewers unavailable');
    return page;
  }

  async function setReviewer(expected, principal, assigned) {
    const { route, resource, token } = reviewerContext(expected);
    try {
      await halClient.setReviewer(resource.href, route, principal, assigned);
    } catch (error) {
      if ([403, 404, 409].includes(error?.status) && pageIsCurrent(token)) await refreshCurrent();
      throw error;
    }
    if (!pageIsCurrent(token) || state.routeHref !== descriptorHref(route)) throw new Error('Review changed');
  }

  function concealDeniedReview() {
    const denied = { issue: 'access-denied', loading: false };
    navigate({
      ...state,
      pullRequestDetail: { ...denied, representation: null, offline: true },
      ...(state.route?.kind === 'repository-review-conversation' ? { conversation: { ...denied, page: null } } : {}),
    });
  }

  async function readReviewEvidence(after) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const checks = route?.checks === true;
    const resource = (checks ? reviewChecksResource : evidenceResource)(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource) throw new Error('Review evidence unavailable');
    if (checks) after = route.checkAfter ? { kind: 'CHECK', name: route.checkAfter } : undefined;
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    const url = new URL(resource.href);
    if (after) {
      url.searchParams.set('afterKind', after.kind);
      url.searchParams.set('afterName', after.name);
    }
    let representation;
    try {
      representation = await halClient.fetchHref(url.href, { readProblem: true });
    } catch (error) {
      const issue = repositoryReadIssue(error);
      if (current() && (issue === 'access-denied' || (checks && issue === 'missing'))) concealDeniedReview();
      throw error;
    }
    const page = reviewEvidencePage(representation, route, resource, after);
    if (!page || !current() || (checks && page.items.some(item => item.kind !== 'CHECK'))) throw new Error('Review evidence unavailable');
    const mergeSetupRepository = page.mergeAssessment?.actorMayMerge === false && UUID_PATTERN.test(route.repositoryId)
      ? route.repositoryId : null;
    return { ...page, sourceRef: detail.sourceRef, targetRef: detail.targetRef, mergeSetupRepository };
  }

  async function confirmReviewMerge(offer) {
    const route = state?.route;
    const resource = evidenceResource(state?.pullRequestDetail?.representation, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource || offer.href !== new URL('merge', resource).href) {
      throw new Error('Merge unavailable');
    }
    const token = activePageToken;
    try {
      await halClient.confirmReviewMerge(offer.href, route, offer.submission, state.pullRequestDetail.representation.targetRef);
    } catch (error) {
      if ([403, 404].includes(error?.status) && pageIsCurrent(token)) await refreshCurrent();
      throw error;
    }
    if (pageIsCurrent(token) && state.routeHref === descriptorHref(route)) await refreshCurrent();
  }

  async function closeReview(href) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const resource = closeReviewResource(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || resource?.href !== href || !resource) {
      throw new Error('Close unavailable');
    }
    const token = activePageToken;
    const routeHref = state.routeHref;
    const identity = repositoryIdentity(state.representation);
    const current = () => pageIsCurrent(token) && state.routeHref === routeHref;
    let result = 'closed';
    try {
      await halClient.closeReview(resource.href, route, detail.targetRef);
    } catch (error) {
      if (![403, 404, 409].includes(error?.status)) throw error;
      result = error.status === 409 ? 'changed' : 'denied';
    }
    if (!current()) return;
    await loadPullRequestDetail(token, identity, route.pullRequestId);
    const observed = state?.pullRequestDetail?.representation;
    if (current() && observed && (result !== 'closed' || observed.status === 'CLOSED')) {
      navigate({ ...state, reviewCloseFeedback: { routeHref, result } });
    }
  }

  async function approveReviewRevision(href, revision) {
    const route = state?.route;
    const resource = evidenceResource(state?.pullRequestDetail?.representation, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource || href !== resource.href + '/approval') {
      throw new Error('Approval unavailable');
    }
    const token = activePageToken;
    const result = await halClient.approveRevision(href, route, revision);
    if (!pageIsCurrent(token) || state.routeHref !== descriptorHref(route)) throw new Error('Review changed');
    return result;
  }

  function reviewThreadResource(comment) {
    if (!['repository-review-conversation', 'repository-pull-request'].includes(state?.route?.kind)) return null;
    return threadResource(comment, conversationResource(state.pullRequestDetail?.representation, individualReviewResourceBase(state?.code)));
  }

  async function readReviewThread(comment, after) {
    const resource = reviewThreadResource(comment);
    const route = state?.route;
    if (!resource) throw new Error('Discussion unavailable');
    const detail = state.pullRequestDetail.representation;
    const url = new URL(resource.href);
    if (after) url.searchParams.set('after', after);
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    let representation;
    try {
      representation = await halClient.fetchHref(url.href, { readProblem: true });
    } catch (error) {
      if (current() && repositoryReadIssue(error) === 'access-denied') concealDeniedReview();
      throw error;
    }
    const page = threadPage(representation, route, resource, after);
    if (!page || !current()) throw new Error('Discussion unavailable');
    return page;
  }

  async function changeReviewThread(comment, command) {
    const resource = reviewThreadResource(comment);
    const route = state?.route;
    if (!resource) throw new Error('Discussion unavailable');
    const token = activePageToken;
    const result = await halClient.changeThread(resource, route, command);
    if (!pageIsCurrent(token) || state.routeHref !== descriptorHref(route)) throw new Error('Review changed');
    return result;
  }

  async function readReviewCommits() {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const resource = reviewCommitsResource(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !route.commitPage || !resource) throw new Error('Review commits unavailable');
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    let representation;
    try {
      representation = await halClient.fetchHref(reviewCommitsUrl(resource, route.commitPage).href, { readProblem: true });
    } catch (error) {
      if (current() && ['access-denied', 'missing'].includes(repositoryReadIssue(error))) concealDeniedReview();
      throw error;
    }
    const page = reviewCommitsPage(representation, route, resource, detail);
    if (!page || !current()) throw new Error('Review commits unavailable');
    return page;
  }

  async function readReviewFiles(after) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const resource = reviewFilesResource(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource) throw new Error('Review files unavailable');
    const url = route.fileComment ? reviewFileLocationResource(detail, individualReviewResourceBase(state.code), route.fileComment)
      : reviewFilesUrl(resource, route.filePage, after);
    if (!url) throw new Error('Review files unavailable');
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    let representation;
    try {
      representation = await halClient.fetchHref(url.href, { readProblem: true });
    } catch (error) {
      const issue = repositoryReadIssue(error);
      if (current() && (issue === 'access-denied' || (route.fileComment && issue === 'missing'))) concealDeniedReview();
      throw error;
    }
    const page = reviewFilesPage(representation, { ...route, after }, resource, detail);
    if (!page || !current()) throw new Error('Review files unavailable');
    return page;
  }

  async function readReviewPatchSummary(href, base) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const resource = reviewFilesResource(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource || href !== reviewPatchSummaryUrl(resource).href) {
      throw new Error('Recorded patch summary unavailable');
    }
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    let summary;
    try {
      summary = await halClient.fetchHref(href, { readProblem: true });
    } catch (error) {
      if (current() && ['access-denied', 'missing'].includes(repositoryReadIssue(error))) concealDeniedReview();
      throw error;
    }
    if (!current() || summary?.repositoryId !== route.repositoryId || summary.pullRequestId !== route.pullRequestId
      || summary.target !== detail.targetTip || summary.head !== detail.sourceTip || summary.base !== base
      || !Number.isSafeInteger(summary.additions) || summary.additions < 0
      || !Number.isSafeInteger(summary.deletions) || summary.deletions < 0) {
      throw new Error('Recorded patch summary unavailable');
    }
    return summary;
  }

  async function downloadReviewPatch(href) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const resource = reviewFilesResource(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !resource || href !== reviewPatchUrl(resource).href) {
      throw new Error('Recorded diff download unavailable');
    }
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    try {
      const attachment = await halClient.fetchGitPatch(href);
      if (!current()) throw new Error('Selected review changed');
      return attachment;
    } catch (error) {
      if (current() && ['access-denied', 'missing'].includes(repositoryReadIssue(error))) concealDeniedReview();
      throw error;
    }
  }

  async function readCurrentReviewLocation(href, recorded) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const address = reviewFileLocationResource(detail, individualReviewResourceBase(state?.code), route?.fileComment);
    if (!address || href !== address.href + '/current') throw new Error('Current review location unavailable');
    const token = activePageToken;
    const current = () => pageIsCurrent(token) && state.routeHref === descriptorHref(route)
      && state.pullRequestDetail?.representation === detail;
    let representation;
    try {
      representation = await halClient.fetchHref(href, { readProblem: true });
    } catch (error) {
      if (current() && ['access-denied', 'missing'].includes(repositoryReadIssue(error))) concealDeniedReview();
      throw error;
    }
    const assessment = reviewCurrentLocation(representation, route, new URL(href), recorded);
    if (!assessment || !current()) throw new Error('Current review location unavailable');
    return { ...assessment, repositoryId: route.repositoryId };
  }

  async function submitInlineComment(body, anchor, filePage) {
    const route = state?.route;
    const detail = state?.pullRequestDetail?.representation;
    const href = commentSubmissionResource(detail, individualReviewResourceBase(state?.code));
    if (route?.kind !== 'repository-pull-request' || !href) throw new Error('Submission unavailable');
    const token = activePageToken;
    const receipt = await halClient.submitComment(href, route, body, anchor, filePage > 1 ? filePage : undefined);
    if (!pageIsCurrent(token) || state.routeHref !== descriptorHref(route)) throw new Error('Review changed');
    return receipt;
  }

  async function submitReviewComment(body) {
    const route = state?.route;
    const href = state?.conversation?.submitHref;
    if (route?.kind !== 'repository-review-conversation' || !href) throw new Error('Submission unavailable');
    const token = activePageToken;
    const receipt = await halClient.submitComment(href, route, body);
    if (!pageIsCurrent(token) || state.routeHref !== descriptorHref(route)) return;
    const destination = { kind: route.kind, repositoryId: route.repositoryId, pullRequestId: route.pullRequestId };
    if (receipt.after) destination.after = receipt.after;
    publishRoute(destination, 'replace');
    await restoreRoute(destination);
  }

  async function createRootGroup(slug) {
    await halClient.createRootGroup(slug);
    await goHomeInternal('none');
  }

  async function createSubgroup(groupHref, slug) {
    const trail = Array.isArray(state?.breadcrumbs) ? [...state.breadcrumbs] : [];
    await halClient.createSubgroup(groupHref, slug);
    if (state?.route?.kind === 'group' && state.route.after != null && state.groupHref === groupHref) {
      return refreshCurrent();
    }
    await goGroupInternal(groupHref, null, trail, 'none');
  }

  async function createRepository(listingHref, name) {
    const pageToken = activePageToken;
    const parentGroup = state?.parentGroup;
    const groupHref = state?.groupHref;
    const trail = Array.isArray(state?.breadcrumbs) ? [...state.breadcrumbs] : [];
    await halClient.createRepository(listingHref, name);
    if (!pageIsCurrent(pageToken)) return;
    if (state?.route?.kind === 'group' && state.route.after != null) return refreshCurrent();
    if (parentGroup != null) {
      await goGroupInternal(parentGroup, null, trail.slice(0, -1), 'none');
    } else if (nonBlankString(groupHref) != null) {
      await goGroupInternal(groupHref, null, trail, 'none');
    }
  }

  return {
    groupRepositoryPageHref,
    goGroupRepositoryPage,
    start,
    dispose,
    refreshCurrent,
    retryRepositoryRead,
    goHome,
    goGroup,
    goRepository,
    openDirectory,
    readFileTreeWindow,
    openFile,
    selectFileLines,
    downloadFile,
    downloadCommitPatch,
    downloadCommitMailboxPatch,
    downloadSourceArchive,
    downloadTagSourceArchive,
    goCode,
    selectRevision,
    lookupCommit,
    searchRefs,
    retryRefSearch,
    loadBranchInventory,
    createBranch,
    deleteMergedBranch,
    changeDefaultBranch,
    saveFileChange,
    startFileReview,
    loadBranchReviews,
    loadTagInventory,
    loadTagAudit,
    createLightweightTag,
    createAnnotatedTag,
    deleteTag,
    retryRefInventory,
    toggleStatistics,
    goCommits,
    goCommit,
    loadCommitReviews,
    loadCommitContainment,
    toggleMergeCombinedDiff,
    loadFileReviews,
    openFileReviews,
    setCommitDiffLayout,
    goCompare,
    goCommitSearch,
    goFileHistory,
    goPullRequests,
    searchReviewTitles,
    readReviewEvidence,
    approveReviewRevision,
    confirmReviewMerge,
    closeReview,
    readReviewers,
    setReviewer,
    reviewThreadResource,
    readReviewThread,
    changeReviewThread,
    readReviewFiles,
    downloadReviewPatch,
    readReviewPatchSummary,
    readCurrentReviewLocation,
    readReviewCommits,
    submitInlineComment,
    submitReviewComment,
    reviewBranchChoices,
    createPullRequest,
    nextPullRequests,
    openPullRequest,
    createRootGroup,
    createSubgroup,
    createRepository,
    pendingRepositoryName: halClient.pendingRepositoryName,
  };
}

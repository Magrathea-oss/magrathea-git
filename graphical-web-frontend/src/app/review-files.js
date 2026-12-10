import { conversationPage, conversationResource, isCommentId, isReviewComment, validLineAnchor } from './review-conversation.js';
import { isRecordedCommit } from './review-opening.js';
import { diffFileVersionHrefs } from './file-download.js';

export function reviewFilesResource(detail, collection) {
  const conversation = conversationResource(detail, collection);
  const advertised = detail?._links?.['urn:magrathea-git:rel:review-files']?.href;
  if (!conversation || typeof advertised !== 'string') return null;
  try {
    const files = new URL('files', conversation);
    return new URL(advertised, conversation).href === files.href ? files : null;
  } catch { return null; }
}

const LOCATION_REL = 'urn:magrathea-git:rel:review-file-location';
const CURRENT_LOCATION_REL = 'urn:magrathea-git:rel:current-review-file-location';
const PATCH_REL = 'urn:magrathea-git:rel:recorded-review-patch';
const PATCH_SUMMARY_REL = 'urn:magrathea-git:rel:recorded-review-patch-summary';

export function reviewPatchUrl(files) {
  return new URL(files.href + '/patch');
}

export function reviewPatchSummaryUrl(files) {
  return new URL(files.href + '/patch-summary');
}

export function reviewFileLocationResource(detail, collection, commentId) {
  const files = reviewFilesResource(detail, collection);
  const template = detail?._links?.[LOCATION_REL];
  if (!files || !isCommentId(commentId) || template?.templated !== true
      || typeof template.href !== 'string') return null;
  try {
    const expected = files.href + '/at/{comment}';
    return new URL(template.href, files).href === new URL(expected).href
      ? new URL(files.href + '/at/' + commentId) : null;
  } catch { return null; }
}

export function canFollowCommentLocation(comment, detail, collection) {
  const expected = reviewFileLocationResource(detail, collection, comment.id);
  return Boolean(comment.anchor && expected && matchesHref(comment._links?.[LOCATION_REL], expected));
}

export function isReviewFilePage(page) {
  return Number.isInteger(page) && page >= 1 && page <= 128;
}

export function reviewFilesUrl(resource, filePage, after) {
  const url = new URL(resource);
  if (filePage > 1) url.searchParams.set('filePage', String(filePage));
  if (after) url.searchParams.set('after', after);
  return url;
}

const positive = number => Number.isSafeInteger(number) && number > 0;
function validDiffRow(row) {
  if (typeof row?.text !== 'string') return false;
  switch (row.kind) {
    case 'ADD': return positive(row.newLine) && row.oldLine == null;
    case 'REMOVE': return positive(row.oldLine) && row.newLine == null;
    case 'CONTEXT': return positive(row.oldLine) && positive(row.newLine);
    case 'HUNK': case 'NOTE': return row.newLine == null && row.oldLine == null;
    default: return false;
  }
}

export function reviewFilesPage(page, route, resource, detail) {
  const locating = route.fileComment != null;
  const filePage = locating ? page?.filePage : route.filePage ?? 1;
  const url = locating ? new URL(resource.href + '/at/' + route.fileComment) : reviewFilesUrl(resource, filePage);
  const comments = conversationPage(page, route, url);
  if (!comments || page.target !== detail.targetTip || page.head !== detail.sourceTip
    || !isReviewFilePage(filePage) || (page.filePage ?? 1) !== filePage
    || !isRecordedCommit(page.target) || !isRecordedCommit(page.head)
    || typeof page.truncated !== 'boolean' || !Array.isArray(page.files) || page.files.length > 32) return null;
  if (page.graphStatus === 'COMPLETE') {
    if (!isRecordedCommit(page.base)) return null;
  } else if (!['UNRELATED', 'MULTIPLE_BASES', 'LIMIT_EXCEEDED'].includes(page.graphStatus)
      || page.base != null || page.files.length) return null;
  let rows = 0;
  for (const file of page.files) {
    if (typeof file?.path !== 'string' || typeof file.change !== 'string' || typeof file.status !== 'string'
        || !Array.isArray(file.lines) || (file.status !== 'TEXT' && file.lines.length)) return null;
    rows += file.lines.length;
    if (rows > 4096 || !file.lines.every(validDiffRow)) return null;
  }
  for (const comment of comments.comments) {
    const a = comment.anchor;
    if (!a || a.target !== page.target || a.base !== page.base || a.head !== page.head
        || !page.files.some(file => file.path === a.path)) return null;
  }
  const selected = page.selectedComment;
  let currentLocation = null;
  if (locating) {
    const a = selected?.anchor;
    if (comments.comments.length || page._links?.next || !matchesHref(page._links?.self, url)
        || !isReviewComment(selected) || selected.id !== route.fileComment || !a
        || a.target !== page.target || a.base !== page.base || a.head !== page.head
        || !page.files.some(file => file.path === a.path && file.status === 'TEXT'
          && file.lines.some(line => a.side === 'LEFT' ? line.kind === 'REMOVE' && line.oldLine === a.line
            : line.kind === 'ADD' && line.newLine === a.line))) return null;
    const expected = new URL(url.href + '/current');
    if (matchesHref(page._links?.[CURRENT_LOCATION_REL], expected)) currentLocation = expected.href;
  } else if (selected !== undefined) return null;
  const previous = page._links?.['previous-files'];
  const next = page._links?.['next-files'];
  if (filePage > 1 ? !matchesWindow(previous, resource, filePage - 1) : previous != null) return null;
  if (next != null && (page.files.length !== 32 || !matchesWindow(next, resource, filePage + 1))) return null;
  const patch = reviewPatchUrl(resource);
  const patchHref = page.graphStatus === 'COMPLETE' && page.files.length && matchesHref(page._links?.[PATCH_REL], patch)
    ? patch.href : null;
  const summary = reviewPatchSummaryUrl(resource);
  const patchSummaryHref = page.graphStatus === 'COMPLETE' && page.files.length && matchesHref(page._links?.[PATCH_SUMMARY_REL], summary)
    ? summary.href : null;
  const files = page.files.map(file => ({ ...file, ...diffFileVersionHrefs(file, page, resource.origin) }));
  return { ...page, ...comments, files, filePage, currentLocation, patchHref, patchSummaryHref,
    previousFiles: previous ? filePage - 1 : null, nextFiles: next ? filePage + 1 : null };
}

export function reviewCurrentLocation(page, route, expected, recorded) {
  if (page?.repositoryId !== route.repositoryId || page.pullRequestId !== route.pullRequestId
      || page.commentId !== route.fileComment || !matchesHref(page._links?.self, expected)
      || !validLineAnchor(recorded)) return null;
  if (page.status === 'MATCHED') {
    const position = page.position;
    const pathMatch = page.pathMatch === undefined ? 'SAME_PATH' : page.pathMatch;
    if (!validLineAnchor(position) || position.side !== recorded.side || !isReviewFilePage(page.filePage)
        || !['SAME_PATH', 'RENAMED'].includes(pathMatch)
        || (pathMatch === 'SAME_PATH') !== (position.path === recorded.path)) return null;
    return { status: page.status, position, filePage: page.filePage, pathMatch };
  }
  return ['OUTDATED', 'AMBIGUOUS', 'AMBIGUOUS_PATH', 'UNAVAILABLE'].includes(page.status)
    && page.position === undefined && page.filePage === undefined && page.pathMatch === undefined ? { status: page.status } : null;
}

function matchesWindow(link, resource, requested) {
  return isReviewFilePage(requested) && matchesHref(link, reviewFilesUrl(resource, requested));
}

function matchesHref(link, expected) {
  if (typeof link?.href !== 'string') return false;
  try { return new URL(link.href, expected).href === expected.href; }
  catch { return false; }
}

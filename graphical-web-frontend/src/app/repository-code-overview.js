// Pure repository-code projection for BL-REQWEB-FORGE-UX-STRUCTURE-v1.
// Network access and rendering stay in adapter/application layers; this module
// only derives truthful view data from already fetched backend representations.

const FILE_ENTRY_KINDS = new Set([
  'BLOB',
  'EXECUTABLE_BLOB',
  'FILE',
  'REGULAR_FILE',
]);

const REF_PREFIXES = [
  'refs/heads/',
  'refs/tags/',
  'refs/remotes/',
];

function nonBlankString(value) {
  if (typeof value !== 'string') {
    return null;
  }
  const normalized = value.trim();
  return normalized === '' ? null : normalized;
}

function compareText(left, right) {
  if (left < right) {
    return -1;
  }
  if (left > right) {
    return 1;
  }
  return 0;
}

function descriptionNameRank(path) {
  const normalized = path.toLowerCase();
  if (normalized === 'readme.md') {
    return 0;
  }
  if (normalized === 'readme') {
    return 1;
  }
  if (/^readme\..+$/i.test(path)) {
    return 2;
  }
  if (normalized === 'project.md') {
    return 3;
  }
  return null;
}

function isRootFileEntry(entry) {
  const path = nonBlankString(entry?.path);
  if (path == null || path.includes('/') || path.includes('\\')) {
    return false;
  }
  const kind = nonBlankString(entry?.kind)?.toUpperCase();
  return kind != null && FILE_ENTRY_KINDS.has(kind);
}

/**
 * Selects one plain-text project-description candidate from a root tree page.
 * README.md wins case-insensitively, followed by other README names and then
 * project.md. Ordering is independent of backend entry order.
 */
export function selectProjectDescriptionCandidate(tree) {
  const treePath = nonBlankString(tree?.treePath);
  if (treePath != null || !Array.isArray(tree?.entries)) {
    return null;
  }

  const candidates = tree.entries
    .filter(isRootFileEntry)
    .map((entry) => {
      const path = nonBlankString(entry.path);
      return {
        path,
        rank: descriptionNameRank(path),
      };
    })
    .filter(({ rank }) => rank != null)
    .sort((left, right) => (
      left.rank - right.rank
      || Number(left.path !== 'README.md') - Number(right.path !== 'README.md')
      || compareText(left.path.toLowerCase(), right.path.toLowerCase())
      || compareText(left.path, right.path)
    ));

  return candidates.length === 0 ? null : { path: candidates[0].path };
}

function shortRefName(name) {
  const prefix = REF_PREFIXES.find((candidate) => name.startsWith(candidate));
  return prefix == null ? name : name.slice(prefix.length);
}

function projectCurrentRef(tree, commits) {
  const name = nonBlankString(tree?.ref) ?? nonBlankString(commits?.ref);
  return name == null
    ? null
    : { name, shortName: shortRefName(name) };
}

function historyMatchesTreeRef(tree, commits) {
  const treeRef = nonBlankString(tree?.ref);
  const historyRef = nonBlankString(commits?.ref);
  return treeRef == null || historyRef == null || treeRef === historyRef;
}

function projectLatestCommit(tree, commits) {
  const firstHistoryCommit = Array.isArray(commits?.commits)
    ? commits.commits[0]
    : null;
  const historyObjectId = historyMatchesTreeRef(tree, commits)
    ? nonBlankString(commits?.capturedTip)
      ?? nonBlankString(firstHistoryCommit?.objectId)
    : null;
  const objectId = historyObjectId
    ?? nonBlankString(tree?.capturedTip)
    ?? nonBlankString(tree?.commitId);

  return objectId == null
    ? null
    : { objectId, shortId: objectId.slice(0, 12) };
}

/**
 * Decodes a standard-base64 payload as strict UTF-8. The only runtime helpers
 * consulted are guarded atob/TextDecoder globals. null means decoding is not
 * available or the payload is not valid base64 UTF-8; an empty string is a
 * successfully decoded empty file.
 */
export function decodeBase64Utf8(content) {
  if (typeof content !== 'string') {
    return null;
  }

  const runtime = typeof globalThis === 'object' ? globalThis : null;
  if (typeof runtime?.atob !== 'function'
    || typeof runtime?.TextDecoder !== 'function') {
    return null;
  }

  try {
    const compact = content.replace(/[\t\n\f\r ]/g, '');
    const binary = runtime.atob(compact);
    const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0));
    return new runtime.TextDecoder('utf-8', { fatal: true }).decode(bytes);
  } catch {
    return null;
  }
}

function unavailableDescription(candidate, request) {
  return {
    status: 'unavailable',
    candidate,
    request,
    source: null,
    content: '',
  };
}

function projectDescription(tree, input) {
  const candidate = selectProjectDescriptionCandidate(tree);
  if (candidate == null) {
    return {
      status: 'absent',
      candidate: null,
      request: null,
      source: null,
      content: '',
    };
  }

  const commitId = nonBlankString(tree?.commitId)
    ?? nonBlankString(tree?.capturedTip);
  const request = commitId == null
    ? null
    : { path: candidate.path, commitId };

  if (request == null || input.descriptionUnavailable === true) {
    return unavailableDescription(candidate, request);
  }

  const hasFileResponse = Object.prototype.hasOwnProperty.call(input, 'descriptionFile')
    && input.descriptionFile !== undefined;
  if (!hasFileResponse) {
    return {
      status: 'not-loaded',
      candidate,
      request,
      source: null,
      content: '',
    };
  }

  const file = input.descriptionFile;
  const responsePath = nonBlankString(file?.path);
  const responseCommitId = nonBlankString(file?.commitId);
  if (responsePath !== request.path || responseCommitId !== request.commitId) {
    return unavailableDescription(candidate, request);
  }

  const content = decodeBase64Utf8(file?.content);
  if (content == null) {
    return unavailableDescription(candidate, request);
  }

  return {
    status: content === '' ? 'empty' : 'available',
    candidate,
    request,
    source: { path: responsePath, commitId: responseCommitId },
    content,
  };
}

/**
 * Builds the reusable repository Code overview view model.
 *
 * Inputs are the raw tree/commit-history/file representations. descriptionFile
 * is omitted while no file has been fetched; pass descriptionUnavailable after
 * a failed fetch. No fallback ref, commit author, or commit message is created.
 */
export function createRepositoryCodeOverview(input = {}) {
  const tree = input?.tree && typeof input.tree === 'object' ? input.tree : null;
  const commits = input?.commits && typeof input.commits === 'object'
    ? input.commits
    : null;

  return {
    entries: Array.isArray(tree?.entries) ? [...tree.entries] : [],
    currentRef: projectCurrentRef(tree, commits),
    latestCommit: projectLatestCommit(tree, commits),
    projectDescription: projectDescription(tree, input ?? {}),
  };
}

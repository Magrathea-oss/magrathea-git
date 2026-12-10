import { decodeBase64Utf8 } from './repository-code-overview.js';
import { repositoryOnboarding } from './repository-onboarding.js';

const RELATIONS = {
  'initialize-upload': { relation: 'upload-first-file', endpoint: 'first-file-upload' },
  upload: { relation: 'upload-file', endpoint: 'file-upload' },
  'upload-batch': { relation: 'upload-files', endpoint: 'files-upload' },
  replace: { relation: 'replace-file', endpoint: 'file-replace' },
  initialize: { relation: 'create-first-file', endpoint: 'first-file' },
  create: { relation: 'create-file', endpoint: 'file-create' },
  edit: { relation: 'edit-file', endpoint: 'file-edit' },
  move: { relation: 'move-file', endpoint: 'file-move' },
  copy: { relation: 'copy-file', endpoint: 'file-copy' },
  delete: { relation: 'delete-file', endpoint: 'file-delete' },
};
const OBJECT_ID = /^[a-f0-9]{40}$/u;
export const MAX_UPLOAD_BYTES = 1024 * 1024;
export const MAX_BATCH_FILES = 16;

export function fileUploadOperation(operation) {
  return ['initialize-upload', 'upload', 'replace'].includes(operation);
}

export function newFileOperation(operation) {
  return ['initialize', 'initialize-upload', 'create', 'upload'].includes(operation);
}

export function hasFileDestinationPath(operation) {
  return operation === 'move' || operation === 'copy';
}

export function fileChangeSelection(state, operation, origin = globalThis.location?.origin ?? 'http://localhost') {
  if (operation === 'initialize' || operation === 'initialize-upload') return firstFileSelection(state, operation, origin);
  const route = state?.route;
  const creating = newFileOperation(operation);
  const envelope = creating ? state?.tree : state?.blob;
  const snapshot = envelope?.tooLarge && (operation === 'replace' || hasFileDestinationPath(operation))
    ? envelope.replacement : envelope?.representation;
  if (!route || !Object.hasOwn(RELATIONS, operation) || envelope?.loading || envelope?.offline
    || !snapshot || snapshot.repositoryId !== route.repositoryId
    || typeof snapshot.commitId !== 'string' || !OBJECT_ID.test(snapshot.commitId)
    || (route.commitId ?? state.selectedCommitId) !== snapshot.commitId) return null;

  const choices = operation === 'copy' ? snapshot.copyChoices ?? snapshot : snapshot;
  if (typeof choices.editBranch !== 'string' || !choices.editBranch.startsWith('refs/heads/')) return null;

  let path;
  if (creating) {
    if (!['repository-code', 'repository-revision-code', 'repository-tree'].includes(route.kind)) return null;
    path = route.kind === 'repository-tree' ? route.pathSegments.join('/') : '';
    if (snapshot.treePath !== path) return null;
  } else {
    if (route.kind !== 'repository-blob') return null;
    path = route.pathSegments.join('/');
    if (snapshot.path !== path) return null;
  }

  const governed = Object.hasOwn(choices, 'newFileBranches');
  const href = admittedHref(snapshot, route.repositoryId, operation, origin, governed);
  if (!href) return null;
  const content = operation === 'edit' ? decodeBase64Utf8(snapshot.content) : '';
  if (content === null) return null;
  const branches = Array.isArray(choices.editBranches) ? choices.editBranches : [];
  if (branches.some(ref => typeof ref !== 'string' || !ref.startsWith('refs/heads/'))) return null;
  const newBranchNames = governed ? choices.newFileBranches : null;
  if (governed && (!Array.isArray(newBranchNames) || newBranchNames.some(name => typeof name !== 'string' || !name))) return null;
  if (!branches.length && (!governed || !newBranchNames.length)) return null;
  const defaultBranch = typeof choices.defaultEditBranch === 'string' && choices.defaultEditBranch.startsWith('refs/heads/')
    ? choices.defaultEditBranch : null;
  const batchHref = operation === 'upload'
    ? admittedHref(snapshot, route.repositoryId, 'upload-batch', origin, governed) : null;
  return { operation, href, branch: choices.editBranch, commitId: snapshot.commitId, path, content,
    branches, defaultBranch, newBranchNames, ...(batchHref ? { batchHref } : {}) };
}

function firstFileSelection(state, operation, origin) {
  const route = state?.route;
  if (route?.kind !== 'repository-code' || state.selectionPinned || state.selectedCommitId != null
    || state.representation?.repositoryId !== route.repositoryId) return null;
  const onboarding = repositoryOnboarding(state.representation, state.refs);
  if (onboarding.status !== 'empty') return null;
  const href = admittedHref(state.refs.representation, route.repositoryId, operation, origin);
  return href ? { operation, href, branch: onboarding.ref, path: '', content: '' } : null;
}

function admittedHref(snapshot, repositoryId, operation, origin, governed = false) {
  const { relation, endpoint } = RELATIONS[operation];
  const link = snapshot._links?.['urn:magrathea-git:rel:' + (governed ? 'governed-' : '') + relation];
  if (typeof link?.href !== 'string' || link.templated === true) return null;
  try {
    const expected = new URL('/api/repositories/' + repositoryId + '/' + endpoint + (governed ? '/governed' : ''), origin);
    return new URL(link.href, origin).href === expected.href ? link.href : null;
  } catch {
    return null;
  }
}

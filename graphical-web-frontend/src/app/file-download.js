import { format, isRepositoryCodeOverview } from './route-codec.js';
import { repositoryRevisions } from './repository-revisions.js';

const suffix = '{?commitId,path}';
const DIFF_VERSION_RESOURCES = new Map([['FILE', 'file'], ['SYMLINK', 'symlink'], ['SUBMODULE', 'submodule']]);
const archiveFormats = {
  zip: { relation: 'source-archive', key: 'sourceArchive', mediaType: 'application/zip', extension: '.zip' },
  'tar.gz': { relation: 'source-archive-tar-gz', key: 'sourceArchiveTarGz', mediaType: 'application/gzip', extension: '.tar.gz' },
};

export function archiveFormat(format) {
  return Object.hasOwn(archiveFormats, format) ? archiveFormats[format] : null;
}

export function fileTemplate(repository, resource, origin = globalThis.location?.origin) {
  const link = repository?._links?.['urn:magrathea-git:rel:' + resource];
  if (!origin || link?.templated !== true || typeof link.href !== 'string' || !link.href.endsWith(suffix)) return null;
  const path = '/api/repositories/' + repository.repositoryId + '/' + resource;
  try {
    const url = new URL(link.href.slice(0, -suffix.length), origin);
    return url.href === origin + path ? path + suffix : null;
  } catch { return null; }
}

export function fileBrowseTemplate(repository, origin = globalThis.location?.origin) {
  return fileTemplate(repository, 'file', origin);
}

export function submoduleBrowseTemplate(repository, origin = globalThis.location?.origin) {
  return fileTemplate(repository, 'submodule', origin);
}

export function exactFileReadHref(href, repositoryId, commitId, path, origin = globalThis.location?.origin) {
  return exactEntryReadHref('file', href, repositoryId, commitId, path, origin);
}

export function exactSubmoduleReadHref(href, repositoryId, commitId, path, origin = globalThis.location?.origin) {
  return exactEntryReadHref('submodule', href, repositoryId, commitId, path, origin);
}

export function exactEntryReadHref(resource, href, repositoryId, commitId, path, origin = globalThis.location?.origin) {
  if (!origin || typeof href !== 'string' || href.trim() === '') return null;
  try {
    const url = new URL(href, origin);
    return url.origin === origin && !url.username && !url.password && !url.hash
      && url.pathname === `/api/repositories/${repositoryId}/${resource}`
      && url.searchParams.size === 2 && url.searchParams.get('commitId') === commitId
      && url.searchParams.get('path') === path ? url.href : null;
  } catch { return null; }
}

function diffVersionHref(file, side, commitId, repositoryId, origin) {
  const before = side === 'before';
  if (!commitId || file.status === 'UNADDRESSABLE_PATH' || file.change === (before ? 'ADD' : 'DELETE')) return null;
  const version = file[side];
  const path = before && ['RENAME', 'COPY'].includes(file.change) ? file.oldPath : file.path;
  const link = version?._links?.self;
  const resource = DIFF_VERSION_RESOURCES.get(version?.kind);
  if (typeof path !== 'string' || path !== version?.path || !resource || link?.templated !== false
      || !exactEntryReadHref(resource, link.href, repositoryId, commitId, path, origin)) return null;
  try {
    return format({ kind: resource === 'file' ? 'repository-blob' : 'repository-' + resource,
      repositoryId, commitId, pathSegments: path.split('/') });
  } catch { return null; }
}

export function diffFileVersionHrefs(file, { repositoryId, base, head }, origin = globalThis.location?.origin) {
  return { beforeHref: diffVersionHref(file, 'before', base, repositoryId, origin),
    afterHref: diffVersionHref(file, 'after', head, repositoryId, origin) };
}

export function linkedEntryResource(kind) {
  return kind === 'GITLINK' ? 'submodule' : kind === 'SYMLINK' ? 'symlink' : null;
}

export function linkedEntryReadHref(entry, repositoryId, commitId) {
  const resource = linkedEntryResource(entry?.kind);
  const link = entry?._links?.['urn:magrathea-git:rel:' + resource];
  if (!resource || link?.templated !== false) return null;
  return exactEntryReadHref(resource, link.href, repositoryId, commitId, entry.path);
}

export function entryFileReadHref(entry, repositoryId, commitId) {
  const link = entry?._links?.['urn:magrathea-git:rel:file'];
  if (link?.templated !== false) return null;
  return exactFileReadHref(link.href, repositoryId, commitId, entry?.path);
}

export function fileDownloadTemplate(repository, origin = globalThis.location?.origin) {
  return fileTemplate(repository, 'file-download', origin);
}

export function fileRawTemplate(repository, origin = globalThis.location?.origin) {
  return fileTemplate(repository, 'file-raw', origin);
}

export function sourceArchiveTemplate(repository, origin = globalThis.location?.origin, format = 'zip') {
  const representation = archiveFormat(format);
  return representation ? fileTemplate(repository, representation.relation, origin) : null;
}

export function selectedSourceArchive(state, format = 'zip') {
  const template = state?.code?.[archiveFormat(format)?.key];
  const route = state?.route;
  const directory = route?.kind === 'repository-tree';
  if (!template || (!directory && !isRepositoryCodeOverview(route))) return null;
  const path = directory ? route.pathSegments.join('/') : '';
  const envelope = directory ? state.tree : state.rootTree;
  const snapshot = envelope?.representation;
  if (!snapshot || envelope.loading || envelope.offline || snapshot.treePath !== path
      || snapshot.repositoryId !== state.representation?.repositoryId
      || !/^[0-9a-f]{40}$/u.test(snapshot.commitId)
      || (route.commitId != null && route.commitId !== snapshot.commitId)) return null;
  return { template, commitId: snapshot.commitId, path };
}

export function selectedTagSourceArchive(state, format, exactRef) {
  const template = state?.code?.[archiveFormat(format)?.key];
  const route = state?.route;
  if (!template || route?.kind !== 'repository-tags'
      || route.repositoryId !== state.representation?.repositoryId) return null;
  const envelope = state.tagInventory;
  const [window] = repositoryRevisions(state.representation, envelope, envelope?.query || undefined, 'tags') ?? [];
  const tag = window?.options.find(option => option.ref === exactRef);
  return tag?.selectable ? { template, commitId: tag.commitId, path: '' } : null;
}

export function selectedCommitPatch(state, origin = globalThis.location?.origin) {
  return selectedCommitDownload(state, origin, 'commit-patch');
}

export function selectedCommitMailboxPatch(state, origin = globalThis.location?.origin) {
  return selectedCommitDownload(state, origin, 'commit-mailbox-patch');
}

function selectedCommitDownload(state, origin, resource) {
  const route = state?.route;
  const entry = state?.commitDetail;
  const detail = entry?.representation;
  if (!origin || route?.kind !== 'repository-commit' || entry?.loading || entry?.offline || !detail
      || detail.repositoryId !== route.repositoryId || detail.repositoryId !== state.representation?.repositoryId
      || detail.objectId !== route.objectId || !Array.isArray(detail.parents)) return null;
  const base = detail.base ?? null;
  if (base !== (route.parentId ?? detail.parents[0] ?? null) || (base != null && !detail.parents.includes(base))) return null;
  const mailbox = resource === 'commit-mailbox-patch';
  if (mailbox && detail.parents.length > 1) return null;
  const parent = mailbox ? null : base;
  const link = detail._links?.[`urn:magrathea-git:rel:${resource}`];
  if (link?.templated === true || typeof link?.href !== 'string') return null;
  try {
    const url = new URL(link.href, origin);
    return url.origin === origin && !url.username && !url.password && !url.hash
      && url.pathname === `/api/repositories/${detail.repositoryId}/${resource}`
      && url.searchParams.size === (parent == null ? 1 : 2)
      && url.searchParams.get('commitId') === detail.objectId
      && url.searchParams.get('parentId') === parent ? url.href : null;
  } catch { return null; }
}

export function rawFileHref(template, commitId, path) {
  if (typeof template !== 'string' || !template.endsWith(suffix)) return null;
  return `${template.slice(0, -suffix.length)}?commitId=${encodeURIComponent(commitId)}&path=${encodeURIComponent(path)}`;
}

export async function readRawText(response) {
  if (!response.ok) {
    const error = new Error('Raw text unavailable');
    error.status = response.status;
    throw error;
  }
  const length = response.headers.get('Content-Length');
  if (!/^text\/plain;\s*charset=utf-8$/iu.test(response.headers.get('Content-Type') ?? '')
      || response.headers.get('Content-Disposition') !== 'inline'
      || !/^\d+$/u.test(length ?? '') || Number(length) > 1024 * 1024) throw new Error('Invalid raw response');
  const bytes = await response.arrayBuffer();
  if (bytes.byteLength !== Number(length)) throw new Error('Incomplete raw response');
  return new TextDecoder('utf-8', { fatal: true }).decode(bytes);
}

export const MAXIMUM_FILE_ATTACHMENT_BYTES = 32 * 1024 * 1024;

export function attachmentMetadata(response, { mediaType = 'application/octet-stream', maximumBytes = MAXIMUM_FILE_ATTACHMENT_BYTES } = {}) {
  if (response.status !== 200) {
    const error = new Error('File download unavailable');
    error.status = response.status;
    throw error;
  }
  const headers = response.headers;
  const length = headers.get('Content-Length');
  const disposition = headers.get('Content-Disposition') ?? '';
  const encoded = /;\s*filename\*=UTF-8''([^;]+)/iu.exec(disposition)?.[1];
  if (headers.get('Content-Type') !== mediaType || !/^attachment;/iu.test(disposition)
      || !encoded || !/^\d+$/u.test(length ?? '') || Number(length) > maximumBytes) throw new Error('Invalid file attachment');
  const name = decodeURIComponent(encoded);
  if (name === '.' || name === '..' || /[/\\\p{Cc}\p{Cf}]/u.test(name)) throw new Error('Invalid attachment filename');
  return { name, length: Number(length) };
}

export async function readAttachment(response, options) {
  const { name, length } = attachmentMetadata(response, options);
  const blob = await response.blob();
  if (blob.size !== length) throw new Error('Incomplete file attachment');
  return { name, blob };
}

export function readNativeAttachment(response, href, options) {
  const { name } = attachmentMetadata(response, options);
  if (response.headers.get('Accept-Ranges') !== 'bytes') throw new Error('The attachment cannot be resumed');
  return { name, href };
}

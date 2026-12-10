import { archiveFormat, exactFileReadHref, rawFileHref, readAttachment, readNativeAttachment, readRawText } from './file-download.js';
import { matchesApproval, matchesMergeReceipt } from './review-evidence.js';
import { matchesCloseReceipt } from './review-closing.js';
import { matchesThreadResult } from './review-threads.js';
import { matchesSubmittedComment } from './review-conversation.js';
import { readRepositoryHeadProblem, readRepositoryProblem } from './repository-read-problem.js';
import { hasFileDestinationPath } from './repository-file-edit.js';
import { BRANCH_ACTIVITY_TEMPLATE_SUFFIX, BRANCH_ACTIVITY_FILTERS, branchActivityDate,
  BRANCH_INTEGRATION_TEMPLATE_SUFFIX, BRANCH_INTEGRATION_FILTERS, branchInventoryTemplateSuffix,
  TAG_EXACT_OBJECT_TEMPLATE_SUFFIX, TAG_ORDER_TEMPLATE_SUFFIX, TAG_REACHABILITY_TEMPLATE_SUFFIX, tagInventoryTemplateSuffix } from './repository-revisions.js';

// hal-client.js — shared same-origin HAL handling over an explicit request
// transport or the strict caller-owned bearer transport used by production
// (REQ-WEB-020).

// HATEOAS mutation rels advertised by the namespace-catalog REST API. Each
// create-* affordance is an authorization-filtered link the current principal
// may presently attempt; a missing affordance never acts as an enforcement
// boundary and the client never synthesizes a route where a link is absent.
export const CREATE_ROOT_GROUP_REL = 'urn:magrathea-git:rel:create-root-group';
export const CREATE_SUBGROUP_REL = 'urn:magrathea-git:rel:create-subgroup';
export const CREATE_REPOSITORY_REL = 'urn:magrathea-git:rel:create-repository';

const CANONICAL_UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const REPOSITORY_CREATION_STORAGE_PREFIX = 'magrathea.repository-creation.v1:';
const COMMIT_TRAVERSAL_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor}';
const COMMIT_PATH_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path}';
const COMMIT_CHANGED_TEXT_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText}';
const COMMIT_PATCH_PATTERN_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText,patchPattern}';
const COMMIT_CHANGED_OBJECT_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText,patchPattern,changedObject}';
const COMMIT_TYPE_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText,patchPattern,changedObject,commitType}';
const COMMIT_RANGE_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText,patchPattern,changedObject,commitType,excludeCommit}';
const COMMIT_PATH_HISTORY_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText,patchPattern,changedObject,commitType,excludeCommit,pathHistory}';
const COMMIT_ANCESTRY_PATH_SUFFIX = '{?commitId,author,message,since,until,traversal,cursor,path,changedText,patchPattern,changedObject,commitType,excludeCommit,pathHistory,ancestryPath}';

export function supportsAncestryPath(template) {
  return typeof template === 'string' && template.endsWith(COMMIT_ANCESTRY_PATH_SUFFIX);
}

export function supportsFullPathHistory(template) {
  return supportsAncestryPath(template) || (typeof template === 'string' && template.endsWith(COMMIT_PATH_HISTORY_SUFFIX));
}

export function supportsCommitRange(template) {
  return supportsFullPathHistory(template) || (typeof template === 'string' && template.endsWith(COMMIT_RANGE_SUFFIX));
}

export function supportsCommitType(template) {
  return supportsCommitRange(template) || (typeof template === 'string' && template.endsWith(COMMIT_TYPE_SUFFIX));
}

export function supportsCommitChangedObject(template) {
  return supportsCommitType(template) || (typeof template === 'string' && template.endsWith(COMMIT_CHANGED_OBJECT_SUFFIX));
}

export function supportsCommitPatchPattern(template) {
  return supportsCommitChangedObject(template) || (typeof template === 'string' && template.endsWith(COMMIT_PATCH_PATTERN_SUFFIX));
}

export function supportsCommitChangedText(template) {
  return supportsCommitPatchPattern(template) || (typeof template === 'string' && template.endsWith(COMMIT_CHANGED_TEXT_SUFFIX));
}

const SEARCH_PATH_SUFFIX = '{?commitId,q,path}';
const FILENAME_SEARCH_PAGE_SUFFIX = '{?commitId,q,path,page}';
const CODE_SEARCH_MATCH_SUFFIX = '{?commitId,q,path,match}';
const BLAME_WHITESPACE_SUFFIX = '{?commitId,path,start,mode,movement,whitespace}';
const BLAME_TRAVERSAL_SUFFIX = '{?commitId,path,start,mode,movement,whitespace,traversal}';
const COMMIT_DETAIL_WHITESPACE_SUFFIX = '{?commitId,parentId,whitespace}';
const COMMIT_DETAIL_FILE_PAGE_SUFFIX = '{?commitId,parentId,whitespace,filePage}';
const COMMIT_DETAIL_FILE_FILTER_SUFFIX = '{?commitId,parentId,whitespace,filePage,fileFilter}';
const COMMIT_DETAIL_COPIES_SUFFIX = '{?commitId,parentId,whitespace,filePage,fileFilter,copies}';
const COMMIT_DETAIL_CONTEXT_SUFFIX = '{?commitId,parentId,whitespace,filePage,fileFilter,copies,context}';
const COMPARISON_SUFFIX = '{?base,head,method,commitPage,filePage,copies,path,whitespace}';
const COMPARISON_CONTEXT_SUFFIX = '{?base,head,method,commitPage,filePage,copies,path,whitespace,context}';
const COMPARISON_SIDE_SUFFIX = '{?base,head,method,commitPage,filePage,copies,path,whitespace,context,commitSide}';
const COMPARISON_ANCESTOR_SUFFIX = '{?base,head,method,commitPage,filePage,copies,path,whitespace,context,commitSide,ancestor}';
const COMPARISON_EQUIVALENCE_SUFFIX = '{?base,head,method,commitPage,filePage,copies,path,whitespace,context,commitSide,ancestor,patchEquivalence}';
const COMPARISON_RENAME_SUFFIX = '{?base,head,method,commitPage,filePage,copies,path,whitespace,context,commitSide,ancestor,patchEquivalence,renames}';
const FILE_HISTORY_TRAVERSAL_SUFFIX = '{?commitId,path,since,until,cursor,traversal}';

export function supportsSearchPath(template) {
  return supportsCodeSearchWholeWord(template) || (typeof template === 'string'
    && (template.endsWith(SEARCH_PATH_SUFFIX) || template.endsWith(FILENAME_SEARCH_PAGE_SUFFIX)));
}

export function supportsCodeSearchWholeWord(template) {
  return typeof template === 'string' && template.endsWith(CODE_SEARCH_MATCH_SUFFIX);
}

export function supportsBlameWhitespace(template) {
  return supportsBlameTraversal(template) || (typeof template === 'string' && template.endsWith(BLAME_WHITESPACE_SUFFIX));
}

export function supportsBlameTraversal(template) {
  return typeof template === 'string' && template.endsWith(BLAME_TRAVERSAL_SUFFIX);
}

export function supportsCommitDetailWhitespace(template) {
  return supportsCommitDetailFilePages(template) || (typeof template === 'string' && template.endsWith(COMMIT_DETAIL_WHITESPACE_SUFFIX));
}

export function supportsCommitDetailFilePages(template) {
  return supportsCommitDetailFileFilter(template) || (typeof template === 'string' && template.endsWith(COMMIT_DETAIL_FILE_PAGE_SUFFIX));
}

export function supportsCommitDetailFileFilter(template) {
  return supportsCommitDetailCopies(template) || (typeof template === 'string' && template.endsWith(COMMIT_DETAIL_FILE_FILTER_SUFFIX));
}

export function supportsCommitDetailCopies(template) {
  return supportsCommitDetailContext(template) || (typeof template === 'string' && template.endsWith(COMMIT_DETAIL_COPIES_SUFFIX));
}

export function supportsCommitDetailContext(template) {
  return typeof template === 'string' && template.endsWith(COMMIT_DETAIL_CONTEXT_SUFFIX);
}

export function supportsComparisonContext(template) {
  return supportsComparisonCommitSide(template) || (typeof template === 'string' && template.endsWith(COMPARISON_CONTEXT_SUFFIX));
}

export function supportsComparisonCommitSide(template) {
  return supportsComparisonAncestor(template) || (typeof template === 'string' && template.endsWith(COMPARISON_SIDE_SUFFIX));
}

export function supportsComparisonAncestor(template) {
  return supportsComparisonPatchEquivalence(template) || (typeof template === 'string' && template.endsWith(COMPARISON_ANCESTOR_SUFFIX));
}

export function supportsComparisonPatchEquivalence(template) {
  return supportsComparisonRenameMode(template) || (typeof template === 'string' && template.endsWith(COMPARISON_EQUIVALENCE_SUFFIX));
}

export function supportsComparisonRenameMode(template) {
  return typeof template === 'string' && template.endsWith(COMPARISON_RENAME_SUFFIX);
}

export function supportsFileHistoryTraversal(template) {
  return typeof template === 'string' && template.endsWith(FILE_HISTORY_TRAVERSAL_SUFFIX);
}

export function supportsCommitPath(template) {
  return supportsCommitChangedText(template) || (typeof template === 'string' && template.endsWith(COMMIT_PATH_SUFFIX));
}

export function supportsCommitTraversal(template) {
  return supportsCommitPath(template) || (typeof template === 'string' && template.endsWith(COMMIT_TRAVERSAL_SUFFIX));
}

export function createHalClient({ getToken, request: explicitRequest, repositoryCreationStorage }) {
  // The caller can supply tab storage for development creation attempts.
  // Each entry binds the advertised POST path and the name-only request.
  const pendingMutationKeys = new Map();

  async function authenticatedRequest(path, init = {}) {
    const token = getToken();
    if (typeof token !== 'string' || token.trim().length === 0) {
      throw new Error('a non-blank bearer token is required');
    }

    const headers = new Headers(init.headers ?? {});
    headers.set('Authorization', `Bearer ${token}`);
    return fetch(path, { ...init, headers, credentials: 'omit', mode: 'same-origin', redirect: 'error' });
  }

  // Only an explicitly supplied path/init transport replaces the production
  // bearer request. The HAL, origin, mutation, and idempotency rules stay here.
  const request = explicitRequest ?? authenticatedRequest;

  async function readJson(response, includeRepositoryProblem = false) {
    if (!response.ok) {
      const error = new Error(`backend request failed (${response.status})`);
      error.status = response.status;
      if (includeRepositoryProblem) Object.assign(error, await readRepositoryProblem(response));
      throw error;
    }
    return response.json();
  }

  function toRelative(href) {
    if (typeof href !== 'string' || href.trim().length === 0) {
      throw new TypeError('HAL href must be a non-blank string');
    }

    const browserOrigin = typeof window !== 'undefined' && window.location?.origin;
    const base = new URL(browserOrigin || 'http://localhost');
    const target = new URL(href, base);
    if (target.origin !== base.origin) {
      throw new Error('cross-origin HAL href is not allowed');
    }
    return `${target.pathname}${target.search}`;
  }

  // fetchRoot — the root group listing (GET /api/groups).
  async function fetchRoot() {
    const response = await request('/api/groups');
    return readJson(response);
  }

  // fetchHref — a HAL href (group detail, child-groups listing, ...).
  async function fetchHref(href, { readProblem = false, signal } = {}) {
    const path = toRelative(href);
    const response = await (signal == null ? request(path) : request(path, { signal }));
    return readJson(response, readProblem);
  }

  // fetchRepos preserves the application's group-href fallback. Exact
  // repository links are followed through fetchHref without route synthesis.
  async function fetchRepos(groupHref, after = null) {
    const groupPath = toRelative(groupHref);
    const queryStart = groupPath.indexOf('?');
    const pathname = queryStart === -1 ? groupPath : groupPath.slice(0, queryStart);
    const search = after != null ? '?' + new URLSearchParams({ after })
      : queryStart === -1 ? '' : groupPath.slice(queryStart);
    const response = await request(`${pathname.replace(/\/$/, '')}/repositories${search}`);
    return readJson(response);
  }

  // advertisedHref — the exact href advertised for a HAL rel, or null when the
  // current representation advertises no such affordance. The client never
  // derives a route where a link is advertised but absent.
  function advertisedHref(representation, rel) {
    const links = representation?._links;
    if (!Object.prototype.hasOwnProperty.call(links ?? {}, rel)) {
      return null;
    }
    const advertised = links[rel];
    const candidates = Array.isArray(advertised) ? advertised : [advertised];
    const link = candidates.find(
      (candidate) => typeof candidate?.href === 'string' && candidate.href.trim(),
    );
    return link?.href ?? null;
  }

  // postAffordance — POST a JSON body to the advertised create-* href of the
  // current representation. Requires a non-blank advertised link (never a
  // synthesized route) and returns the created representation.
  async function postAffordance(representation, rel, body) {
    const href = advertisedHref(representation, rel);
    if (href == null) {
      throw new Error(`no advertised ${rel} affordance`);
    }
    const response = await request(toRelative(href), {
      method: 'POST',
      referrerPolicy: 'origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    });
    return readJson(response);
  }

  // createRootGroup — fetch the live root listing, then POST the admitted root
  // slug to the advertised create-root-group affordance.
  async function createRootGroup(slug) {
    const root = await fetchRoot();
    return postAffordance(root, CREATE_ROOT_GROUP_REL, { slug });
  }

  // createSubgroup — fetch the live parent group, then POST the admitted slug
  // to its advertised create-subgroup affordance.
  async function createSubgroup(groupHref, slug) {
    const group = await fetchHref(groupHref);
    return postAffordance(group, CREATE_SUBGROUP_REL, { slug });
  }

  function creationKeys(path) {
    if (pendingMutationKeys.has(path)) return pendingMutationKeys.get(path);
    const keys = new Map();
    try {
      const entries = JSON.parse(repositoryCreationStorage?.getItem(REPOSITORY_CREATION_STORAGE_PREFIX + path) ?? '[]');
      if (Array.isArray(entries)) {
        for (const entry of entries) {
          if (!Array.isArray(entry) || entry.length !== 2) continue;
          const [name, key] = entry;
          if (typeof name === 'string' && name && typeof key === 'string' && CANONICAL_UUID.test(key)) keys.set(name, key);
        }
      }
    } catch {
      // The active document can still retry when tab storage is unavailable.
    }
    return keys;
  }

  function saveCreationKeys(path, keys) {
    pendingMutationKeys.set(path, keys);
    try {
      const storageKey = REPOSITORY_CREATION_STORAGE_PREFIX + path;
      if (keys.size) repositoryCreationStorage?.setItem(storageKey, JSON.stringify([...keys]));
      else repositoryCreationStorage?.removeItem(storageKey);
    } catch {
      // Keep the current document's in-memory state when tab storage fails.
    }
  }

  function pendingRepositoryName(href) {
    if (!repositoryCreationStorage) return undefined;
    try {
      return [...creationKeys(toRelative(href)).keys()].at(-1);
    } catch {
      return undefined;
    }
  }

  function pendingMutationKey(path, name) {
    const keys = creationKeys(path);
    let key = keys.get(name);
    if (!key) {
      const browserCrypto = globalThis.crypto;
      if (typeof browserCrypto?.randomUUID !== 'function') {
        throw new Error('browser crypto.randomUUID() is required for submission');
      }
      key = browserCrypto.randomUUID();
      if (typeof key !== 'string' || !CANONICAL_UUID.test(key)) {
        throw new Error('crypto.randomUUID() returned a non-canonical UUID');
      }
    }
    keys.delete(name);
    keys.set(name, key);
    saveCreationKeys(path, keys);
    return key;
  }

  function clearPendingMutation(path, name, key) {
    const keys = creationKeys(path);
    if (keys.get(name) !== key) return;
    keys.delete(name);
    saveCreationKeys(path, keys);
  }

  // createRepository — fetch the live repository-listing surface (which the real
  // backend advertises create-repository on), then POST unchanged name-only JSON
  // to its advertised create-repository affordance. Keep the UUID pending until
  // the READY receipt confirms the submitted scope and repository identity.
  async function createRepository(listingHref, name) {
    const listing = await fetchHref(listingHref);
    const href = advertisedHref(listing, CREATE_REPOSITORY_REL);
    if (href == null) {
      throw new Error(`no advertised ${CREATE_REPOSITORY_REL} affordance`);
    }

    const listingPath = toRelative(listingHref).split('?')[0];
    const parent = /^\/api\/groups\/([^/]+)\/repositories$/u.exec(listingPath)?.[1];
    if (!parent || !CANONICAL_UUID.test(parent)) throw new Error('Invalid repository creation scope');

    const path = toRelative(href);
    const serializedBody = JSON.stringify({ name });
    const idempotencyKey = pendingMutationKey(path, name);
    const response = await request(path, {
      method: 'POST',
      referrerPolicy: 'origin',
      headers: {
        'Content-Type': 'application/json',
        'Idempotency-Key': idempotencyKey,
      },
      body: serializedBody,
    });

    const receipt = await readJson(response);
    const location = '/api/repositories/' + receipt?.repositoryId;
    const self = advertisedHref(receipt, 'self');
    const mediaType = response.headers.get('content-type')?.split(';', 1)[0].trim().toLowerCase();
    if (response.status !== 201 || mediaType !== 'application/json'
        || receipt?.parentGroupId !== parent || receipt.name !== name
        || receipt.repositoryKind !== 'VANILLA' || receipt.repositoryState !== 'READY'
        || typeof receipt.repositoryId !== 'string' || !CANONICAL_UUID.test(receipt.repositoryId)
        || typeof receipt.canonicalPath !== 'string' || !receipt.canonicalPath.endsWith('/' + name)
        || response.headers.get('Location') !== location || !self || toRelative(self) !== location) {
      throw new Error('Unconfirmed repository creation');
    }
    clearPendingMutation(path, name, idempotencyKey);
    return receipt;
  }

  async function createBranch(href, repositoryId, { name, startPoint }) {
    const response = await request(toRelative(href), {
      method: 'POST', referrerPolicy: 'origin', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name, startPoint }),
    });
    const receipt = await readJson(response, true);
    if (response.status !== 201 || receipt?.repositoryId !== repositoryId || receipt.ref !== 'refs/heads/' + name
      || receipt.startPoint !== startPoint || typeof receipt.commitId !== 'string'
      || !/^[0-9a-f]{40}$/.test(receipt.commitId)) throw new Error('Unconfirmed branch creation');
    return receipt;
  }

  async function deleteMergedBranch(template, repositoryId, selection) {
    const { ref, expectedObjectId, defaultRef, expectedDefaultObjectId } = selection;
    const suffix = '{?ref,expectedObjectId,defaultRef,expectedDefaultObjectId}';
    if (!template.endsWith(suffix)) throw new Error('Invalid branch deletion template');
    const path = withQuery(toRelative(template.slice(0, -suffix.length)),
      { ref, expectedObjectId, defaultRef, expectedDefaultObjectId });
    const response = await request(path, { method: 'DELETE', referrerPolicy: 'origin' });
    const receipt = await readJson(response, true);
    if (response.status !== 200 || receipt?.repositoryId !== repositoryId || receipt.ref !== ref
      || receipt.deletedObjectId !== expectedObjectId || receipt.defaultRef !== defaultRef
      || receipt.defaultObjectId !== expectedDefaultObjectId) throw new Error('Unconfirmed branch deletion');
    return receipt;
  }

  async function changeDefaultBranch(href, repositoryId, selection) {
    const response = await request(toRelative(href), {
      method: 'PUT', referrerPolicy: 'origin', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(selection),
    });
    const receipt = await readJson(response, true);
    if (response.status !== 200 || receipt?.repositoryId !== repositoryId
      || receipt.defaultRef !== selection.targetRef || receipt.defaultObjectId !== selection.targetObjectId) {
      throw new Error('Unconfirmed default branch change');
    }
    return receipt;
  }

  async function commitFileChange(href, repositoryId, operation, fields, file) {
    const batch = operation === 'upload-batch';
    const method = {
      initialize: 'POST', create: 'POST', edit: 'PUT', delete: 'DELETE', move: 'POST', copy: 'POST',
      'initialize-upload': 'POST', upload: 'POST', 'upload-batch': 'POST', replace: 'PUT',
    }[operation];
    const wire = batch ? { ...fields, files: await Promise.all(file.map(async item => ({
      path: item.name, contentBase64: await uploadBase64(item),
    }))) } : file ? { ...fields, contentBase64: await uploadBase64(file) } : fields;
    const response = await request(toRelative(href), {
      method, referrerPolicy: 'origin', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(wire),
    });
    const receipt = await readJson(response, true);
    const target = fields.newBranch ? 'refs/heads/' + fields.newBranch : fields.targetBranch ?? fields.branch;
    const publishedPath = hasFileDestinationPath(operation) ? fields.targetPath : fields.path;
    const matchingPaths = batch
      ? receipt?.directory === fields.directory && Array.isArray(receipt.paths) && receipt.paths.length === wire.files.length
        && wire.files.every(({ path }, index) => receipt.paths[index] === [fields.directory, path].filter(Boolean).join('/'))
      : receipt?.path === publishedPath;
    if (response.status !== 201 || receipt?.repositoryId !== repositoryId
      || receipt.branch !== target || receipt.baseCommitId !== fields.commitId || !matchingPaths
      || typeof receipt.commitId !== 'string' || !/^[0-9a-f]{40}$/u.test(receipt.commitId)
      || receipt.commitId === fields.commitId) throw new Error('Unconfirmed file change');
    return receipt;
  }

  async function uploadBase64(file) {
    const bytes = new Uint8Array(await file.arrayBuffer());
    const parts = [];
    for (let offset = 0; offset < bytes.length; offset += 12288) {
      parts.push(btoa(String.fromCharCode(...bytes.subarray(offset, offset + 12288))));
    }
    return parts.join('');
  }

  function createLightweightTag(href, repositoryId, { name, commitId }) {
    return createTag(href, repositoryId, { name, commitId });
  }

  function createAnnotatedTag(href, repositoryId, { name, commitId, message }) {
    if (typeof message !== 'string') throw new TypeError('Expected an annotation');
    return createTag(href, repositoryId, { name, commitId, message });
  }

  async function createTag(href, repositoryId, fields) {
    const { name, commitId, message } = fields;
    const response = await request(toRelative(href), {
      method: 'POST', referrerPolicy: 'origin', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(fields),
    });
    const receipt = await readJson(response, true);
    if (response.status !== 201 || receipt?.repositoryId !== repositoryId
      || receipt.ref !== 'refs/tags/' + name || receipt.commitId !== commitId
      || (message !== undefined && (typeof receipt.tagObjectId !== 'string'
        || !/^[0-9a-f]{40}$/.test(receipt.tagObjectId) || receipt.tagObjectId === commitId
        || /^0{40}$/.test(receipt.tagObjectId)))) {
      throw new Error('Unconfirmed tag creation');
    }
    return receipt;
  }

  async function deleteTag(template, repositoryId, { ref, expectedObjectId }) {
    const suffix = '{?ref,expectedObjectId}';
    if (!template.endsWith(suffix)) throw new Error('Invalid tag deletion template');
    const path = withQuery(toRelative(template.slice(0, -suffix.length)), { ref, expectedObjectId });
    const response = await request(path, { method: 'DELETE', referrerPolicy: 'origin' });
    const receipt = await readJson(response, true);
    if (response.status !== 200 || receipt?.repositoryId !== repositoryId
      || receipt.ref !== ref || receipt.deletedObjectId !== expectedObjectId) {
      throw new Error('Unconfirmed tag deletion');
    }
    return receipt;
  }

  async function createPullRequest(href, repositoryId, fields) {
    const path = toRelative(href);
    const description = fields.description ?? '';
    const serialized = JSON.stringify({ sourceRef: fields.sourceRef, targetRef: fields.targetRef, title: fields.title,
      ...(description ? { description } : {}),
    });
    const key = pendingMutationKey(href, serialized);
    const response = await request(path, { method: 'POST', body: serialized, referrerPolicy: 'origin',
      headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key } });
    const receipt = await readJson(response);
    if (receipt?.repositoryId !== repositoryId || typeof receipt.pullRequestId !== 'string'
        || !CANONICAL_UUID.test(receipt.pullRequestId) || receipt.sourceRef !== fields.sourceRef
        || receipt.targetRef !== fields.targetRef || receipt.status !== 'OPEN' || (receipt.description ?? '') !== description
        || typeof receipt.createdAt !== 'string' || !Number.isFinite(Date.parse(receipt.createdAt))) {
      throw new Error('Unconfirmed review opening');
    }
    clearPendingMutation(href, serialized, key);
    return receipt;
  }

  async function confirmReviewMerge(href, route, submission, targetRef) {
    const response = await request(toRelative(href), { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(submission) });
    const receipt = await readJson(response);
    if (!matchesMergeReceipt(receipt, route, submission, targetRef)) throw new Error('Unconfirmed merge result');
    return receipt;
  }

  async function closeReview(href, route, targetRef) {
    const response = await request(toRelative(href), { method: 'PUT', referrerPolicy: 'origin' });
    const receipt = await readJson(response);
    if (!matchesCloseReceipt(receipt, route, targetRef)) throw new Error('Unconfirmed review closure');
  }

  async function setReviewer(href, route, principal, assigned) {
    const response = await request(toRelative(href), { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ principal, assigned }) });
    const receipt = await readJson(response);
    if (!CANONICAL_UUID.test(principal) || receipt?.repositoryId !== route.repositoryId || receipt.pullRequestId !== route.pullRequestId
        || receipt.principal !== principal || receipt.assigned !== assigned) throw new Error('Unconfirmed reviewer assignment');
  }

  async function approveRevision(href, route, revision) {
    const response = await request(toRelative(href), { method: 'PUT', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ source: revision.source, target: revision.target }) });
    const receipt = await readJson(response);
    if (!matchesApproval(receipt, route, revision)) throw new Error('Unconfirmed revision approval');
    return receipt;
  }

  async function changeThread(resource, route, command) {
    const serialized = JSON.stringify(command);
    const key = pendingMutationKey(resource.href, serialized);
    const response = await request(toRelative(resource.href), {
      method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key }, body: serialized,
    });
    const receipt = await readJson(response);
    if (!matchesThreadResult(receipt, route, resource, command)) throw new Error('Unconfirmed discussion change');
    clearPendingMutation(resource.href, serialized, key);
    return receipt;
  }

  async function submitComment(href, route, body, anchor, filePage) {
    const path = toRelative(href);
    const serialized = JSON.stringify({ body, anchor, filePage });
    const key = pendingMutationKey(href, serialized);
    const response = await request(path, {
      method: 'POST', referrerPolicy: 'origin',
      headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key }, body: serialized,
    });
    const receipt = await readJson(response);
    if (!matchesSubmittedComment(receipt, route, body, anchor)) throw new Error('Unconfirmed comment submission');
    clearPendingMutation(href, serialized, key);
    return receipt;
  }

  // withQuery — append documented query parameters to a same-origin path. The
  // repository code-view routes (RepositoryBrowsingRestHandler) accept path/ref/
  // commitId query parameters on their advertised base routes; adding a documented
  // parameter never synthesizes a route where a link is absent.
  function withQuery(path, params = {}, literalKey) {
    const queryStart = path.indexOf('?');
    const base = queryStart === -1 ? path : path.slice(0, queryStart);
    const existing = queryStart === -1 ? '' : path.slice(queryStart + 1);
    const parts = existing ? [existing] : [];
    for (const [key, value] of Object.entries(params)) {
      if (typeof value === 'string' && (key === literalKey ? value : value.trim())) {
        parts.push(`${key}=${encodeURIComponent(value)}`);
      }
    }
    return parts.length === 0 ? base : `${base}?${parts.join('&')}`;
  }

  // Repository code-view REST surfaces (REQ-WEB-001). Each HAL-derived fetch
  // stays same-origin, uses the selected request transport, and follows an
  // advertised code-tree/commits href when one exists.
  //
  // fetchTree — browse the file tree one level at a time. The advertised code-tree
  // href (e.g. /api/repositories/{id}/tree) is followed with the documented path
  // query so the current representation's entries are rendered one level at a time;
  // it never constructs a route where a code-tree link is absent.
  async function fetchTree(treeHref, path = '', commitId, cursor, signal, includeLastChanges = false) {
    const response = await request(withQuery(toRelative(treeHref), {
      path, commitId, cursor, lastChanges: includeLastChanges ? 'include' : undefined,
    }), signal ? { signal } : undefined);
    return readJson(response, true);
  }

  // fetchCommits — follow the advertised commits href to the bounded commit-history
  // surface.
  async function fetchCommits(commitsHref, ref, commitId, cursor) {
    const response = await request(withQuery(toRelative(commitsHref), commitId == null ? { ref } : { commitId, cursor }));
    return readJson(response, true);
  }

  // Expand only the advertised, bounded repository-ref query template.
  async function fetchFileSearch(template, { commitId, q, path, page }) {
    const paginated = typeof template === 'string' && template.endsWith(FILENAME_SEARCH_PAGE_SUFFIX);
    const supported = supportsSearchPath(template);
    const suffix = paginated ? FILENAME_SEARCH_PAGE_SUFFIX : supported ? SEARCH_PATH_SUFFIX : '{?commitId,q}';
    if (typeof template !== 'string' || !template.endsWith(suffix) || (path !== undefined && !supported)
        || (page !== undefined && !paginated)) {
      throw new Error('Invalid file search template');
    }
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), {
      commitId, q, path, page: page === undefined ? undefined : String(page),
    }));
    return readJson(response, true);
  }

  async function fetchCodeSearch(template, { repositoryId, commitId, q, path, match }) {
    const wholeWord = supportsCodeSearchWholeWord(template);
    const scoped = wholeWord || (typeof template === 'string' && template.endsWith(SEARCH_PATH_SUFFIX));
    const suffix = wholeWord ? CODE_SEARCH_MATCH_SUFFIX : scoped ? SEARCH_PATH_SUFFIX : '{?commitId,q}';
    if (typeof template !== 'string' || !template.endsWith(suffix) || (path !== undefined && !scoped)
        || (match !== undefined && !wholeWord)) {
      throw new Error('Invalid code search template');
    }
    const href = toRelative(template.slice(0, -suffix.length));
    if (href !== `/api/repositories/${repositoryId}/code-search`) throw new Error('Invalid code search scope');
    const response = await request(withQuery(href, { commitId, q, path, match }), { cache: 'no-store' });
    return readJson(response, true);
  }

  async function fetchCommitSearch(template, query) {
    const supportsTraversal = supportsCommitTraversal(template);
    const supportsPath = supportsCommitPath(template);
    const suffix = [COMMIT_ANCESTRY_PATH_SUFFIX, COMMIT_PATH_HISTORY_SUFFIX, COMMIT_RANGE_SUFFIX, COMMIT_TYPE_SUFFIX, COMMIT_CHANGED_OBJECT_SUFFIX, COMMIT_PATCH_PATTERN_SUFFIX,
      COMMIT_CHANGED_TEXT_SUFFIX, COMMIT_PATH_SUFFIX, COMMIT_TRAVERSAL_SUFFIX, '{?commitId,author,message,since,until,cursor}']
      .find(candidate => typeof template === 'string' && template.endsWith(candidate));
    if (!suffix || (query.traversal != null && !supportsTraversal) || (query.path != null && !supportsPath)
        || (query.changedText != null && !supportsCommitChangedText(template))
        || (query.patchPattern != null && !supportsCommitPatchPattern(template))
        || (query.changedObject != null && !supportsCommitChangedObject(template))
        || (query.commitType != null && (!supportsCommitType(template) || !['merges', 'no-merges'].includes(query.commitType)))
        || (query.excludeCommit != null && (!supportsCommitRange(template) || !/^[0-9a-f]{40}$/u.test(query.excludeCommit)))
        || (query.pathHistory != null && (!supportsFullPathHistory(template) || query.pathHistory !== 'full' || !query.path))
        || (query.ancestryPath != null && (!supportsAncestryPath(template) || query.ancestryPath !== 'true' || !query.excludeCommit))) {
      throw new Error('Invalid commit search template');
    }
    const literalKey = query.patchPattern != null ? 'patchPattern' : 'changedText';
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), query, literalKey));
    return readJson(response, true);
  }

  async function fetchBlame(template, query) {
    const suffix = [BLAME_TRAVERSAL_SUFFIX, BLAME_WHITESPACE_SUFFIX, '{?commitId,path,start,mode,movement}']
      .find(candidate => typeof template === 'string' && template.endsWith(candidate));
    if (!suffix || (query.whitespace !== undefined && !supportsBlameWhitespace(template))
        || (query.traversal !== undefined && !supportsBlameTraversal(template))) {
      throw new Error('Invalid blame template');
    }
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), { ...query, start: String(query.start) }));
    return readJson(response, true);
  }

  async function fetchRawFile(template, commitId, path) {
    const href = rawFileHref(template, commitId, path);
    if (!href) throw new Error('Invalid raw file template');
    const response = await request(toRelative(href), { cache: 'no-store', redirect: 'error', headers: { Accept: 'text/plain' } });
    return response.ok ? readRawText(response) : readJson(response, true);
  }

  async function readDownload(response, href, native, options) {
    if (!response.ok) {
      if (!native) return readJson(response, true);
      const error = new Error('Download unavailable');
      error.status = response.status;
      throw Object.assign(error, readRepositoryHeadProblem(response));
    }
    return native ? readNativeAttachment(response, href, options) : readAttachment(response, options);
  }

  async function fetchFileDownload(template, { commitId, path }, { native = false } = {}) {
    const pinned = rawFileHref(template, commitId, path);
    if (!pinned) throw new Error('Invalid file download template');
    const href = toRelative(pinned);
    const response = await request(href, { method: native ? 'HEAD' : 'GET', cache: 'no-store', redirect: 'error',
      headers: { Accept: 'application/octet-stream' } });
    return readDownload(response, href, native);
  }

  async function fetchGitPatch(href) {
    const mediaType = 'text/x-diff';
    const response = await request(toRelative(href), { cache: 'no-store', redirect: 'error',
      headers: { Accept: mediaType } });
    return response.ok ? readAttachment(response, { mediaType, maximumBytes: 128 * 1024 }) : readJson(response, true);
  }

  async function fetchSourceArchive(template, { commitId, path }, format = 'zip', { native = false } = {}) {
    const suffix = '{?commitId,path}';
    if (typeof template !== 'string' || !template.endsWith(suffix)) throw new Error('Invalid source archive template');
    const representation = archiveFormat(format);
    if (!representation) throw new Error('Unsupported source archive format');
    const href = withQuery(toRelative(template.slice(0, -suffix.length)), path ? { commitId, path } : { commitId });
    const response = await request(href, { method: native ? 'HEAD' : 'GET', cache: 'no-store', redirect: 'error',
      headers: { Accept: representation.mediaType } });
    const options = { mediaType: representation.mediaType, maximumBytes: 42 * 1024 * 1024 };
    const archive = await readDownload(response, href, native, options);
    if (!archive.name.endsWith(representation.extension)) throw new Error('Unexpected source archive filename');
    return archive;
  }

  async function fetchFileHistory(template, query) {
    const supported = supportsFileHistoryTraversal(template);
    const suffix = supported ? FILE_HISTORY_TRAVERSAL_SUFFIX : '{?commitId,path,since,until,cursor}';
    if (typeof template !== 'string' || !template.endsWith(suffix) || (query.traversal !== undefined && !supported)) {
      throw new Error('Invalid file history template');
    }
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), query));
    return readJson(response, true);
  }

  async function fetchComparison(template, base, head, method, commitPage, filePage, copies, path, whitespace, context, commitSide, ancestor,
    patchEquivalence, renames) {
    const expandedContext = supportsComparisonContext(template);
    const supportsSide = supportsComparisonCommitSide(template);
    const supportsAncestor = supportsComparisonAncestor(template);
    const supportsEquivalence = supportsComparisonPatchEquivalence(template);
    const supportsRenames = supportsComparisonRenameMode(template);
    const suffix = supportsRenames ? COMPARISON_RENAME_SUFFIX : supportsEquivalence ? COMPARISON_EQUIVALENCE_SUFFIX : supportsAncestor ? COMPARISON_ANCESTOR_SUFFIX
      : supportsSide ? COMPARISON_SIDE_SUFFIX : expandedContext ? COMPARISON_CONTEXT_SUFFIX : COMPARISON_SUFFIX;
    if (typeof template !== 'string' || !template.endsWith(suffix) || (context != null && !expandedContext)
      || (commitSide != null && !supportsSide) || (ancestor != null && !supportsAncestor)
      || (patchEquivalence != null && (!supportsEquivalence || patchEquivalence !== 'mark'))
      || (renames != null && (!supportsRenames || renames !== 'off' || copies != null))) {
      throw new Error('Invalid comparison template');
    }
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), {
      base, head, method, commitPage: commitPage == null ? undefined : String(commitPage),
      filePage: filePage == null ? undefined : String(filePage),
      copies, path, whitespace, context: context == null ? undefined : String(context), commitSide, ancestor, patchEquivalence, renames,
    }));
    return readJson(response, true);
  }

  async function fetchCommitLookup(template, prefix) {
    const suffix = '{?prefix}';
    if (typeof template !== 'string' || !template.endsWith(suffix)) throw new Error('Invalid commit lookup template');
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), { prefix }));
    return readJson(response, true);
  }

  async function fetchCommitAuthors(template, commitId) {
    const suffix = '{?commitId}';
    if (typeof template !== 'string' || !template.endsWith(suffix)) throw new Error('Invalid commit authors template');
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), { commitId }));
    return readJson(response, true);
  }

  async function fetchBefore(template, before) {
    const suffix = '{?before}';
    if (typeof template !== 'string' || !template.endsWith(suffix)) throw new Error('Invalid before template');
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)), { before }));
    return readJson(response, true);
  }

  async function fetchCommitDetail(template, commitId, parentId, whitespace, filePage, fileFilter, copies, context) {
    const expandedContext = supportsCommitDetailContext(template);
    const copyDetection = supportsCommitDetailCopies(template);
    const fileFiltering = supportsCommitDetailFileFilter(template);
    const paging = supportsCommitDetailFilePages(template);
    const filtered = supportsCommitDetailWhitespace(template);
    const suffix = expandedContext ? COMMIT_DETAIL_CONTEXT_SUFFIX
      : copyDetection ? COMMIT_DETAIL_COPIES_SUFFIX : fileFiltering ? COMMIT_DETAIL_FILE_FILTER_SUFFIX
      : paging ? COMMIT_DETAIL_FILE_PAGE_SUFFIX : filtered ? COMMIT_DETAIL_WHITESPACE_SUFFIX : '{?commitId,parentId}';
    if (typeof template !== 'string' || !template.endsWith(suffix) || (whitespace != null && !filtered)
        || (filePage != null && !paging) || (fileFilter != null && !fileFiltering) || (copies != null && !copyDetection)
        || (context != null && !expandedContext)) {
      throw new Error('Invalid commit detail template');
    }
    const response = await request(withQuery(toRelative(template.slice(0, -suffix.length)),
      { commitId, parentId, whitespace, filePage: filePage == null ? undefined : String(filePage), fileFilter, copies,
        context: context == null ? undefined : String(context) }));
    return readJson(response, true);
  }

  async function fetchRefs(refsHref, q, continuationHref) {
    const suffix = '{?branchLimit,tagLimit}';
    if (typeof refsHref !== 'string' || !refsHref.endsWith(suffix)) {
      throw new Error('repository ref discovery requires its advertised template');
    }
    const path = toRelative(refsHref.slice(0, -suffix.length));
    return fetchRefWindow(path, { branchLimit: '64', tagLimit: '64' }, q, continuationHref);
  }

  async function fetchBranches(template, q, continuationHref, { activity = 'all', asOf, integration = 'all' } = {}) {
    const suffix = branchInventoryTemplateSuffix(template);
    if (!suffix) {
      throw new Error('Branch inventory requires its advertised template');
    }
    const path = toRelative(template.slice(0, -suffix.length));
    const params = { branchLimit: '64' };
    if (activity !== 'all') {
      if (![BRANCH_ACTIVITY_TEMPLATE_SUFFIX, BRANCH_INTEGRATION_TEMPLATE_SUFFIX].includes(suffix)
        || !BRANCH_ACTIVITY_FILTERS.includes(activity)) throw new Error('Invalid branch activity filter');
      params.activity = activity;
      if (continuationHref != null) {
        if (!branchActivityDate(asOf)) throw new Error('Invalid branch activity date');
        params.activityAsOf = asOf;
      }
    }
    if (integration !== 'all') {
      if (suffix !== BRANCH_INTEGRATION_TEMPLATE_SUFFIX || !BRANCH_INTEGRATION_FILTERS.includes(integration)) {
        throw new Error('Invalid branch integration filter');
      }
      params.integration = integration;
    }
    return fetchRefWindow(path, params, q, continuationHref);
  }

  async function fetchTags(template, q, continuationHref, { order, mergedInto, pointsAt } = {}) {
    const suffix = tagInventoryTemplateSuffix(template);
    const reachability = [TAG_EXACT_OBJECT_TEMPLATE_SUFFIX, TAG_REACHABILITY_TEMPLATE_SUFFIX];
    if (!suffix || (order !== undefined && (!['version-desc', 'date-desc'].includes(order)
        || ![TAG_ORDER_TEMPLATE_SUFFIX, ...reachability].includes(suffix)))
        || (mergedInto !== undefined && (!reachability.includes(suffix)
          || typeof mergedInto !== 'string' || !/^[0-9a-f]{40}$/u.test(mergedInto)))
        || (pointsAt !== undefined && (suffix !== TAG_EXACT_OBJECT_TEMPLATE_SUFFIX
          || typeof pointsAt !== 'string' || !/^[0-9a-f]{40}$/u.test(pointsAt)))) {
      throw new Error('Tag inventory requires its advertised template');
    }
    const path = toRelative(template.slice(0, -suffix.length));
    return fetchRefWindow(path, { tagLimit: '64', ...(order ? { order } : {}), ...(mergedInto ? { mergedInto } : {}),
      ...(pointsAt ? { pointsAt } : {}) }, q, continuationHref);
  }

  async function fetchRefWindow(path, limits, q, continuationHref) {
    const query = q ? { ...limits, q } : limits;
    return fetchScopedPage(path, query, continuationHref, 'cursor');
  }

  async function fetchBranchReviews(template, sourceRef, sourceTip, continuationHref) {
    const suffix = '{?sourceRef,sourceTip,after}';
    if (typeof template !== 'string' || !template.endsWith(suffix)) throw new Error('Invalid branch review template');
    const path = toRelative(template.slice(0, -suffix.length));
    return fetchScopedPage(path, { sourceRef, sourceTip }, continuationHref, 'after');
  }

  async function fetchScopedPage(path, query, continuationHref, cursorName) {
    if (continuationHref == null) return readJson(await request(withQuery(path, query)), true);
    const next = toRelative(continuationHref);
    const url = new URL(next, 'http://forge.invalid');
    const params = url.searchParams;
    const expected = Object.entries(query);
    if (url.pathname !== path || params.size !== expected.length + 1 || !params.get(cursorName)
      || expected.some(([key, value]) => params.get(key) !== value)) {
      throw new Error('Continuation link differs from the active query');
    }
    return readJson(await request(next), true);
  }

  // Pull-request REST surfaces (REQ-WEB-002). Each HAL-derived fetch stays
  // same-origin, uses the selected request transport, and follows an advertised
  // pull-requests href when one exists.
  //
  // fetchPullRequests — follow the advertised pull-requests href to the open-PR
  // listing (GET /api/repositories/{repositoryId}/pull-requests). The repository
  // detail advertises a pull-requests rel resolving to the live listing route;
  // it never constructs a route where a pull-requests link is absent.
  async function fetchPullRequests(pullRequestsHref) {
    const response = await request(toRelative(pullRequestsHref));
    return readJson(response, true);
  }

  // fetchPullRequest — open one pull-request detail while preserving repository
  // context. The listing representation advertises self + code-tree but never a
  // per-PR rel, so the detail is reached through the documented well-known surface
  // /api/repositories/{repositoryId}/pull-requests/{pullRequestId}
  // (PullRequestRestHandler PULL_REQUEST_ROUTE) built from the live listing href —
  // the same documented-surface precedent the client uses for the repository blob
  // (fetchFile), never a route derived where a link is advertised. If the caller
  // already passes the detail href itself, it is fetched directly.
  async function fetchPullRequest(href, pullRequestId) {
    const path = toRelative(href);
    const base = path.replace(/\/$/, '');
    if (base.endsWith(`/${encodeURIComponent(pullRequestId)}`)) {
      const response = await request(base);
      return readJson(response, true);
    }
    const response = await request(`${base}/${encodeURIComponent(pullRequestId)}`);
    return readJson(response, true);
  }

  async function fetchFile(repositoryId, commitId, path, resource) {
    const origin = globalThis.window?.location?.origin || 'http://localhost';
    const href = exactFileReadHref(rawFileHref(resource, commitId, path) ?? resource,
      repositoryId, commitId, path, origin);
    if (!href) throw new TypeError('File relation does not match the selected resource');
    const response = await request(toRelative(href));
    return readJson(response, true);
  }

  return {
    createPullRequest,
    createBranch,
    deleteMergedBranch,
    changeDefaultBranch,
    commitFileChange,
    createLightweightTag,
    createAnnotatedTag,
    deleteTag,
    submitComment,
    changeThread,
    approveRevision,
    setReviewer,
    confirmReviewMerge,
    closeReview,
    fetchRoot,
    fetchHref,
    fetchRepos,
    fetchTree,
    fetchCommits,
    fetchCommitAuthors,
    fetchCommitLookup,
    fetchRepositoryActivity: fetchBefore,
    fetchTagAudit: fetchBefore,
    fetchCommitDetail,
    fetchComparison,
    fetchCommitSearch,
    fetchFileSearch,
    fetchCodeSearch,
    fetchBlame,
    fetchFileHistory,
    fetchRefs,
    fetchBranches,
    fetchTags,
    fetchBranchReviews,
    fetchPullRequests,
    fetchPullRequest,
    fetchFile,
    fetchFileDownload,
    fetchGitPatch,
    fetchRawFile,
    fetchSourceArchive,
    createRootGroup,
    createSubgroup,
    createRepository,
    pendingRepositoryName,
  };
}

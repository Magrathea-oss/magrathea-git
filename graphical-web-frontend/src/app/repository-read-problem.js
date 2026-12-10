const problemTypes = new Map([
  ['urn:magrathea-git:problem:ambiguous-object-prefix', { status: 409, issue: 'ambiguous-object-prefix' }],
  ['urn:magrathea-git:problem:branch-integration-limit-exceeded', { status: 422, issue: 'branch-integration-limit-exceeded' }],
  ['urn:magrathea-git:problem:invalid-change-pattern', { status: 400, issue: 'invalid-change-pattern' }],
  ['urn:magrathea-git:problem:file-branch-changed', { status: 409, issue: 'file-branch-changed' }],
  ['urn:magrathea-git:problem:file-branch-occupied', { status: 409, issue: 'file-branch-occupied' }],
  ['urn:magrathea-git:problem:file-path-occupied', { status: 409, issue: 'file-path-occupied' }],
  ['urn:magrathea-git:problem:file-edit-no-changes', { status: 409, issue: 'file-edit-no-changes' }],
  ['urn:magrathea-git:problem:comparison-page-unavailable', { status: 404, issue: 'comparison-page-unavailable' }],
  ['urn:magrathea-git:problem:comparison-ancestor-unavailable', { status: 404, issue: 'comparison-ancestor-unavailable' }],
  ['urn:magrathea-git:problem:comparison-file-page-unavailable', { status: 404, issue: 'comparison-file-page-unavailable' }],
  ['urn:magrathea-git:problem:file-search-page-unavailable', { status: 404, issue: 'file-search-page-unavailable' }],
  ['urn:magrathea-git:problem:concurrent-change', { status: 409, issue: 'concurrent-change' }],
  ['urn:magrathea-git:problem:storage-unavailable', { status: 503, issue: 'storage-unavailable' }],
  ['urn:magrathea-git:problem:snapshot-object-unavailable', { status: 503, issue: 'snapshot-object-unavailable' }],
  ['urn:magrathea-git:problem:review-collection-unavailable', { status: 503, issue: 'review-collection-unavailable' }],
  ['urn:magrathea-git:problem:review-read-unavailable', { status: 503, issue: 'review-read-unavailable' }],
  ['urn:magrathea-git:problem:review-storage-unavailable', { status: 503, issue: 'review-files-unavailable' }],
  ['urn:magrathea-git:problem:review-file-window-unavailable', { status: 422, issue: 'review-file-window-unavailable' }],
  ['urn:magrathea-git:problem:review-line-unavailable', { status: 422, issue: 'review-line-unavailable' }],
  ['urn:magrathea-git:problem:review-check-page-unavailable', { status: 422, issue: 'review-check-page-unavailable' }],
  ['urn:magrathea-git:problem:review-commit-window-unavailable', { status: 422, issue: 'review-commit-window-unavailable' }],
]);
const internalProblemType = 'urn:magrathea-git:problem:internal-error';
const failureReference = /^urn:uuid:[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/u;
const unrecognized = { problemType: null };

function isProblemResponse(response) {
  return response.headers?.get('Content-Type')?.split(';', 1)[0].trim().toLowerCase() === 'application/problem+json';
}

function recognizedProblem(status, type, instance) {
  if (status === 500 && type === internalProblemType
    && typeof instance === 'string' && instance.length === 45 && failureReference.test(instance)) {
    return { problemType: type, problemInstance: instance };
  }
  if (problemTypes.get(type)?.status === status) return { problemType: type };
  return unrecognized;
}

export async function readRepositoryProblem(response) {
  if (!isProblemResponse(response)) return unrecognized;
  try {
    const problem = await response.json();
    if (problem?.status !== response.status) return unrecognized;
    if (response.status === 413 && problem.type === 'urn:magrathea-git:problem:resource-too-large') {
      return { ...unrecognized, fileReplacement: problem.replacement, filePreview: problem.file };
    }
    return recognizedProblem(response.status, problem.type, problem.instance);
  } catch {
    // A malformed problem leaves the HTTP status as the only trusted signal.
  }
  return unrecognized;
}

export function readRepositoryHeadProblem(response) {
  if (!isProblemResponse(response)) return unrecognized;
  return recognizedProblem(response.status, response.headers.get('Magrathea-Problem-Type'),
    response.headers.get('Magrathea-Problem-Instance'));
}

export function repositoryReadIssue(error) {
  if (error?.status === 401 || error?.status === 403) return 'access-denied';
  const problem = problemTypes.get(error?.problemType);
  if (problem && problem.status === error?.status) return problem.issue;
  return error?.status === 404 ? 'missing' : null;
}

export function canRetryRepositoryRead(issue, failureReference) {
  return Boolean(failureReference) || ['storage-unavailable', 'snapshot-object-unavailable', 'concurrent-change', 'review-files-unavailable',
    'review-read-unavailable'].includes(issue);
}

export function repositoryReadMessage(issue, item) {
  switch (issue) {
    case 'missing': return `This ${item} is missing at the selected commit.`;
    case 'access-denied': return `You do not have read access to this ${item}.`;
    case 'concurrent-change': return 'Repository refs changed during the read.';
    case 'snapshot-object-unavailable': return 'Git could not read an object required for this revision.';
    case 'storage-unavailable': return 'Git storage is temporarily unavailable.';
    default: return null;
  }
}

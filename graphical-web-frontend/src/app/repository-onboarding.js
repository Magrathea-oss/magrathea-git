// Read-only projections of authorized HAL and bounded Git ref discovery.
// Clone metadata is copied for a local Git client, never fetched as HTTP.
export function sshCloneUrl(repository) {
  const link = repository?._links?.['urn:magrathea-git:rel:clone-ssh'];
  if (link?.templated === true || typeof link?.href !== 'string') return null;
  try {
    const url = new URL(link.href);
    return url.protocol === 'ssh:' && url.username === 'git' && !url.password
      && url.hostname && !url.search && !url.hash && url.pathname.split('/')[1] === '~'
      && url.pathname.endsWith('.git') ? link.href : null;
  } catch {
    return null;
  }
}

export function repositoryOnboarding(repository, refs) {
  if (refs?.loading) return { status: 'loading' };
  if (refs == null) return { status: 'unavailable' };
  const snapshot = refs.representation;
  if (refs.offline || !snapshot || snapshot.repositoryId !== repository?.repositoryId
    || snapshot.canonicalPath !== repository?.canonicalPath) return { status: 'unavailable' };
  const branch = snapshot.defaultBranch;
  const pages = [snapshot.branches, snapshot.tags];
  if (!pages.every(page => Array.isArray(page?.items) && typeof page.hasMore === 'boolean')) {
    return { status: 'unavailable' };
  }
  if (Object.hasOwn(snapshot, 'detachedHead')) {
    const detachedCommitId = snapshot.detachedHead?.fullCommitOid;
    return !Object.hasOwn(snapshot, 'defaultBranch') && typeof detachedCommitId === 'string'
      && /^[0-9a-f]{40}$/u.test(detachedCommitId)
      ? { status: 'populated', detachedCommitId } : { status: 'unavailable' };
  }
  if (!branch?.fullRefName?.startsWith('refs/heads/')
    || branch.shortName !== branch.fullRefName.slice('refs/heads/'.length)) {
    return { status: 'unavailable' };
  }
  const empty = !Object.hasOwn(branch, 'fullCommitOid')
    && pages.every(page => page.items.length === 0 && page.hasMore === false);
  return { status: empty ? 'empty' : 'populated', branch: branch.shortName, ref: branch.fullRefName };
}

export function shellQuote(value) {
  return `'${String(value).replaceAll("'", "'\\''")}'`;
}

export function firstPushCommands(repository, onboarding, url) {
  if (onboarding.status !== 'empty' || url == null || typeof repository?.name !== 'string') return null;
  const directory = shellQuote(repository.name);
  const remote = shellQuote(url);
  const refspec = shellQuote(`HEAD:${onboarding.ref}`);
  const addOrigin = `git remote add origin ${remote}`;
  const pushAndTrackOrigin = `git push -u origin ${refspec}`;
  return {
    new: [
      `git init --initial-branch=${shellQuote(onboarding.branch)} ${directory}`,
      `cd ${directory}`,
      `printf '%s\\n' ${shellQuote(`# ${repository.name}`)} > README.md`,
      'git add README.md',
      'git commit -m "Initial commit"',
      addOrigin,
      pushAndTrackOrigin,
    ].join('\n'),
    existing: [
      'if git remote get-url origin > /dev/null 2>&1; then',
      `  git push ${remote} ${refspec}`,
      'else',
      `  ${addOrigin} && ${pushAndTrackOrigin}`,
      'fi',
    ].join('\n'),
  };
}

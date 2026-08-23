// Pure local-label projection for BL-REQWEB-LOCAL-LABELS-CAPABILITY-DEPTH-v1.
// Canonical identity remains separate from display labels. This module performs
// no routing, URL construction, rendering, I/O, or platform access.

const CONTROL_CHARACTER_PATTERN = /[\u0000-\u001f\u007f]/u;
const PATH_SEPARATOR_PATTERN = /[\\/]/u;

function stringValue(value) {
  return typeof value === 'string' ? value : null;
}

function nonBlankString(value) {
  return typeof value === 'string' && value.trim() !== '' ? value : null;
}

function resourceRecord(value) {
  return value != null && typeof value === 'object' && !Array.isArray(value)
    ? value
    : {};
}

function immutable(value) {
  return Object.freeze(value);
}

function validLocalSegment(value) {
  return nonBlankString(value) != null
    && value !== '.'
    && value !== '..'
    && !PATH_SEPARATOR_PATTERN.test(value)
    && !CONTROL_CHARACTER_PATTERN.test(value);
}

function selectedCanonicalPath(resource, fieldNames) {
  for (const fieldName of fieldNames) {
    const value = nonBlankString(resource[fieldName]);
    if (value != null) {
      return immutable({ fieldName, value });
    }
  }
  return null;
}

function parseCanonicalPath(canonicalPath) {
  if (nonBlankString(canonicalPath) == null) {
    return null;
  }

  const canonicalSegments = canonicalPath.split('/');
  if (canonicalSegments.length === 0
    || canonicalSegments.some((segment) => segment === '')) {
    return null;
  }

  const labels = [];
  for (const canonicalSegment of canonicalSegments) {
    let label;
    try {
      label = decodeURIComponent(canonicalSegment);
    } catch {
      return null;
    }
    if (!validLocalSegment(label)) {
      return null;
    }
    labels.push(label);
  }

  return immutable({
    canonicalSegments: immutable([...canonicalSegments]),
    labels: immutable(labels),
  });
}

function groupCanonicalContext(group) {
  return immutable({
    groupId: stringValue(group.groupId),
    parentGroupId: stringValue(group.parentGroupId),
    route: stringValue(group.route),
    canonicalRoute: stringValue(group.canonicalRoute),
  });
}

function repositoryCanonicalContext(repository, owningNamespace = null) {
  return immutable({
    repositoryId: stringValue(repository.repositoryId),
    parentGroupId: stringValue(repository.parentGroupId),
    canonicalPath: stringValue(repository.canonicalPath),
    canonicalRoute: stringValue(repository.canonicalRoute),
    owningNamespace,
  });
}

function availableGroup(localLabel, labelSource, canonicalContext) {
  return immutable({
    status: 'available',
    localLabel,
    labelSource,
    canonicalContext,
    reason: null,
  });
}

function unavailableGroup(reason, canonicalContext) {
  return immutable({
    status: 'unavailable',
    localLabel: null,
    labelSource: null,
    canonicalContext,
    reason,
  });
}

function availableRepository(localName, nameSource, canonicalContext) {
  return immutable({
    status: 'available',
    localName,
    nameSource,
    canonicalContext,
    reason: null,
  });
}

function unavailableRepository(reason, canonicalContext) {
  return immutable({
    status: 'unavailable',
    localName: null,
    nameSource: null,
    canonicalContext,
    reason,
  });
}

/**
 * Derives one slash-free group label without changing its stable identity.
 * A nonblank slug is authoritative. Otherwise the final decoded segment from
 * route, then canonicalRoute, is used. Any supplied selected route must be an
 * unambiguous canonical path even when the slug supplies the visible label.
 *
 * @param {object} value group representation
 * @returns {Readonly<object>} immutable available/unavailable projection
 */
export function projectGroupLocalLabel(value) {
  const group = resourceRecord(value);
  const canonicalContext = groupCanonicalContext(group);
  const explicitSlug = nonBlankString(group.slug);
  const canonicalPath = selectedCanonicalPath(group, ['route', 'canonicalRoute']);
  const parsedPath = canonicalPath == null ? null : parseCanonicalPath(canonicalPath.value);

  if (canonicalPath != null && parsedPath == null) {
    return unavailableGroup('malformed-canonical-path', canonicalContext);
  }
  if (explicitSlug != null && !validLocalSegment(explicitSlug)) {
    return unavailableGroup('malformed-local-label', canonicalContext);
  }
  if (explicitSlug != null) {
    return availableGroup(explicitSlug, 'slug', canonicalContext);
  }
  if (canonicalPath == null) {
    return unavailableGroup('local-label-unavailable', canonicalContext);
  }

  return availableGroup(
    parsedPath.labels.at(-1),
    canonicalPath.fieldName,
    canonicalContext,
  );
}

/**
 * Derives one slash-free repository-local name plus canonical owning context.
 * A nonblank explicit name is authoritative, but when a canonical path exists
 * it must exactly equal the decoded final segment. The owning namespace keeps
 * canonical segment spelling and is obtained only by removing that final
 * segment; it is never inferred by replacing matching text elsewhere.
 *
 * @param {object} value repository representation
 * @returns {Readonly<object>} immutable available/unavailable projection
 */
export function projectRepositoryLocalName(value) {
  const repository = resourceRecord(value);
  const explicitName = nonBlankString(repository.name);
  const canonicalPath = selectedCanonicalPath(
    repository,
    ['canonicalPath', 'canonicalRoute'],
  );
  const parsedPath = canonicalPath == null ? null : parseCanonicalPath(canonicalPath.value);

  if (canonicalPath != null && parsedPath == null) {
    return unavailableRepository(
      'malformed-canonical-path',
      repositoryCanonicalContext(repository),
    );
  }
  if (explicitName != null && !validLocalSegment(explicitName)) {
    return unavailableRepository(
      'malformed-local-name',
      repositoryCanonicalContext(repository),
    );
  }

  const finalSegment = parsedPath?.labels.at(-1) ?? null;
  if (explicitName != null
    && finalSegment != null
    && explicitName !== finalSegment) {
    return unavailableRepository(
      'local-name-mismatch',
      repositoryCanonicalContext(repository),
    );
  }

  if (explicitName == null && finalSegment == null) {
    return unavailableRepository(
      'local-name-unavailable',
      repositoryCanonicalContext(repository),
    );
  }

  const owningNamespace = parsedPath == null
    ? null
    : parsedPath.canonicalSegments.slice(0, -1).join('/');
  const canonicalContext = repositoryCanonicalContext(repository, owningNamespace);

  return availableRepository(
    explicitName ?? finalSegment,
    explicitName == null ? canonicalPath.fieldName : 'name',
    canonicalContext,
  );
}

/**
 * Splits one canonical path into decoded slash-free local breadcrumb labels.
 * Labels are individual segments, never cumulative path prefixes. The original
 * canonical path is retained separately and no browser location is created.
 *
 * @param {string} canonicalPath canonical resource path
 * @returns {Readonly<object>} immutable available/unavailable projection
 */
export function projectBreadcrumbLabels(canonicalPath) {
  const canonicalContext = immutable({
    canonicalPath: stringValue(canonicalPath),
  });
  const parsedPath = parseCanonicalPath(canonicalPath);

  if (parsedPath == null) {
    return immutable({
      status: 'unavailable',
      labels: immutable([]),
      canonicalContext,
      reason: 'malformed-canonical-path',
    });
  }

  return immutable({
    status: 'available',
    labels: parsedPath.labels,
    canonicalContext,
    reason: null,
  });
}

import { tagInventoryTemplateSuffix } from './repository-revisions.js';

function tagResource(state, relation, parameters) {
  const { route, tagInventory, code } = state ?? {};
  const page = tagInventory?.representation;
  const template = code?.tags;
  const suffix = tagInventoryTemplateSuffix(template);
  if (route?.kind !== 'repository-tags' || state.representation?.repositoryId !== route.repositoryId
    || page?.repositoryId !== route.repositoryId || !suffix) return null;
  const offered = page._links?.['urn:magrathea-git:rel:' + relation]?.href;
  return typeof offered === 'string' && offered === template.slice(0, -suffix.length) + parameters ? offered : null;
}

function governedResource(state, relation, suffix) {
  return tagResource(state, 'governed-' + relation, '/governed' + suffix);
}

export function governedTagNames(state) {
  if (!governedResource(state, 'create-lightweight-tag', '')) return [];
  const names = state.tagInventory.representation.permittedTagNames;
  return Array.isArray(names) && names.every(name =>
    typeof name === 'string' && name.length > 0 && name.length <= 255 && !name.startsWith('-'))
    ? [...new Set(names)] : [];
}

export function lightweightTagResource(state) {
  return tagResource(state, 'create-lightweight-tag', '')
    ?? (governedTagNames(state).length ? governedResource(state, 'create-lightweight-tag', '') : null);
}

export function annotatedTagResource(state) {
  return tagResource(state, 'create-annotated-tag', '')
    ?? (governedTagNames(state).length ? governedResource(state, 'create-annotated-tag', '') : null);
}

export function governedDeleteResource(state) {
  return governedResource(state, 'delete-tag', '{?ref,expectedObjectId}');
}

export function deleteTagResource(state) {
  return tagResource(state, 'delete-tag', '{?ref,expectedObjectId}') ?? governedDeleteResource(state);
}

export function tagAuditResource(state) {
  return tagResource(state, 'tag-audit', '/audit{?before}') ?? governedResource(state, 'tag-audit', '/audit{?before}');
}

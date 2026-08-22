// Approved V3 icon registry for BL-REQWEB-FORGE-UX-V3-APPROVAL-v1.
// The public subtree is copied unchanged by Vite; consumers receive only
// deployment-local URLs rooted at the configured application base.

const ICON_PATHS = Object.freeze({
  'semantic-repository': 'icons/semantic/repository/glossy.svg',
  'semantic-codebase': 'icons/semantic/codebase/glossy.svg',
  'semantic-cli': 'icons/semantic/cli/glossy.svg',
  'semantic-users': 'icons/semantic/users/glossy.svg',
  'semantic-settings': 'icons/semantic/settings/glossy.svg',
  'forge-orbit': 'icons/custom/forge-orbit.svg',
  'forge-code': 'icons/custom/code.svg',
  'forge-branch-ref': 'icons/custom/branch-ref.svg',
  'forge-commit': 'icons/custom/commit.svg',
  'forge-pull-request': 'icons/custom/pull-request.svg',
  'forge-file': 'icons/custom/file.svg',
  'forge-directory': 'icons/custom/directory.svg',
  'forge-release': 'icons/custom/release.svg',
  'forge-package-artifact': 'icons/custom/package-artifact.svg',
  'forge-check-status': 'icons/custom/check-status.svg',
  'forge-collection': 'icons/custom/collection.svg',
  'forge-refresh': 'icons/custom/refresh.svg',
});

const REQUIRED_VITE_BASE_URL = '/app/';

function requireConfiguredViteBase(baseUrl, mode) {
  // The test runner evaluates modules at its own root even when the production
  // Vite build has a non-root base. Keep that isolated substitution explicit;
  // development and production must receive the configured /app/ value.
  const effectiveBaseUrl = mode === 'test' && baseUrl === '/'
    ? REQUIRED_VITE_BASE_URL
    : baseUrl;
  if (typeof effectiveBaseUrl !== 'string'
    || !effectiveBaseUrl.startsWith('/')
    || effectiveBaseUrl.startsWith('//')
    || !effectiveBaseUrl.endsWith('/')) {
    throw new Error('The Vite base must be a root-relative local path.');
  }
  if (effectiveBaseUrl !== REQUIRED_VITE_BASE_URL) {
    throw new Error(`The configured Vite base must be ${REQUIRED_VITE_BASE_URL}`);
  }
  return effectiveBaseUrl;
}

const VITE_BASE_URL = requireConfiguredViteBase(
  import.meta.env.BASE_URL,
  import.meta.env.MODE,
);
const ICON_ASSET_ROOT = `${VITE_BASE_URL}assets/forge-icons-v3/`;

export const ICON_IDS = Object.freeze(Object.keys(ICON_PATHS));
export const ICON_MANIFEST_URL = `${ICON_ASSET_ROOT}icon-provenance.json`;

/**
 * Resolves one approved semantic ID to its stable, deployment-local asset URL.
 */
export function resolveIconUrl(semanticId) {
  if (!Object.hasOwn(ICON_PATHS, semanticId)) {
    throw new RangeError(`Unknown icon semantic ID: ${String(semanticId)}`);
  }
  return `${ICON_ASSET_ROOT}${ICON_PATHS[semanticId]}`;
}

function nonBlankString(value) {
  if (typeof value !== 'string') {
    return null;
  }
  const normalized = value.trim();
  return normalized === '' ? null : normalized;
}

function requireDimension(value, name) {
  if (!Number.isInteger(value) || value <= 0) {
    throw new TypeError(`${name} must be a positive integer.`);
  }
  return value;
}

/**
 * Creates an image without constructing HTML strings.
 *
 * Pass visibleLabel when surrounding UI already names the icon. The image is
 * then decorative, including inside a labelled action. Pass
 * standaloneAccessibleName only for a genuinely standalone, non-action image.
 * Icon-only actionable controls are deliberately unsupported.
 */
export function createIconImage(semanticId, options = {}) {
  const settings = options ?? {};
  const visibleLabel = nonBlankString(settings.visibleLabel);
  const standaloneAccessibleName = nonBlankString(
    settings.standaloneAccessibleName,
  );
  const actionable = settings.actionable ?? false;

  if (typeof actionable !== 'boolean') {
    throw new TypeError('actionable must be a boolean.');
  }
  if ((visibleLabel == null) === (standaloneAccessibleName == null)) {
    throw new TypeError(
      'Provide exactly one visibleLabel or standaloneAccessibleName.',
    );
  }
  if (standaloneAccessibleName != null && actionable) {
    throw new TypeError('Icon-only actionable controls are not supported.');
  }

  const width = requireDimension(settings.width, 'width');
  const height = requireDimension(settings.height, 'height');
  const documentRef = settings.document === undefined
    ? globalThis.document
    : settings.document;
  if (documentRef == null || typeof documentRef.createElement !== 'function') {
    throw new TypeError('A DOM-compatible document is required.');
  }

  const image = documentRef.createElement('img');
  image.setAttribute('src', resolveIconUrl(semanticId));
  image.setAttribute('data-icon-id', semanticId);
  image.setAttribute('width', width);
  image.setAttribute('height', height);

  if (visibleLabel != null) {
    image.setAttribute('alt', '');
    image.setAttribute('aria-hidden', 'true');
  } else {
    image.setAttribute('alt', standaloneAccessibleName);
  }

  return image;
}

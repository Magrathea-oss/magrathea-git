import baseConfig from './vite.config.js';

const PRODUCTION_ENTRY = '/src/app/main.js';
const PREVIEW_ENTRY = '/src/app/preview-main.js';
const PREVIEW_MODULE_SUFFIX = '/src/app/preview-main.js';
const FORBIDDEN_MODULE_SUFFIXES = [
  '/src/app/main.js',
  '/src/app/auth.js',
  '/src/app/test-bearer-bootstrap.js',
];

function invariant(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

function occurrenceCount(value, expected) {
  return value.split(expected).length - 1;
}

function normalizedModuleId(moduleId) {
  return moduleId.replaceAll('\\', '/').split('?')[0];
}

function visualPreviewEntryPlugin() {
  return {
    name: 'magrathea-visual-preview-entry',

    transformIndexHtml: {
      order: 'pre',
      handler(html) {
        invariant(
          occurrenceCount(html, PRODUCTION_ENTRY) === 1,
          `Expected index.html to reference exactly one ${PRODUCTION_ENTRY}.`,
        );
        return html.replace(PRODUCTION_ENTRY, PREVIEW_ENTRY);
      },
    },

    generateBundle(_outputOptions, bundle) {
      const entryChunks = Object.values(bundle).filter(
        (output) => output.type === 'chunk' && output.isEntry,
      );
      invariant(entryChunks.length === 1, 'Expected exactly one visual-preview entry chunk.');

      const moduleIds = Object.keys(entryChunks[0].modules).map(normalizedModuleId);
      invariant(
        moduleIds.some((moduleId) => moduleId.endsWith(PREVIEW_MODULE_SUFFIX)),
        'The visual-preview entry chunk does not contain preview-main.js.',
      );
      for (const forbiddenSuffix of FORBIDDEN_MODULE_SUFFIXES) {
        invariant(
          !moduleIds.some((moduleId) => moduleId.endsWith(forbiddenSuffix)),
          `The visual-preview entry chunk contains forbidden module ${forbiddenSuffix}.`,
        );
      }

      console.log('PASS visual-preview module graph uses preview-main.js without production authentication entries');
    },
  };
}

export default {
  ...baseConfig,
  plugins: [
    ...(baseConfig.plugins ?? []),
    visualPreviewEntryPlugin(),
  ],
  build: {
    ...(baseConfig.build ?? {}),
    outDir: 'dist-visual-preview',
    emptyOutDir: true,
  },
};

// vite.config.js — build and dev-server configuration for the Magrathea Git
// graphical-web preview.
//
// The frontend-to-adapter contract maps built resources below /app/** from
// classpath:/graphical-web/. The live backend runs at http://127.0.0.1:8081;
// in development, same-origin API requests are proxied to that backend so the
// browser never crosses an origin boundary.
export default {
  base: '/app/',
  build: {
    license: { fileName: 'third-party-licenses.md' },
  },
  server: {
    port: 5174,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8081',
        changeOrigin: true,
      },
      '/_internal': {
        target: 'http://127.0.0.1:8081',
        changeOrigin: true,
      },
    },
  },
};

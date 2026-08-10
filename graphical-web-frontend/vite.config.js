// vite.config.js — Vite dev-server configuration for the Magrathea Git
// graphical-web preview.
//
// The live backend runs at http://127.0.0.1:8081 (see the web-experience
// adapter). The SPA fetches same-origin paths (/api/..., /_internal/...);
// the proxy forwards those to the backend so the browser never makes a
// cross-origin request (the backend has no CORS configuration).
export default {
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

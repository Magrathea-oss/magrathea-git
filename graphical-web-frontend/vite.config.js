import { defineConfig } from 'vitest/config';

// Vanilla-JS build for the graphical-web SPA.
//
// base: '/app/' — the packaged jar serves the SPA from /app/** (see
// web-experience-adapter GraphicalWebStaticRoutes), so every asset URL the
// built index.html references must be rooted at /app/.
export default defineConfig({
  base: '/app/',
  build: {
    outDir: 'dist',
    sourcemap: true,
  },
  test: {
    include: ['src/test/**/*.test.js', 'src/app/**/*.test.js'],
    environment: 'node',
  },
});

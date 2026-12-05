import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import path from 'path'

// Dev: Vite proxies API + auth + csrf calls to Spring Boot on :8080 so the
// browser treats everything as same-origin (session cookie works).
// Prod: `npm run build` writes the SPA into Spring Boot's static resources,
// so one Spring Boot process serves both API and UI on :8080.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/csrf-token': { target: 'http://localhost:8080', changeOrigin: true },
    },
  },
  build: {
    outDir: path.resolve(__dirname, '../src/main/resources/static'),
    emptyOutDir: true,
  },
})

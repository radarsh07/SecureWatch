import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  // In development the browser talks to Vite, which passes API calls to Spring Boot.
  server: { port: 5173, proxy: { '/api': 'http://localhost:8080' } },
  // The production CSP only allows files from our own origin, so never inline assets.
  build: { assetsInlineLimit: 0 },
})

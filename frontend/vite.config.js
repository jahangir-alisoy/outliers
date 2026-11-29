import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The API runs on :8080; Vite proxies /api and /uploads so the browser sees a single origin.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    host: true,
    proxy: {
      '/api': 'http://localhost:8080',
      '/uploads': 'http://localhost:8080',
    },
  },
})

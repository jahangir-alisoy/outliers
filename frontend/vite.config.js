import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The API runs on :8080. Vite forwards /api and /uploads to it and keeps the original Host header,
// so requests stay same-origin whether the app is opened via localhost, 127.0.0.1 or a LAN address (phone).
const backend = { target: 'http://localhost:8080', changeOrigin: false }

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    host: true,
    proxy: {
      '/api': backend,
      '/uploads': backend,
    },
  },
})

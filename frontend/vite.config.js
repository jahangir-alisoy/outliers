import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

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

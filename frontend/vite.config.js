import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const backend = { target: 'http://localhost:8080', changeOrigin: false }

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/lucide-react')) return 'lucide'
          return undefined
        },
      },
    },
  },
  server: {
    port: 3000,
    host: true,
    proxy: {
      '/api': backend,
    },
  },
})

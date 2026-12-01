import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://127.0.0.1:18084', changeOrigin: true },
      '/swagger-ui': { target: 'http://127.0.0.1:18084', changeOrigin: true },
      '/v3': { target: 'http://127.0.0.1:18084', changeOrigin: true }
    }
  }
})

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Where the Spring Boot backend runs. Defaults to the local machine; when the
// backend runs inside WSL/Linux, point it at that machine's IP, e.g.
//   PowerShell:  $env:BACKEND_URL = "http://$((wsl hostname -I).Split()[0]):8081"; npm run dev
const backendUrl = process.env.BACKEND_URL || 'http://localhost:8081'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': backendUrl,
      '/auth': backendUrl
    }
  }
})

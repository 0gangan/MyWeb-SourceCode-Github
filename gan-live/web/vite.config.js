import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 线上由主 nginx 在 /ganlive/ 下提供静态文件，所以 base 必须是 /ganlive/
// 开发时（npm run dev）把 API / WS / WHEP 都代理到线上 0gangan.cn
export default defineConfig({
  plugins: [vue()],
  base: '/ganlive/',
  server: {
    proxy: {
      '/ganlive/api': { target: 'https://0gangan.cn', changeOrigin: true, secure: false },
      '/ganlive/ws': { target: 'https://0gangan.cn', changeOrigin: true, ws: true, secure: false },
      '/stream': { target: 'https://0gangan.cn', changeOrigin: true, secure: false },
    },
  },
})

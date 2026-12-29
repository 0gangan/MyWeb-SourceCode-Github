import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// 生产环境挂在 /coldher/ 下，前端所有请求都使用同源相对路径。
// 本地预览时把 /coldher/api 与 /coldher/ws 转发给本机 Spring Boot（18080）。
export default defineConfig({
  base: '/coldher/',
  plugins: [react()],
  server: {
    proxy: {
      '/coldher/api': { target: 'http://127.0.0.1:18080', changeOrigin: true },
      '/coldher/ws': { target: 'ws://127.0.0.1:18080', ws: true, changeOrigin: true },
    },
  },
  preview: {
    proxy: {
      '/coldher/api': { target: 'http://127.0.0.1:18080', changeOrigin: true },
      '/coldher/ws': { target: 'ws://127.0.0.1:18080', ws: true, changeOrigin: true },
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: false,
  },
});

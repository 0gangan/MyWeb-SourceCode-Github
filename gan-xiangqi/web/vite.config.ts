import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// 独立部署在 https://0gangan.cn/xiangqi/，开发时也用同一个 base
export default defineConfig({
  base: '/xiangqi/',
  plugins: [react()],
  server: {
    port: 5174,
    proxy: {
      '/xiangqi/api': {
        target: 'http://localhost:8083',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/xiangqi\/api/, '/api'),
      },
      '/xiangqi/ws': {
        target: 'ws://localhost:8083',
        ws: true,
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/xiangqi\/ws/, '/ws'),
      },
    },
  },
});

/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        // 浅色门户风（对齐 ganlive）：night 不再是深色，而是面板 / 边框 / 选中态
        night: {
          900: '#e4e4e7', // 进度条底 / 浅底色块
          800: '#ffffff', // 卡片 / 面板
          700: '#eff6ff', // 选中 / 次级按钮底色
          600: '#e2e8f0', // 边框 / 头像圆底
        },
        // 原来的金色主色 → ganlive 的蓝色主色
        gold: {
          400: '#2563eb',
          500: '#1d4ed8',
        },
        // 浅底上的文字灰阶（原色阶是给深色背景用的）
        gray: {
          100: '#18181b',
          200: '#3f3f46',
          300: '#52525b',
          400: '#71717a',
          500: '#71717a',
        },
      },
    },
  },
  plugins: [],
};

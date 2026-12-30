import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      '/api/v1/users': { target: 'http://localhost:8081', changeOrigin: true },
      '/api/v1/accounts': { target: 'http://localhost:8081', changeOrigin: true },
      '/api/v1/debits': { target: 'http://localhost:8082', changeOrigin: true },
      '/api/v1/credits': { target: 'http://localhost:8082', changeOrigin: true },
      '/api/v1/transactions': { target: 'http://localhost:8082', changeOrigin: true },
      '/health/account': {
        target: 'http://localhost:8081',
        changeOrigin: true,
        rewrite: () => '/actuator/health',
      },
      '/health/transaction': {
        target: 'http://localhost:8082',
        changeOrigin: true,
        rewrite: () => '/actuator/health',
      },
    },
  },
});

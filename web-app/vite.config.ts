import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', '');
  const shellEnv = (globalThis as { process?: { env?: Record<string, string | undefined> } }).process
    ?.env;
  const proxyTarget =
    shellEnv?.VITE_DEV_PROXY_TARGET || env.VITE_DEV_PROXY_TARGET || 'http://127.0.0.1';
  const stripPrefix =
    (shellEnv?.VITE_DEV_PROXY_STRIP_PREFIX || env.VITE_DEV_PROXY_STRIP_PREFIX) === 'true';

  return {
    plugins: [react(), tailwindcss()],
    build: {
      chunkSizeWarningLimit: 1100,
    },
    server: {
      port: 5173,
      proxy: {
        '/motobuddy_api': {
          target: proxyTarget,
          changeOrigin: true,
          rewrite: stripPrefix ? (path) => path.replace(/^\/motobuddy_api/, '') : undefined,
        },
      },
    },
  };
});

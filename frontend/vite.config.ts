import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  envDir: '..',
  plugins: [react()],
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8081',
        changeOrigin: true,
        timeout: 600000,
        proxyTimeout: 600000,
        configure(proxy) {
          const eventProxy = proxy as unknown as {
            on: (event: 'proxyRes', handler: (response: { headers: Record<string, string | string[] | undefined>; statusCode?: number }, request: { url?: string }) => void) => void;
          };
          eventProxy.on('proxyRes', (proxyResponse, request) => {
            const incoming = proxyResponse.headers['www-authenticate'];
            if (!incoming) return;
            const challenges = Array.isArray(incoming) ? incoming : [incoming];
            const allowed = challenges.filter((challenge) => !/^\s*Basic\b/i.test(challenge));
            if (allowed.length === challenges.length) return;
            if (allowed.length === 0) delete proxyResponse.headers['www-authenticate'];
            else proxyResponse.headers['www-authenticate'] = allowed.length === 1 ? allowed[0] : allowed;
            const logger = (globalThis as unknown as { console?: { warn: (message: string) => void } }).console;
            logger?.warn(`[vite] Upstream ${request.url ?? '/api'} returned HTTP ${proxyResponse.statusCode ?? 'unknown'} with an unexpected Basic challenge; the dev proxy removed only that challenge header.`);
          });
        },
      },
    },
  },
});


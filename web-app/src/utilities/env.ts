export const ENV_CONFIG = {
  apiBaseUrl:
    (import.meta.env.VITE_API_BASE_URL as string | undefined)?.trim().replace(/\/+$/, '') ||
    '/motobuddy_api',
} as const;

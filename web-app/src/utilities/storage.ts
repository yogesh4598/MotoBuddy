import type { RiderUser } from '../types';

const TOKEN_KEY = 'motobuddy_auth_token';
const USER_KEY = 'motobuddy_auth_user';
const CUSTOM_HOST_KEY = 'motobuddy_api_override';

export const sessionStorageUtil = {
  getToken(): string | null {
    try {
      const value = localStorage.getItem(TOKEN_KEY);
      return value && value.trim().length > 0 ? value : null;
    } catch {
      return null;
    }
  },

  setToken(token: string): void {
    try {
      localStorage.setItem(TOKEN_KEY, token);
    } catch {
      // Ignore storage quota errors in private browsing
    }
  },

  getUser(): RiderUser | null {
    try {
      const raw = localStorage.getItem(USER_KEY);
      if (!raw) return null;
      return JSON.parse(raw) as RiderUser;
    } catch {
      return null;
    }
  },

  setUser(user: RiderUser | null): void {
    try {
      if (!user) {
        localStorage.removeItem(USER_KEY);
      } else {
        localStorage.setItem(USER_KEY, JSON.stringify(user));
      }
    } catch {
      // Ignore storage errors
    }
  },

  getCustomApiBaseUrl(): string | null {
    try {
      const val = localStorage.getItem(CUSTOM_HOST_KEY);
      return val && val.trim().length > 0 ? val.trim().replace(/\/+$/, '') : null;
    } catch {
      return null;
    }
  },

  setCustomApiBaseUrl(url: string | null): void {
    try {
      if (!url || !url.trim()) {
        localStorage.removeItem(CUSTOM_HOST_KEY);
      } else {
        localStorage.setItem(CUSTOM_HOST_KEY, url.trim().replace(/\/+$/, ''));
      }
    } catch {
      // Ignore storage errors
    }
  },

  clearSession(): void {
    try {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
    } catch {
      // Ignore storage errors
    }
  },
};

import type { AuthResponseData, LoginPayload, RegisterPayload } from '../types';
import { sessionStorageUtil } from '../utilities/storage';
import { apiClient, unwrapApiEnvelope } from './apiClient';

export const authService = {
  async login(payload: LoginPayload): Promise<AuthResponseData> {
    const data = await unwrapApiEnvelope(
      apiClient.post<never>('api/v1/auth/login.php', {
        email: payload.email.trim(),
        password: payload.password,
      })
    ) as unknown as AuthResponseData;

    if (data?.token) {
      sessionStorageUtil.setToken(data.token);
    }
    if (data?.user) {
      sessionStorageUtil.setUser(data.user);
    }
    return data;
  },

  async register(payload: RegisterPayload): Promise<AuthResponseData> {
    const data = await unwrapApiEnvelope(
      apiClient.post<never>('api/v1/auth/register.php', {
        name: payload.name.trim(),
        email: payload.email.trim(),
        password: payload.password,
      })
    ) as unknown as AuthResponseData;

    if (data?.token) {
      sessionStorageUtil.setToken(data.token);
    }
    if (data?.user) {
      sessionStorageUtil.setUser(data.user);
    }
    return data;
  },

  async logout(): Promise<void> {
    try {
      await apiClient.post('api/v1/auth/logout.php');
    } catch {
      // Clear local session cleanly even if backend is offline
    } finally {
      sessionStorageUtil.clearSession();
    }
  },
};

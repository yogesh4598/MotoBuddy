import type {
  AuthResponseData,
  LoginPayload,
  RegisterPayload,
  ResendOtpPayload,
  VerifyOtpPayload,
} from '../types';
import { sessionStorageUtil } from '../utilities/storage';
import { ApiServiceError, apiClient, unwrapApiEnvelope } from './apiClient';

export interface AuthFlowResult extends AuthResponseData {
  message?: string;
}

export const authService = {
  async login(payload: LoginPayload): Promise<AuthFlowResult> {
    const cleanEmail = payload.email.trim().toLowerCase();
    try {
      const response = await apiClient.post('api/v1/auth/login.php', {
        email: cleanEmail,
        password: payload.password,
      });
      const body = response.data;
      if (!body || body.success === false) {
        if (body?.data?.requiresVerification) {
          return {
            token: null,
            user: null,
            requiresVerification: true,
            email: body.data.email || cleanEmail,
            mailDelivered: body.data.mailDelivered,
            message: body.message,
          };
        }
        throw new ApiServiceError({
          status: response.status,
          message: body?.message || 'Invalid email or password.',
          isNetworkError: false,
          isUnauthorized: true,
        });
      }
      const data = body.data as AuthResponseData;
      if (data?.requiresVerification || !data?.token) {
        return {
          token: null,
          user: null,
          requiresVerification: true,
          email: data?.email || cleanEmail,
          mailDelivered: data?.mailDelivered,
          message: body.message,
        };
      }
      sessionStorageUtil.setToken(data.token);
      if (data.user) {
        sessionStorageUtil.setUser(data.user);
      }
      return { ...data, message: body.message };
    } catch (err) {
      if (err instanceof ApiServiceError && err.requiresVerification) {
        return {
          token: null,
          user: null,
          requiresVerification: true,
          email: err.verificationEmail || cleanEmail,
          mailDelivered: err.mailDelivered,
          message: err.message,
        };
      }
      throw err;
    }
  },

  async register(payload: RegisterPayload): Promise<AuthFlowResult> {
    const cleanEmail = payload.email.trim().toLowerCase();
    try {
      const response = await apiClient.post('api/v1/auth/register.php', {
        name: payload.name.trim(),
        email: cleanEmail,
        password: payload.password,
      });
      const body = response.data;
      if (!body || body.success === false) {
        if (body?.data?.requiresVerification) {
          return {
            token: null,
            user: null,
            requiresVerification: true,
            email: body.data.email || cleanEmail,
            mailDelivered: body.data.mailDelivered,
            message: body.message,
          };
        }
        throw new ApiServiceError({
          status: response.status,
          message: body?.message || 'Registration failed.',
          isNetworkError: false,
          isUnauthorized: false,
        });
      }
      const data = body.data as AuthResponseData;
      if (data?.requiresVerification || !data?.token) {
        return {
          token: null,
          user: null,
          requiresVerification: true,
          email: data?.email || cleanEmail,
          mailDelivered: data?.mailDelivered,
          message: body.message,
        };
      }
      sessionStorageUtil.setToken(data.token);
      if (data.user) {
        sessionStorageUtil.setUser(data.user);
      }
      return { ...data, message: body.message };
    } catch (err) {
      if (err instanceof ApiServiceError && err.requiresVerification) {
        return {
          token: null,
          user: null,
          requiresVerification: true,
          email: err.verificationEmail || cleanEmail,
          mailDelivered: err.mailDelivered,
          message: err.message,
        };
      }
      throw err;
    }
  },

  async verifyOtp(payload: VerifyOtpPayload): Promise<AuthFlowResult> {
    const data = (await unwrapApiEnvelope(
      apiClient.post<never>('api/v1/auth/verify_otp.php', {
        email: payload.email.trim().toLowerCase(),
        code: payload.code.replace(/\D/g, ''),
      })
    )) as unknown as AuthResponseData;

    if (data?.token) {
      sessionStorageUtil.setToken(data.token);
    }
    if (data?.user) {
      sessionStorageUtil.setUser(data.user);
    }
    return data;
  },

  async resendOtp(payload: ResendOtpPayload): Promise<{ message?: string; mailDelivered?: boolean }> {
    const response = await apiClient.post('api/v1/auth/resend_otp.php', {
      email: payload.email.trim().toLowerCase(),
    });
    const body = response.data;
    if (!body || body.success === false) {
      throw new ApiServiceError({
        status: response.status,
        message: body?.message || 'Unable to resend verification code.',
        isNetworkError: false,
        isUnauthorized: false,
      });
    }
    return {
      message: body?.message,
      mailDelivered: body?.data?.mailDelivered,
    };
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

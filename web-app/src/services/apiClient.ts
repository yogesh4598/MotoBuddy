import axios, { AxiosError, type AxiosRequestConfig, type AxiosResponse } from 'axios';
import type { ApiEnvelope, ApiErrorShape } from '../types';
import { getActiveApiBaseUrl } from '../utilities/media';
import { sessionStorageUtil } from '../utilities/storage';

export class ApiServiceError extends Error implements ApiErrorShape {
  status: number | null;
  isNetworkError: boolean;
  isUnauthorized: boolean;
  requiresVerification?: boolean;
  verificationEmail?: string;
  mailDelivered?: boolean;

  constructor(shape: ApiErrorShape) {
    super(shape.message);
    this.name = 'ApiServiceError';
    this.status = shape.status;
    this.isNetworkError = shape.isNetworkError;
    this.isUnauthorized = shape.isUnauthorized;
    this.requiresVerification = shape.requiresVerification;
    this.verificationEmail = shape.verificationEmail;
    this.mailDelivered = shape.mailDelivered;
  }
}

type SessionExpiredListener = () => void;
let sessionExpiredListener: SessionExpiredListener | null = null;

export function registerSessionExpiredHandler(handler: SessionExpiredListener | null): void {
  sessionExpiredListener = handler;
}

export const apiClient = axios.create({
  timeout: 15000,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  config.baseURL = getActiveApiBaseUrl();

  const token = sessionStorageUtil.getToken();
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`);
  }

  // Let browser assign multipart boundary automatically when sending FormData
  if (typeof FormData !== 'undefined' && config.data instanceof FormData) {
    config.headers.delete('Content-Type');
  }

  return config;
});

function parseLooseEnvelope<T>(raw: unknown): ApiEnvelope<T> | null {
  if (raw && typeof raw === 'object') {
    return raw as ApiEnvelope<T>;
  }
  if (typeof raw === 'string') {
    const trimmed = raw.trim();
    const jsonStart = trimmed.indexOf('{');
    if (jsonStart >= 0) {
      try {
        return JSON.parse(trimmed.slice(jsonStart)) as ApiEnvelope<T>;
      } catch {
        return null;
      }
    }
  }
  return null;
}

function toNormalizedError(error: unknown): ApiServiceError {
  if (error instanceof ApiServiceError) return error;

  if (axios.isAxiosError(error)) {
    const axiosErr = error as AxiosError<ApiEnvelope<unknown> | string>;
    const status = axiosErr.response?.status ?? null;
    const parsedBody = parseLooseEnvelope<Record<string, unknown>>(axiosErr.response?.data);
    const serverMsg = parsedBody?.message ?? undefined;
    const dataObj = parsedBody?.data && typeof parsedBody.data === 'object' ? parsedBody.data : null;
    const isNetwork = !axiosErr.response;
    const message =
      serverMsg ||
      (isNetwork
        ? 'Cannot reach the MotoBuddy PHP server. Ensure Apache/XAMPP or PHP backend is running.'
        : `Server returned HTTP ${status}`);

    return new ApiServiceError({
      status,
      message,
      isNetworkError: isNetwork,
      isUnauthorized: status === 401,
      requiresVerification: Boolean(dataObj?.requiresVerification),
      verificationEmail: typeof dataObj?.email === 'string' ? dataObj.email : undefined,
      mailDelivered: typeof dataObj?.mailDelivered === 'boolean' ? dataObj.mailDelivered : undefined,
    });
  }

  return new ApiServiceError({
    status: null,
    message: error instanceof Error ? error.message : 'Unexpected API communication error',
    isNetworkError: false,
    isUnauthorized: false,
  });
}

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    const normalized = toNormalizedError(error);
    if (normalized.isUnauthorized && axios.isAxiosError(error)) {
      const reqUrl = error.config?.url ?? '';
      const isAuthAttempt = reqUrl.includes('auth/login.php') || reqUrl.includes('auth/register.php');
      if (!isAuthAttempt) {
        sessionStorageUtil.clearSession();
        sessionExpiredListener?.();
        if (typeof window !== 'undefined') {
          window.dispatchEvent(new CustomEvent('motobuddy:session-expired'));
        }
      }
    }
    return Promise.reject(normalized);
  }
);

export async function unwrapApiEnvelope<T>(
  requestPromise: Promise<AxiosResponse<ApiEnvelope<T>>>
): Promise<T> {
  const response = await requestPromise;
  const payload = parseLooseEnvelope<T>(response.data);
  if (!payload || payload.success === false) {
    const dataObj = payload?.data && typeof payload.data === 'object'
      ? (payload.data as Record<string, unknown>)
      : null;
    throw new ApiServiceError({
      status: response.status,
      message: payload?.message || 'Request was rejected by server.',
      isNetworkError: false,
      isUnauthorized: response.status === 401,
      requiresVerification: Boolean(dataObj?.requiresVerification),
      verificationEmail: typeof dataObj?.email === 'string' ? dataObj.email : undefined,
      mailDelivered: typeof dataObj?.mailDelivered === 'boolean' ? dataObj.mailDelivered : undefined,
    });
  }
  return payload.data as T;
}

export async function postMultipart<T>(
  url: string,
  formData: FormData,
  config?: AxiosRequestConfig
): Promise<T> {
  return unwrapApiEnvelope(
    apiClient.post<ApiEnvelope<T>>(url, formData, config)
  );
}

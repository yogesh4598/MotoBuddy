import {
  createContext,
  type ReactNode,
  useCallback,
  useContext,
  useEffect,
  useState,
} from 'react';
import {
  authService,
  registerSessionExpiredHandler,
  userService,
} from '../services';
import { useToast } from './toastStore';
import type {
  LoginPayload,
  RegisterPayload,
  ResendOtpPayload,
  RiderUser,
  VerifyOtpPayload,
} from '../types';
import { sessionStorageUtil } from '../utilities/storage';

export interface AuthAttemptStatus {
  requiresVerification: boolean;
  email?: string;
  message?: string;
}

interface AuthContextValue {
  user: RiderUser | null;
  token: string | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  login: (payload: LoginPayload) => Promise<AuthAttemptStatus>;
  register: (payload: RegisterPayload) => Promise<AuthAttemptStatus>;
  verifyOtp: (payload: VerifyOtpPayload) => Promise<void>;
  resendOtp: (payload: ResendOtpPayload) => Promise<{ message?: string; mailDelivered?: boolean }>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
  updateLocalUser: (user: RiderUser) => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const { showToast } = useToast();
  const [token, setToken] = useState<string | null>(() => sessionStorageUtil.getToken());
  const [user, setUser] = useState<RiderUser | null>(() => sessionStorageUtil.getUser());
  const [isInitializing, setIsInitializing] = useState<boolean>(() =>
    Boolean(sessionStorageUtil.getToken())
  );

  useEffect(() => {
    registerSessionExpiredHandler(() => {
      setToken(null);
      setUser(null);
      showToast({
        type: 'warning',
        title: 'Session Expired',
        message: 'Please sign in again to continue syncing with MotoBuddy.',
      });
    });
    return () => registerSessionExpiredHandler(null);
  }, [showToast]);

  const refreshProfile = useCallback(async () => {
    const activeToken = sessionStorageUtil.getToken();
    if (!activeToken) {
      setToken(null);
      setUser(null);
      return;
    }
    try {
      const profile = await userService.getProfile();
      if (profile && profile.id) {
        sessionStorageUtil.setUser(profile);
        setUser(profile);
      }
    } catch {
      // If 401/403 occurred, interceptor clears session automatically;
      // if backend is temporarily offline, keep stored local identity.
    }
  }, []);

  useEffect(() => {
    let active = true;
    async function hydrate() {
      if (!sessionStorageUtil.getToken()) {
        if (active) setIsInitializing(false);
        return;
      }
      await refreshProfile();
      if (active) setIsInitializing(false);
    }
    void hydrate();
    return () => {
      active = false;
    };
  }, [refreshProfile]);

  const login = useCallback(async (payload: LoginPayload): Promise<AuthAttemptStatus> => {
    const res = await authService.login(payload);
    if (res.requiresVerification || !res.token) {
      return {
        requiresVerification: true,
        email: res.email || payload.email.trim().toLowerCase(),
        message: res.message,
      };
    }
    const savedToken = res.token ?? sessionStorageUtil.getToken();
    const savedUser = res.user ?? sessionStorageUtil.getUser();
    setToken(savedToken);
    setUser(savedUser);
    return { requiresVerification: false, email: savedUser?.email };
  }, []);

  const register = useCallback(async (payload: RegisterPayload): Promise<AuthAttemptStatus> => {
    const res = await authService.register(payload);
    if (res.requiresVerification || !res.token) {
      return {
        requiresVerification: true,
        email: res.email || payload.email.trim().toLowerCase(),
        message: res.message,
      };
    }
    const savedToken = res.token ?? sessionStorageUtil.getToken();
    const savedUser = res.user ?? sessionStorageUtil.getUser();
    setToken(savedToken);
    setUser(savedUser);
    return { requiresVerification: false, email: savedUser?.email };
  }, []);

  const verifyOtp = useCallback(async (payload: VerifyOtpPayload) => {
    const res = await authService.verifyOtp(payload);
    const savedToken = res.token ?? sessionStorageUtil.getToken();
    const savedUser = res.user ?? sessionStorageUtil.getUser();
    setToken(savedToken);
    setUser(savedUser);
  }, []);

  const resendOtp = useCallback(async (payload: ResendOtpPayload) => {
    return authService.resendOtp(payload);
  }, []);

  const logout = useCallback(async () => {
    await authService.logout();
    setToken(null);
    setUser(null);
  }, []);

  const updateLocalUser = useCallback((next: RiderUser) => {
    sessionStorageUtil.setUser(next);
    setUser(next);
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated: Boolean(token),
        isInitializing,
        login,
        register,
        verifyOtp,
        resendOtp,
        logout,
        refreshProfile,
        updateLocalUser,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}

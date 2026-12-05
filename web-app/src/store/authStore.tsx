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
import type { LoginPayload, RegisterPayload, RiderUser } from '../types';
import { sessionStorageUtil } from '../utilities/storage';

interface AuthContextValue {
  user: RiderUser | null;
  token: string | null;
  isAuthenticated: boolean;
  isInitializing: boolean;
  login: (payload: LoginPayload) => Promise<void>;
  register: (payload: RegisterPayload) => Promise<void>;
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
      // If 401 occurred, interceptor clears session automatically;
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

  const login = useCallback(async (payload: LoginPayload) => {
    const res = await authService.login(payload);
    const savedToken = res.token ?? sessionStorageUtil.getToken();
    const savedUser = res.user ?? sessionStorageUtil.getUser();
    setToken(savedToken);
    setUser(savedUser);
  }, []);

  const register = useCallback(async (payload: RegisterPayload) => {
    const res = await authService.register(payload);
    const savedToken = res.token ?? sessionStorageUtil.getToken();
    const savedUser = res.user ?? sessionStorageUtil.getUser();
    setToken(savedToken);
    setUser(savedUser);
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

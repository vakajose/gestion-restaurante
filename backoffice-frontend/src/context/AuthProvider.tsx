import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { authApi } from '../services/backofficeApi';
import { setUnauthorizedHandler, tryBootstrapSession } from '../services/httpClient';
import { tokenStorage } from '../services/tokenStorage';
import type { PlatformPrincipal } from '../types/api';
import { AuthContext, type AuthContextValue } from './authContext';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [admin, setAdmin] = useState<PlatformPrincipal | null>(() => tokenStorage.getAdmin());
  const [isBootstrapping, setIsBootstrapping] = useState<boolean>(
    () => Boolean(tokenStorage.getAccessToken()) || Boolean(tokenStorage.getAdmin()),
  );

  const forceClearSession = useCallback(() => {
    tokenStorage.clear();
    setAdmin(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(forceClearSession);
    return () => setUnauthorizedHandler(null);
  }, [forceClearSession]);

  useEffect(() => {
    const token = tokenStorage.getAccessToken();
    const cachedAdmin = tokenStorage.getAdmin();
    if (!token && !cachedAdmin) {
      setIsBootstrapping(false);
      return;
    }

    let cancelled = false;
    const bootstrap = async (): Promise<void> => {
      try {
        if (!token) {
          const recovered = await tryBootstrapSession();
          if (!recovered) {
            if (!cancelled) {
              forceClearSession();
            }
            return;
          }
          const refreshedAdmin = tokenStorage.getAdmin();
          if (!cancelled && refreshedAdmin) {
            setAdmin(refreshedAdmin);
            return;
          }
        }

        const fresh = await authApi.me();
        if (!cancelled) {
          tokenStorage.updateAdmin(fresh);
          setAdmin(fresh);
        }
      } catch {
        if (!cancelled) {
          forceClearSession();
        }
      } finally {
        if (!cancelled) {
          setIsBootstrapping(false);
        }
      }
    };

    void bootstrap();

    return () => {
      cancelled = true;
    };
  }, [forceClearSession]);

  const login = useCallback(async (loginInput: string, password: string): Promise<PlatformPrincipal> => {
    const res = await authApi.login(loginInput, password);
    tokenStorage.saveSession(res.accessToken, null, res.admin);
    setAdmin(res.admin);
    return res.admin;
  }, []);

  const logout = useCallback(async (): Promise<void> => {
    try {
      await authApi.logout();
    } catch {
      // Silencioso al cerrar sesión localmente
    } finally {
      forceClearSession();
    }
  }, [forceClearSession]);

  const refreshProfile = useCallback(async (): Promise<void> => {
    const fresh = await authApi.me();
    tokenStorage.updateAdmin(fresh);
    setAdmin(fresh);
  }, []);

  const applyUpdatedPrincipal = useCallback((principal: PlatformPrincipal): void => {
    tokenStorage.updateAdmin(principal);
    setAdmin(principal);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      admin,
      isAuthenticated: admin !== null,
      isSuperAdmin: admin?.role === 'SUPERADMIN',
      isBootstrapping,
      login,
      logout,
      refreshProfile,
      applyUpdatedPrincipal,
    }),
    [admin, isBootstrapping, login, logout, refreshProfile, applyUpdatedPrincipal],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

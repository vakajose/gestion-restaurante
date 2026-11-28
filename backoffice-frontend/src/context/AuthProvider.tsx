import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { authApi } from '../services/backofficeApi';
import { refreshSessionToken, setUnauthorizedHandler, tryBootstrapSession } from '../services/httpClient';
import { tokenStorage } from '../services/tokenStorage';
import type { PlatformPrincipal } from '../types/api';
import { AuthContext, type AuthContextValue } from './authContext';

export const BACKOFFICE_IDLE_TIMEOUT_MS = 30 * 60 * 1000;
export const BACKOFFICE_WARNING_SECONDS = 120;
const PROACTIVE_REFRESH_MARGIN_MS = 3 * 60 * 1000;
const HEARTBEAT_INTERVAL_MS = 10_000;
const ACTIVITY_EVENTS = ['mousemove', 'keydown', 'click', 'scroll', 'touchstart', 'input'] as const;

export function AuthProvider({ children }: { children: ReactNode }) {
  const [admin, setAdmin] = useState<PlatformPrincipal | null>(() => tokenStorage.getAdmin());
  const [isBootstrapping, setIsBootstrapping] = useState<boolean>(
    () => Boolean(tokenStorage.getAccessToken()) || Boolean(tokenStorage.getAdmin()),
  );
  const [sessionWarningSeconds, setSessionWarningSeconds] = useState<number | null>(null);

  const lastActivityRef = useRef<number>(Date.now());
  const warningOpenRef = useRef<boolean>(false);
  const refreshingRef = useRef<boolean>(false);

  useEffect(() => {
    warningOpenRef.current = sessionWarningSeconds !== null;
  }, [sessionWarningSeconds]);

  const forceClearSession = useCallback(() => {
    tokenStorage.clear();
    setSessionWarningSeconds(null);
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
            lastActivityRef.current = Date.now();
            setAdmin(refreshedAdmin);
            return;
          }
        }

        const fresh = await authApi.me();
        if (!cancelled) {
          lastActivityRef.current = Date.now();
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
    tokenStorage.saveSession(res.accessToken, null, res.admin, res.expiresInSeconds);
    lastActivityRef.current = Date.now();
    setSessionWarningSeconds(null);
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

  const continueSession = useCallback(async (): Promise<void> => {
    lastActivityRef.current = Date.now();
    setSessionWarningSeconds(null);
    if (!refreshingRef.current) {
      refreshingRef.current = true;
      try {
        await refreshSessionToken();
      } finally {
        refreshingRef.current = false;
      }
    }
  }, []);

  // Monitoreo de actividad + Keep-Alive silencioso de Refresh Token + Aviso de Inactividad
  useEffect(() => {
    if (!admin || isBootstrapping || typeof window === 'undefined') {
      return;
    }

    const handleActivity = () => {
      if (!warningOpenRef.current) {
        lastActivityRef.current = Date.now();
      }
    };

    for (const evt of ACTIVITY_EVENTS) {
      window.addEventListener(evt, handleActivity, { passive: true });
    }

    const warningThresholdMs = BACKOFFICE_IDLE_TIMEOUT_MS - BACKOFFICE_WARNING_SECONDS * 1000;

    const heartbeat = window.setInterval(() => {
      const idleMs = Date.now() - lastActivityRef.current;

      if (idleMs >= BACKOFFICE_IDLE_TIMEOUT_MS) {
        void logout();
        return;
      }

      if (idleMs >= warningThresholdMs) {
        const remaining = Math.max(0, Math.ceil((BACKOFFICE_IDLE_TIMEOUT_MS - idleMs) / 1000));
        setSessionWarningSeconds(remaining);
        return;
      }

      setSessionWarningSeconds(null);

      // Mientras trabaja activamente, renovar Access Token antes de vencer usando la cookie HttpOnly
      const expiresAtMs = tokenStorage.getAccessTokenExpiresAtMs();
      if (expiresAtMs !== null && !refreshingRef.current) {
        const timeLeftMs = expiresAtMs - Date.now();
        if (timeLeftMs <= PROACTIVE_REFRESH_MARGIN_MS) {
          refreshingRef.current = true;
          void refreshSessionToken().finally(() => {
            refreshingRef.current = false;
          });
        }
      }
    }, HEARTBEAT_INTERVAL_MS);

    return () => {
      for (const evt of ACTIVITY_EVENTS) {
        window.removeEventListener(evt, handleActivity);
      }
      window.clearInterval(heartbeat);
    };
  }, [admin, isBootstrapping, logout]);

  // Cuenta regresiva fluida (1s) cuando el modal de advertencia está abierto
  useEffect(() => {
    if (sessionWarningSeconds === null || typeof window === 'undefined') {
      return;
    }
    if (sessionWarningSeconds <= 0) {
      void logout();
      return;
    }

    const timer = window.setTimeout(() => {
      setSessionWarningSeconds((prev) => (prev !== null ? Math.max(0, prev - 1) : null));
    }, 1000);

    return () => window.clearTimeout(timer);
  }, [sessionWarningSeconds, logout]);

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
      sessionWarningSeconds,
      login,
      logout,
      refreshProfile,
      applyUpdatedPrincipal,
      continueSession,
    }),
    [
      admin,
      isBootstrapping,
      sessionWarningSeconds,
      login,
      logout,
      refreshProfile,
      applyUpdatedPrincipal,
      continueSession,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

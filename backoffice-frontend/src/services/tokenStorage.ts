import type { PlatformPrincipal } from '../types/api';

const LEGACY_ACCESS_TOKEN_KEY = 'backoffice_access_token';
const LEGACY_REFRESH_TOKEN_KEY = 'backoffice_refresh_token';
const ADMIN_KEY = 'backoffice_admin';

/**
 * Almacenamiento seguro de sesión Backoffice (TASK-903 / PB-087):
 * - Access Token reside exclusivamente en RAM (variable de módulo).
 * - Refresh Token reside exclusivamente en cookie HttpOnly gestionada por el backend.
 * - Solo metadatos no sensibles del perfil (admin) se conservan para UX de recarga.
 */
let accessTokenInMemory: string | null = null;

function purgeLegacyLocalStorageTokens(): void {
  try {
    localStorage.removeItem(LEGACY_ACCESS_TOKEN_KEY);
    localStorage.removeItem(LEGACY_REFRESH_TOKEN_KEY);
  } catch {
    // Ignorar si localStorage no está disponible
  }
}

export const tokenStorage = {
  getAccessToken(): string | null {
    return accessTokenInMemory;
  },

  setAccessToken(token: string | null): void {
    accessTokenInMemory = token;
  },

  getRefreshToken(): string | null {
    return null;
  },

  getAdmin(): PlatformPrincipal | null {
    purgeLegacyLocalStorageTokens();
    const raw = localStorage.getItem(ADMIN_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as PlatformPrincipal;
    } catch {
      return null;
    }
  },

  saveSession(accessToken: string, _refreshToken: string | null, admin: PlatformPrincipal): void {
    accessTokenInMemory = accessToken;
    purgeLegacyLocalStorageTokens();
    localStorage.setItem(ADMIN_KEY, JSON.stringify(admin));
  },

  updateAdmin(admin: PlatformPrincipal): void {
    localStorage.setItem(ADMIN_KEY, JSON.stringify(admin));
  },

  clear(): void {
    accessTokenInMemory = null;
    purgeLegacyLocalStorageTokens();
    try {
      localStorage.removeItem(ADMIN_KEY);
    } catch {
      // Ignorar si localStorage no está disponible
    }
  },
};

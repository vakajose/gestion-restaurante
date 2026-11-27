import {
  HttpInterceptorFn,
  HttpErrorResponse,
  HttpRequest,
  HttpHandlerFn,
  HttpEvent,
} from '@angular/common/http';
import { inject } from '@angular/core';
import {
  BehaviorSubject,
  Observable,
  catchError,
  filter,
  switchMap,
  take,
  throwError,
} from 'rxjs';
import { AuthService } from '../services/auth.service';
import { BranchContextService } from '../services/branch-context.service';

let isRefreshing = false;
const refreshTokenSubject = new BehaviorSubject<string | null>(null);

/**
 * Reinicia el estado interno de la cola de renovación silenciosa para pruebas unitarias.
 */
export function resetAuthInterceptorState(): void {
  isRefreshing = false;
  refreshTokenSubject.next(null);
}

function isPublicAuthUrl(url: string): boolean {
  return (
    url.includes('/api/v1/auth/login') ||
    url.includes('/api/v1/auth/register') ||
    url.includes('/api/v1/auth/onboarding') ||
    url.includes('/api/v1/auth/check-slug') ||
    url.includes('/api/v1/auth/refresh') ||
    url.includes('/api/v1/auth/logout')
  );
}

/**
 * Interceptor funcional que adjunta:
 * - Authorization: Bearer <token> (desde RAM)
 * - X-Branch-Id: <activeBranchId> (si existe contexto de sucursal activa)
 * - withCredentials: true para transporte de cookie HttpOnly
 * y gestiona Silent Refresh con cola RxJS ante respuestas 401 preservando operación POS offline (TASK-903).
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (isPublicAuthUrl(req.url)) {
    const publicReq = req.clone({
      withCredentials: true,
      setHeaders: {
        'X-Requested-With': 'XMLHttpRequest',
      },
    });
    return next(publicReq);
  }

  const authService = inject(AuthService);
  const branchContextService = inject(BranchContextService);

  const token = authService.getToken();
  const activeBranchId = branchContextService.activeBranchId();

  const setHeaders: Record<string, string> = {};
  if (token) {
    setHeaders['Authorization'] = `Bearer ${token}`;
  }
  if (activeBranchId) {
    setHeaders['X-Branch-Id'] = activeBranchId;
  }

  const authReq = req.clone({
    withCredentials: true,
    ...(Object.keys(setHeaders).length > 0 ? { setHeaders } : {}),
  });

  return next(authReq).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !isPublicAuthUrl(req.url)
      ) {
        return handle401Error(authReq, next, authService);
      }
      return throwError(() => error);
    })
  );
};

function handle401Error(
  req: HttpRequest<unknown>,
  next: HttpHandlerFn,
  authService: AuthService
): Observable<HttpEvent<unknown>> {
  if (!isRefreshing) {
    isRefreshing = true;
    refreshTokenSubject.next(null);

    return authService.refreshToken().pipe(
      switchMap((response) => {
        isRefreshing = false;
        const newToken = response.accessToken || response.token;
        refreshTokenSubject.next(newToken);
        return next(
          req.clone({
            withCredentials: true,
            setHeaders: {
              Authorization: `Bearer ${newToken}`,
            },
          })
        );
      }),
      catchError((err: unknown) => {
        isRefreshing = false;
        // Salvaguarda POS Offline (ADR-0003): ante caída de red (status === 0) tras F5,
        // no cerrar sesión ni limpiar estado para permitir persistencia local en Dexie.
        if (err instanceof HttpErrorResponse && err.status === 0 && authService.hasOfflineSessionMarker()) {
          return throwError(() => err);
        }
        authService.logout(false);
        return throwError(() => err);
      })
    );
  }

  // Encolar peticiones concurrentes hasta que el nuevo token esté listo
  return refreshTokenSubject.pipe(
    filter((token): token is string => token !== null),
    take(1),
    switchMap((newToken) =>
      next(
        req.clone({
          withCredentials: true,
          setHeaders: {
            Authorization: `Bearer ${newToken}`,
          },
        })
      )
    )
  );
}

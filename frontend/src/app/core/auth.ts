import { HttpClient, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { computed, inject, Service, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, tap, throwError } from 'rxjs';
import { Role, Session } from './models';

const STORAGE_KEY = 'stockline.session';

/** Signed-in user. The session disappears when the tab is closed. */
@Service()
export class Auth {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(readSession());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly token = computed(() => this.session()?.token ?? null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  readonly isManager = computed(() => this.hasRole('ADMIN', 'MANAGER'));

  hasRole(...roles: Role[]): boolean {
    const user = this.user();
    return user !== null && roles.includes(user.role);
  }

  /** Used only to show or hide actions: the server checks every request. */
  canAccess(locationId: number): boolean {
    return this.isAdmin() || this.user()?.locationId === locationId;
  }

  login(email: string, password: string) {
    return this.http.post<Session>('/api/auth/login', { email, password }).pipe(
      tap((session) => {
        sessionStorage.setItem(STORAGE_KEY, JSON.stringify(session));
        this.session.set(session);
      }),
    );
  }

  logout(): void {
    sessionStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
    this.router.navigateByUrl('/connexion');
  }
}

function readSession(): Session | null {
  const stored = sessionStorage.getItem(STORAGE_KEY);
  if (!stored) {
    return null;
  }
  const session = JSON.parse(stored) as Session;
  return new Date(session.expiresAt) > new Date() ? session : null;
}

/** Adds the token to API calls and signs out when the server no longer accepts it. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(Auth);
  const token = auth.token();
  if (!token || !request.url.startsWith('/api/')) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        auth.logout();
      }
      return throwError(() => error);
    }),
  );
};

/** Route guard: signed in, and with one of the given roles if any. */
export function requireRole(...roles: Role[]): CanActivateFn {
  return () => {
    const auth = inject(Auth);
    const router = inject(Router);
    if (!auth.user()) {
      return router.parseUrl('/connexion');
    }
    return roles.length === 0 || auth.hasRole(...roles) || router.parseUrl('/stock');
  };
}

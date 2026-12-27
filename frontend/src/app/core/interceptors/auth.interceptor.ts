import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../../services/auth.service';
import { NotificationService } from '../../services/notification.service';

const PUBLIC_AUTH_PATHS = [
  '/auth/login',
  '/auth/admin/login',
  '/auth/register',
  '/auth/forgot-password',
  '/auth/reset-password'
];

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const notification = inject(NotificationService);

  const isPublicAuthRequest = PUBLIC_AUTH_PATHS.some(p => req.url.includes(p));
  const token = authService.getToken();

  const authReq = token && !isPublicAuthRequest
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(authReq).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        if (error.status === 401 && !isPublicAuthRequest) {
          const wasAdmin = authService.isAdmin();
          authService.clearSession();
          router.navigate([wasAdmin ? '/admin/login' : '/login']);
        } else if (error.status === 403 && !isPublicAuthRequest) {
          notification.error(error.error?.message || 'Access denied. You do not have permission for this action.');
        }
      }
      return throwError(() => error);
    })
  );
};

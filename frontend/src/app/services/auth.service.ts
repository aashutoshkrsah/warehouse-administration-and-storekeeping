import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, catchError, firstValueFrom, map, of, tap } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  ChangePasswordRequest,
  ConfirmResetPasswordRequest,
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  ResetTokenValidationResponse,
  User,
  WarehouseAccessDto
} from '../models/warehouse.models';

const TOKEN_KEY = 'wh_inventory_jwt';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly baseUrl = `${environment.apiUrl}/auth`;

  private readonly _currentUser = signal<User | null>(null);
  readonly currentUser = this._currentUser.asReadonly();
  readonly isAuthenticated = computed(() => this._currentUser() !== null && this.getToken() !== null);
  readonly isAdmin = computed(() => this._currentUser()?.role === 'ADMIN');
  readonly isStorekeeper = computed(() => this._currentUser()?.role === 'STOREKEEPER');
  readonly userInitials = computed(() => {
    const name = this._currentUser()?.fullName?.trim();
    if (!name) return '?';
    const parts = name.split(/\s+/);
    return parts.length >= 2
      ? (parts[0][0] + parts[parts.length - 1][0]).toUpperCase()
      : name.slice(0, 2).toUpperCase();
  });

  initializeAuth(): Promise<void> {
    const token = this.getToken();
    if (!token) {
      this._currentUser.set(null);
      return Promise.resolve();
    }
    return firstValueFrom(
      this.http.get<User>(`${this.baseUrl}/me`).pipe(
        tap(user => this._currentUser.set(user)),
        map(() => void 0),
        catchError(() => {
          this.clearSession();
          return of(void 0);
        })
      )
    );
  }

  login(payload: LoginRequest): Observable<LoginResponse> {
    const endpoint = payload.portal === 'ADMIN' ? `${this.baseUrl}/admin/login` : `${this.baseUrl}/login`;
    return this.http.post<LoginResponse>(endpoint, payload).pipe(
      tap(res => {
        this.storeToken(res.token, payload.rememberMe);
        this._currentUser.set(res.user);
      })
    );
  }

  register(payload: RegisterRequest): Observable<User> {
    return this.http.post<User>(`${this.baseUrl}/register`, payload);
  }

  getRegistrationWarehouses(): Observable<WarehouseAccessDto[]> {
    return this.http.get<WarehouseAccessDto[]>(`${this.baseUrl}/warehouses`);
  }

  forgotPassword(emailOrUsername: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.baseUrl}/forgot-password`, { emailOrUsername });
  }

  validateResetToken(token: string): Observable<ResetTokenValidationResponse> {
    const params = new HttpParams().set('token', token);
    return this.http.get<ResetTokenValidationResponse>(`${this.baseUrl}/reset-password/validate`, { params });
  }

  confirmResetPassword(payload: ConfirmResetPasswordRequest): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.baseUrl}/reset-password`, payload);
  }

  logout(): void {
    const wasAdmin = this.isAdmin();
    const token = this.getToken();
    if (token) {
      this.http.post(`${this.baseUrl}/logout`, {}).subscribe({ error: () => {} });
    }
    this.clearSession();
    this.router.navigate([wasAdmin ? '/admin/login' : '/login']);
  }

  refreshCurrentUser(): Observable<User> {
    return this.http.get<User>(`${this.baseUrl}/me`).pipe(
      tap(user => this._currentUser.set(user))
    );
  }

  changePassword(payload: ChangePasswordRequest): Observable<{ message: string }> {
    return this.http.put<{ message: string }>(`${this.baseUrl}/change-password`, payload);
  }

  getToken(): string | null {
    return sessionStorage.getItem(TOKEN_KEY) || localStorage.getItem(TOKEN_KEY);
  }

  clearSession(): void {
    sessionStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(TOKEN_KEY);
    this._currentUser.set(null);
  }

  private storeToken(token: string, rememberMe: boolean): void {
    sessionStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(TOKEN_KEY);
    if (rememberMe) {
      localStorage.setItem(TOKEN_KEY, token);
    } else {
      sessionStorage.setItem(TOKEN_KEY, token);
    }
  }
}

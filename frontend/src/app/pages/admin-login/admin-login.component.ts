import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AuthService } from '../../services/auth.service';
import { NotificationService } from '../../services/notification.service';
import { extractApiErrorMessage } from '../../core/utils/api-error.util';

@Component({
  selector: 'app-admin-login',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatCheckboxModule,
    MatIconModule,
    MatProgressSpinnerModule
  ],
  template: `
    <div class="admin-login-page">
      <div class="admin-card">
        <div class="admin-top-banner">
          <div class="admin-shield">
            <mat-icon>admin_panel_settings</mat-icon>
          </div>
          <div>
            <span class="portal-tag">INVENTORY CONTROLLER PORTAL</span>
            <h1>Admin Sign In</h1>
          </div>
        </div>

        <div class="admin-body">
          <p class="subtitle">
            Restricted access for system administrators to manage master records,
            inventory valuation, reports, and user accounts.
          </p>

          <div *ngIf="errorMessage()" class="error-banner" role="alert">
            <mat-icon>error_outline</mat-icon>
            <span>{{ errorMessage() }}</span>
          </div>

          <form [formGroup]="form" (ngSubmit)="submit()" class="login-form">
            <mat-form-field appearance="outline" class="full-field">
              <mat-label>Admin Email or Username</mat-label>
              <mat-icon matPrefix>badge</mat-icon>
              <input matInput formControlName="usernameOrEmail" placeholder="e.g., admin or admin@warehouse.com" autocomplete="username" />
              <mat-error *ngIf="form.controls.usernameOrEmail.hasError('required')">Admin email or username is required</mat-error>
            </mat-form-field>

            <mat-form-field appearance="outline" class="full-field">
              <mat-label>Password</mat-label>
              <mat-icon matPrefix>lock_outline</mat-icon>
              <input matInput [type]="hidePassword() ? 'password' : 'text'" formControlName="password" placeholder="Enter administrator password" autocomplete="current-password" />
              <button mat-icon-button matSuffix type="button" (click)="hidePassword.set(!hidePassword())">
                <mat-icon>{{ hidePassword() ? 'visibility_off' : 'visibility' }}</mat-icon>
              </button>
              <mat-error *ngIf="form.controls.password.hasError('required')">Password is required</mat-error>
            </mat-form-field>

            <div class="form-options">
              <mat-checkbox formControlName="rememberMe" color="primary">Remember me</mat-checkbox>
              <a routerLink="/forgot-password" class="auth-link">Forgot password?</a>
            </div>

            <button mat-flat-button type="submit" class="admin-btn" [disabled]="loading()">
              <mat-spinner *ngIf="loading()" diameter="20"></mat-spinner>
              <span *ngIf="!loading()">Sign In to Admin Console</span>
              <span *ngIf="loading()">Verifying Admin Access...</span>
            </button>
          </form>

          <div class="demo-chip-wrap">
            <button type="button" class="demo-btn" (click)="fillAdminDemo()">
              Autofill Admin Demo (admin / Admin&#64;123)
            </button>
          </div>

          <div class="back-row">
            <a routerLink="/login" class="back-link">
              <mat-icon>arrow_back</mat-icon>
              <span>Back to Storekeeper Login</span>
            </a>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .admin-login-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
      background: radial-gradient(circle at top left, #1e3a6e 0%, #0f172a 70%);
    }
    .admin-card {
      width: 100%;
      max-width: 470px;
      background: #ffffff;
      border-radius: 16px;
      overflow: hidden;
      box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
    }
    .admin-top-banner {
      background: linear-gradient(135deg, #1f3864 0%, #111c36 100%);
      color: #ffffff;
      padding: 28px 32px;
      display: flex;
      align-items: center;
      gap: 16px;
    }
    .admin-shield {
      width: 52px;
      height: 52px;
      border-radius: 12px;
      background: rgba(96, 165, 250, 0.18);
      border: 1px solid rgba(96, 165, 250, 0.35);
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .admin-shield mat-icon { font-size: 28px; width: 28px; height: 28px; color: #93c5fd; }
    .portal-tag {
      display: inline-block;
      font-size: 10.5px;
      font-weight: 700;
      letter-spacing: 0.08em;
      color: #93c5fd;
      margin-bottom: 4px;
    }
    .admin-top-banner h1 { margin: 0; font-size: 22px; font-weight: 700; }
    .admin-body { padding: 28px 32px 30px; }
    .subtitle { margin: 0 0 20px; font-size: 13px; color: var(--text-secondary); line-height: 1.5; }
    .login-form { display: flex; flex-direction: column; gap: 8px; }
    .full-field { width: 100%; }
    .form-options { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
    .auth-link { font-size: 13px; color: var(--primary-blue); text-decoration: none; font-weight: 500; }
    .auth-link:hover { text-decoration: underline; }
    .admin-btn {
      height: 46px;
      background-color: #1f3864 !important;
      color: #ffffff !important;
      font-size: 15px;
      font-weight: 600;
      border-radius: 8px !important;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 10px;
    }
    .demo-chip-wrap { margin-top: 14px; text-align: center; }
    .demo-btn {
      background: #f1f5f9;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      padding: 6px 12px;
      font-size: 12px;
      color: #334155;
      cursor: pointer;
      font-family: inherit;
    }
    .demo-btn:hover { background: #e2e8f0; }
    .back-row {
      margin-top: 18px;
      padding-top: 16px;
      border-top: 1px solid var(--border-subtle);
      display: flex;
      justify-content: center;
    }
    .back-link {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      font-size: 13px;
      font-weight: 600;
      color: var(--text-secondary);
      text-decoration: none;
    }
    .back-link:hover { color: var(--primary-navy); }
    .back-link mat-icon { font-size: 16px; width: 16px; height: 16px; }
  `]
})
export class AdminLoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notification = inject(NotificationService);

  readonly hidePassword = signal(true);
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    usernameOrEmail: ['', Validators.required],
    password: ['', Validators.required],
    rememberMe: [false]
  });

  fillAdminDemo(): void {
    this.form.patchValue({ usernameOrEmail: 'admin', password: 'Admin@123' });
    this.errorMessage.set(null);
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);

    const raw = this.form.getRawValue();
    this.authService.login({
      usernameOrEmail: raw.usernameOrEmail.trim(),
      password: raw.password,
      rememberMe: raw.rememberMe,
      portal: 'ADMIN'
    }).subscribe({
      next: res => {
        this.loading.set(false);
        this.notification.success(`Welcome, ${res.user.fullName} (ADMIN).`);
        this.router.navigate(['/dashboard']);
      },
      error: err => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err, 'Invalid administrator credentials.'));
      }
    });
  }
}

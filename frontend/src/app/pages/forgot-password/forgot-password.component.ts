import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AuthService } from '../../services/auth.service';
import { extractApiErrorMessage } from '../../core/utils/api-error.util';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule
  ],
  template: `
    <div class="auth-page">
      <div class="auth-card">
        <div class="card-top">
          <div class="logo-wrap"><mat-icon>lock_reset</mat-icon></div>
          <div>
            <h1>Forgot Password</h1>
            <p>Available for both Storekeeper and Admin accounts</p>
          </div>
        </div>

        <div *ngIf="errorMessage()" class="error-banner">
          <mat-icon>error_outline</mat-icon>
          <span>{{ errorMessage() }}</span>
        </div>

        <div *ngIf="sentMessage()" class="success-banner">
          <mat-icon>mark_email_read</mat-icon>
          <span>{{ sentMessage() }}</span>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()" class="auth-form">
          <mat-form-field appearance="outline" class="full-field">
            <mat-label>Registered Email or Username</mat-label>
            <mat-icon matPrefix>mail_outline</mat-icon>
            <input matInput formControlName="emailOrUsername" placeholder="Enter your email or username" />
            <mat-error *ngIf="form.controls.emailOrUsername.hasError('required')">Email or username is required</mat-error>
          </mat-form-field>

          <button mat-flat-button class="submit-btn" type="submit" [disabled]="form.invalid || loading()">
            <mat-spinner *ngIf="loading()" diameter="20"></mat-spinner>
            <span *ngIf="!loading()">Send Reset Link</span>
            <span *ngIf="loading()">Sending Email...</span>
          </button>
        </form>

        <div class="links-footer">
          <a routerLink="/login">Storekeeper Login</a>
          <span>&bull;</span>
          <a routerLink="/admin/login">Admin Portal Login</a>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 24px;
      background: linear-gradient(135deg, #eef2f9 0%, #f4f6fa 100%);
    }
    .auth-card {
      width: 100%; max-width: 460px; background: #ffffff; border-radius: 16px; padding: 34px 36px;
      box-shadow: 0 18px 45px rgba(31, 56, 100, 0.12); border: 1px solid var(--border-subtle);
    }
    .card-top { display: flex; align-items: center; gap: 14px; margin-bottom: 22px; }
    .logo-wrap {
      width: 48px; height: 48px; border-radius: 12px; background: linear-gradient(135deg, #1f3864, #356ac3);
      color: #ffffff; display: flex; align-items: center; justify-content: center;
    }
    .card-top h1 { margin: 0; font-size: 22px; color: var(--primary-navy); }
    .card-top p { margin: 3px 0 0; font-size: 13px; color: var(--text-secondary); }
    .success-banner {
      display: flex; align-items: center; gap: 10px; padding: 12px 14px; border-radius: 8px;
      background: #f0fdf4; border: 1px solid #bbf7d0; color: #166534; font-size: 13.5px; margin-bottom: 16px;
    }
    .auth-form { display: flex; flex-direction: column; gap: 10px; }
    .full-field { width: 100%; }
    .submit-btn {
      height: 46px; background-color: var(--primary-blue) !important; color: #ffffff !important;
      font-weight: 600; font-size: 15px; border-radius: 8px !important;
      display: flex; align-items: center; justify-content: center; gap: 10px;
    }
    .links-footer {
      margin-top: 22px; padding-top: 16px; border-top: 1px solid var(--border-subtle);
      display: flex; justify-content: center; gap: 12px; font-size: 13px; color: var(--text-secondary);
    }
    .links-footer a { color: var(--primary-blue); font-weight: 600; text-decoration: none; }
    .links-footer a:hover { text-decoration: underline; }
  `]
})
export class ForgotPasswordComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);

  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly sentMessage = signal<string | null>(null);

  readonly form = this.fb.nonNullable.group({
    emailOrUsername: ['', Validators.required]
  });

  submit(): void {
    if (this.form.invalid) return;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.sentMessage.set(null);

    this.authService.forgotPassword(this.form.getRawValue().emailOrUsername.trim()).subscribe({
      next: res => {
        this.loading.set(false);
        this.sentMessage.set(res.message);
      },
      error: err => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err));
      }
    });
  }
}

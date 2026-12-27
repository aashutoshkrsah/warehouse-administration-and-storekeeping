import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { AuthService } from '../../services/auth.service';
import { ResetTokenValidationResponse } from '../../models/warehouse.models';
import { extractApiErrorMessage } from '../../core/utils/api-error.util';

function matchReset(group: AbstractControl): ValidationErrors | null {
  const p = group.get('newPassword')?.value;
  const c = group.get('confirmPassword')?.value;
  return p && c && p !== c ? { passwordMismatch: true } : null;
}

@Component({
  selector: 'app-reset-password',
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
          <div class="logo-wrap"><mat-icon>vpn_key</mat-icon></div>
          <div>
            <h1>Set New Password</h1>
            <p>Choose a strong password for your Warehouse Inventory account</p>
          </div>
        </div>

        <div *ngIf="validating()" class="loading-container">
          <mat-spinner diameter="36"></mat-spinner>
        </div>

        <div *ngIf="!validating() && invalidTokenMsg()" class="error-banner">
          <mat-icon>error_outline</mat-icon>
          <span>{{ invalidTokenMsg() }}</span>
        </div>

        <div *ngIf="!validating() && invalidTokenMsg()" class="links-footer">
          <a routerLink="/forgot-password">Request a new reset link</a>
          <span>&bull;</span>
          <a routerLink="/login">Back to Login</a>
        </div>

        <ng-container *ngIf="!validating() && tokenInfo() as info">
          <div class="account-chip">
            <span>Account: <strong>{{ info.username }}</strong> ({{ info.email }})</span>
            <span class="role-badge">{{ info.role }}</span>
          </div>

          <div *ngIf="errorMessage()" class="error-banner">
            <mat-icon>error_outline</mat-icon>
            <span>{{ errorMessage() }}</span>
          </div>

          <div *ngIf="completed()" class="success-box">
            <mat-icon>check_circle</mat-icon>
            <div>
              <strong>Password updated!</strong>
              <p>Your new password is active. Continue to sign in.</p>
              <a
                mat-flat-button
                class="submit-btn"
                [routerLink]="info.role === 'ADMIN' ? '/admin/login' : '/login'"
              >
                Go to {{ info.role === 'ADMIN' ? 'Admin Login' : 'Storekeeper Login' }}
              </a>
            </div>
          </div>

          <form *ngIf="!completed()" [formGroup]="form" (ngSubmit)="submit()" class="auth-form">
            <mat-form-field appearance="outline" class="full-field">
              <mat-label>New Password</mat-label>
              <input matInput [type]="hide() ? 'password' : 'text'" formControlName="newPassword" />
              <button mat-icon-button matSuffix type="button" (click)="hide.set(!hide())">
                <mat-icon>{{ hide() ? 'visibility_off' : 'visibility' }}</mat-icon>
              </button>
              <mat-hint>8+ chars, uppercase, lowercase &amp; number</mat-hint>
              <mat-error *ngIf="form.controls.newPassword.hasError('required')">New password is required</mat-error>
              <mat-error *ngIf="form.controls.newPassword.hasError('pattern')">8+ chars, upper, lower &amp; number</mat-error>
            </mat-form-field>

            <mat-form-field appearance="outline" class="full-field">
              <mat-label>Confirm New Password</mat-label>
              <input matInput [type]="hide() ? 'password' : 'text'" formControlName="confirmPassword" />
              <mat-error *ngIf="form.controls.confirmPassword.hasError('required')">Confirm password is required</mat-error>
            </mat-form-field>

            <div *ngIf="form.hasError('passwordMismatch') && form.controls.confirmPassword.touched" class="mismatch">
              Passwords do not match.
            </div>

            <button mat-flat-button class="submit-btn" type="submit" [disabled]="form.invalid || submitting()">
              {{ submitting() ? 'Saving Password...' : 'Save New Password' }}
            </button>
          </form>
        </ng-container>
      </div>
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 24px;
      background: linear-gradient(135deg, #eef2f9 0%, #f4f6fa 100%);
    }
    .auth-card {
      width: 100%; max-width: 480px; background: #ffffff; border-radius: 16px; padding: 34px 36px;
      box-shadow: 0 18px 45px rgba(31, 56, 100, 0.12); border: 1px solid var(--border-subtle);
    }
    .card-top { display: flex; align-items: center; gap: 14px; margin-bottom: 20px; }
    .logo-wrap {
      width: 48px; height: 48px; border-radius: 12px; background: linear-gradient(135deg, #1f3864, #356ac3);
      color: #ffffff; display: flex; align-items: center; justify-content: center;
    }
    .card-top h1 { margin: 0; font-size: 22px; color: var(--primary-navy); }
    .card-top p { margin: 3px 0 0; font-size: 13px; color: var(--text-secondary); }
    .account-chip {
      display: flex; justify-content: space-between; align-items: center; gap: 8px;
      background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 10px 14px;
      font-size: 13px; margin-bottom: 16px;
    }
    .role-badge {
      padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 700;
      background: #dbeafe; color: #1d4ed8;
    }
    .auth-form { display: flex; flex-direction: column; gap: 10px; }
    .full-field { width: 100%; }
    .mismatch { color: #dc3545; font-size: 12.5px; font-weight: 500; }
    .submit-btn {
      height: 46px; background-color: var(--primary-blue) !important; color: #ffffff !important;
      font-weight: 600; font-size: 15px; border-radius: 8px !important; text-decoration: none;
      display: flex; align-items: center; justify-content: center;
    }
    .success-box {
      display: flex; gap: 12px; background: #f0fdf4; border: 1px solid #bbf7d0;
      border-radius: 10px; padding: 16px; color: #166534;
    }
    .success-box mat-icon { color: #16a36a; font-size: 28px; width: 28px; height: 28px; }
    .success-box p { margin: 4px 0 12px; font-size: 13px; }
    .links-footer {
      margin-top: 16px; display: flex; justify-content: center; gap: 12px; font-size: 13px;
    }
    .links-footer a { color: var(--primary-blue); font-weight: 600; text-decoration: none; }
  `]
})
export class ResetPasswordComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly authService = inject(AuthService);

  private token = '';
  readonly hide = signal(true);
  readonly validating = signal(true);
  readonly submitting = signal(false);
  readonly completed = signal(false);
  readonly invalidTokenMsg = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly tokenInfo = signal<ResetTokenValidationResponse | null>(null);

  readonly form = this.fb.nonNullable.group({
    newPassword: ['', [Validators.required, Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,100}$/)]],
    confirmPassword: ['', Validators.required]
  }, { validators: matchReset });

  ngOnInit(): void {
    this.token = this.route.snapshot.queryParamMap.get('token') || '';
    if (!this.token) {
      this.validating.set(false);
      this.invalidTokenMsg.set('Password reset link is missing a token.');
      return;
    }
    this.authService.validateResetToken(this.token).subscribe({
      next: info => {
        this.tokenInfo.set(info);
        this.validating.set(false);
      },
      error: err => {
        this.invalidTokenMsg.set(extractApiErrorMessage(err, 'Password reset link is invalid or has expired.'));
        this.validating.set(false);
      }
    });
  }

  submit(): void {
    if (this.form.invalid || !this.token) return;
    this.submitting.set(true);
    this.errorMessage.set(null);

    const raw = this.form.getRawValue();
    this.authService.confirmResetPassword({
      token: this.token,
      newPassword: raw.newPassword,
      confirmPassword: raw.confirmPassword
    }).subscribe({
      next: () => {
        this.submitting.set(false);
        this.completed.set(true);
      },
      error: err => {
        this.submitting.set(false);
        this.errorMessage.set(extractApiErrorMessage(err));
      }
    });
  }
}

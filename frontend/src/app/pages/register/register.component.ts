import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { WarehouseAccessDto } from '../../models/warehouse.models';
import { AuthService } from '../../services/auth.service';
import { NotificationService } from '../../services/notification.service';
import { extractApiErrorMessage } from '../../core/utils/api-error.util';

function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  const p = group.get('password')?.value;
  const c = group.get('confirmPassword')?.value;
  return p && c && p !== c ? { passwordMismatch: true } : null;
}

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule
  ],
  template: `
    <div class="auth-page">
      <div class="auth-card">
        <div class="card-top">
          <div class="logo-wrap"><mat-icon>person_add</mat-icon></div>
          <div>
            <h1>Storekeeper Registration</h1>
            <p>Create a Storekeeper account to access warehouse stock operations</p>
          </div>
        </div>

        <div *ngIf="errorMessage()" class="error-banner">
          <mat-icon>error_outline</mat-icon>
          <span>{{ errorMessage() }}</span>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()" class="form-grid">
          <mat-form-field appearance="outline" class="full-span">
            <mat-label>Full Name</mat-label>
            <input matInput formControlName="fullName" placeholder="e.g., Priya Nair" maxlength="150" />
            <mat-error *ngIf="form.controls.fullName.hasError('required')">Full name is required</mat-error>
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Username</mat-label>
            <input matInput formControlName="username" placeholder="e.g., priya.nair" maxlength="80" />
            <mat-error *ngIf="form.controls.username.hasError('required')">Username is required</mat-error>
            <mat-error *ngIf="form.controls.username.hasError('pattern')">Letters, numbers, . _ - only</mat-error>
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Email</mat-label>
            <input matInput type="email" formControlName="email" placeholder="priya@warehouse.com" maxlength="150" />
            <mat-error *ngIf="form.controls.email.hasError('required')">Email is required</mat-error>
            <mat-error *ngIf="form.controls.email.hasError('email')">Enter a valid email address</mat-error>
          </mat-form-field>

          <mat-form-field appearance="outline" class="full-span" subscriptSizing="dynamic">
            <mat-label>Assigned Warehouse</mat-label>
            <mat-select formControlName="assignedWarehouseId">
              <mat-option *ngFor="let w of warehouses()" [value]="w.warehouseId">
                {{ w.warehouseName }} ({{ w.location }})
              </mat-option>
            </mat-select>
            <mat-hint>Each Storekeeper operates exclusively within one assigned warehouse</mat-hint>
            <mat-error *ngIf="form.controls.assignedWarehouseId.hasError('required')">Assigned warehouse is required</mat-error>
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Password</mat-label>
            <input matInput [type]="hidePass() ? 'password' : 'text'" formControlName="password" />
            <button mat-icon-button matSuffix type="button" (click)="hidePass.set(!hidePass())">
              <mat-icon>{{ hidePass() ? 'visibility_off' : 'visibility' }}</mat-icon>
            </button>
            <mat-hint>8+ chars, uppercase, lowercase &amp; number</mat-hint>
            <mat-error *ngIf="form.controls.password.hasError('required')">Password is required</mat-error>
            <mat-error *ngIf="form.controls.password.hasError('pattern')">8+ chars, upper, lower &amp; number</mat-error>
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>Confirm Password</mat-label>
            <input matInput [type]="hidePass() ? 'password' : 'text'" formControlName="confirmPassword" />
            <mat-error *ngIf="form.controls.confirmPassword.hasError('required')">Confirm password is required</mat-error>
          </mat-form-field>

          <div *ngIf="form.hasError('passwordMismatch') && form.controls.confirmPassword.touched" class="mismatch full-span">
            Password and confirm password do not match.
          </div>

          <button mat-flat-button class="submit-btn full-span" type="submit" [disabled]="form.invalid || loading()">
            <mat-spinner *ngIf="loading()" diameter="20"></mat-spinner>
            <span *ngIf="!loading()">Create Storekeeper Account</span>
            <span *ngIf="loading()">Registering...</span>
          </button>
        </form>

        <div class="links-footer">
          <span>Already registered?</span>
          <a routerLink="/login">Sign in to Storekeeper Portal</a>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
      background: linear-gradient(135deg, #eef2f9 0%, #f4f6fa 100%);
    }
    .auth-card {
      width: 100%;
      max-width: 560px;
      background: #ffffff;
      border-radius: 16px;
      padding: 34px 36px;
      box-shadow: 0 18px 45px rgba(31, 56, 100, 0.12);
      border: 1px solid var(--border-subtle);
    }
    .card-top { display: flex; align-items: center; gap: 14px; margin-bottom: 22px; }
    .logo-wrap {
      width: 48px; height: 48px; border-radius: 12px;
      background: linear-gradient(135deg, #1f3864, #356ac3);
      color: #ffffff; display: flex; align-items: center; justify-content: center;
    }
    .card-top h1 { margin: 0; font-size: 22px; color: var(--primary-navy); }
    .card-top p { margin: 3px 0 0; font-size: 13px; color: var(--text-secondary); }
    .form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
    .full-span { grid-column: 1 / -1; }
    .mismatch { color: #dc3545; font-size: 12.5px; font-weight: 500; }
    .submit-btn {
      height: 46px;
      margin-top: 6px;
      background-color: var(--primary-blue) !important;
      color: #ffffff !important;
      font-weight: 600;
      font-size: 15px;
      border-radius: 8px !important;
      display: flex; align-items: center; justify-content: center; gap: 10px;
    }
    .links-footer {
      margin-top: 20px; text-align: center; font-size: 13px; color: var(--text-secondary);
      display: flex; justify-content: center; gap: 6px;
    }
    .links-footer a { color: var(--primary-blue); font-weight: 600; text-decoration: none; }
    .links-footer a:hover { text-decoration: underline; }
    @media (max-width: 560px) {
      .form-grid { grid-template-columns: 1fr; }
      .auth-card { padding: 26px 20px; }
    }
  `]
})
export class RegisterComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notification = inject(NotificationService);

  readonly hidePass = signal(true);
  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly warehouses = signal<WarehouseAccessDto[]>([]);

  readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.maxLength(150)]],
    username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(80), Validators.pattern(/^[a-zA-Z0-9._-]+$/)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    assignedWarehouseId: [null as number | null, Validators.required],
    password: ['', [Validators.required, Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,100}$/)]],
    confirmPassword: ['', Validators.required]
  }, { validators: passwordsMatch });

  ngOnInit(): void {
    this.authService.getRegistrationWarehouses().subscribe({
      next: rows => {
        this.warehouses.set(rows);
        if (rows.length > 0 && !this.form.controls.assignedWarehouseId.value) {
          this.form.patchValue({ assignedWarehouseId: rows[0].warehouseId });
        }
      },
      error: () => this.warehouses.set([])
    });
  }

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading.set(true);
    this.errorMessage.set(null);

    const raw = this.form.getRawValue();
    this.authService.register({
      fullName: (raw.fullName || '').trim(),
      username: (raw.username || '').trim(),
      email: (raw.email || '').trim(),
      assignedWarehouseId: raw.assignedWarehouseId,
      password: raw.password || '',
      confirmPassword: raw.confirmPassword || ''
    }).subscribe({
      next: user => {
        this.loading.set(false);
        this.notification.success(`Account created for ${user.username}. Please sign in.`);
        this.router.navigate(['/login']);
      },
      error: err => {
        this.loading.set(false);
        this.errorMessage.set(extractApiErrorMessage(err));
      }
    });
  }
}

import { Component, Inject, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { User, UserRole, Warehouse } from '../../models/warehouse.models';
import { UserService } from '../../services/user.service';
import { WarehouseService } from '../../services/warehouse.service';
import { NotificationService } from '../../services/notification.service';
import { extractApiErrorMessage } from '../../core/utils/api-error.util';

function matchOptionalPasswords(group: AbstractControl): ValidationErrors | null {
  const p = group.get('password')?.value || '';
  const c = group.get('confirmPassword')?.value || '';
  const sendInvite = group.get('sendInviteEmail')?.value;
  if (!p && !c && sendInvite) {
    return null;
  }
  if (p && !/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,100}$/.test(p)) {
    return { weakPassword: true };
  }
  if (p !== c) {
    return { passwordMismatch: true };
  }
  return null;
}

@Component({
  selector: 'app-user-dialog',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatCheckboxModule,
    MatButtonModule,
    MatIconModule
  ],
  template: `
    <h2 mat-dialog-title>{{ isEdit ? 'Edit User Account' : 'Add / Register New User' }}</h2>
    <form [formGroup]="form" (ngSubmit)="submit()">
      <mat-dialog-content class="dialog-grid">
        <div *ngIf="errorMessage()" class="error-banner full-span">{{ errorMessage() }}</div>

        <mat-form-field appearance="outline" class="full-span">
          <mat-label>Full Name</mat-label>
          <input matInput formControlName="fullName" placeholder="e.g., Alex Smith" maxlength="150" />
          <mat-error *ngIf="form.controls.fullName.hasError('required')">Full name is required</mat-error>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Username</mat-label>
          <input matInput formControlName="username" placeholder="e.g., alex.smith" maxlength="80" />
          <mat-error *ngIf="form.controls.username.hasError('required')">Username is required</mat-error>
          <mat-error *ngIf="form.controls.username.hasError('pattern')">Letters, numbers, . _ - only</mat-error>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" placeholder="alex@warehouse.com" maxlength="150" />
          <mat-error *ngIf="form.controls.email.hasError('required')">Email is required</mat-error>
          <mat-error *ngIf="form.controls.email.hasError('email')">Enter a valid email address</mat-error>
        </mat-form-field>

        <ng-container *ngIf="!isEdit">
          <div class="full-span invite-box">
            <mat-checkbox formControlName="sendInviteEmail" color="primary">
              Send email with password-change link to this user
            </mat-checkbox>
            <div class="invite-hint" *ngIf="form.controls.sendInviteEmail.value">
              Leave password blank to auto-generate a temporary password, or set an initial password below. The user will receive an email link to set/change their password.
            </div>
          </div>

          <mat-form-field appearance="outline">
            <mat-label>{{ form.controls.sendInviteEmail.value ? 'Initial Password (Optional)' : 'Password *' }}</mat-label>
            <input matInput [type]="hidePass() ? 'password' : 'text'" formControlName="password" />
            <button mat-icon-button matSuffix type="button" (click)="hidePass.set(!hidePass())">
              <mat-icon>{{ hidePass() ? 'visibility_off' : 'visibility' }}</mat-icon>
            </button>
            <mat-hint>8+ chars, upper, lower &amp; number</mat-hint>
          </mat-form-field>

          <mat-form-field appearance="outline">
            <mat-label>{{ form.controls.sendInviteEmail.value ? 'Confirm Password (Optional)' : 'Confirm Password *' }}</mat-label>
            <input matInput [type]="hidePass() ? 'password' : 'text'" formControlName="confirmPassword" />
          </mat-form-field>

          <div *ngIf="form.hasError('weakPassword') && form.controls.password.touched" class="mismatch full-span">
            Password must be at least 8 characters with uppercase, lowercase, and a number.
          </div>
          <div *ngIf="form.hasError('passwordMismatch') && (form.controls.confirmPassword.touched || form.controls.password.touched)" class="mismatch full-span">
            Passwords do not match.
          </div>
        </ng-container>

        <mat-form-field appearance="outline">
          <mat-label>Role</mat-label>
          <mat-select formControlName="role">
            <mat-option value="STOREKEEPER">STOREKEEPER</mat-option>
            <mat-option value="ADMIN">ADMIN (Inventory Controller)</mat-option>
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Account Status</mat-label>
          <mat-select formControlName="active">
            <mat-option [value]="true">Active</mat-option>
            <mat-option [value]="false">Inactive</mat-option>
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline" class="full-span" subscriptSizing="dynamic" *ngIf="form.controls.role.value === 'STOREKEEPER'">
          <mat-label>Assigned Warehouse</mat-label>
          <mat-select formControlName="assignedWarehouseId">
            <mat-option *ngFor="let w of warehouses()" [value]="w.warehouseId">
              {{ w.warehouseName }} ({{ w.location }})
            </mat-option>
          </mat-select>
          <mat-hint>Every Storekeeper operates within exactly one assigned warehouse</mat-hint>
          <mat-error *ngIf="form.controls.assignedWarehouseId.hasError('required')">
            Assigned warehouse is required for Storekeepers
          </mat-error>
        </mat-form-field>
      </mat-dialog-content>

      <mat-dialog-actions align="end">
        <button mat-button type="button" (click)="dialogRef.close(false)" [disabled]="saving()">Cancel</button>
        <button mat-flat-button color="primary" type="submit" [disabled]="form.invalid || saving()">
          {{ saving() ? 'Saving...' : (isEdit ? 'Update User' : 'Create User') }}
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: [`
    .dialog-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 12px;
      min-width: 500px;
      padding-top: 8px;
    }
    .full-span { grid-column: 1 / -1; }
    .invite-box {
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      border-radius: 8px;
      padding: 8px 12px;
    }
    .invite-hint {
      font-size: 12px;
      color: #475569;
      margin: 4px 0 0 28px;
      line-height: 1.4;
    }
    .mismatch { color: #dc3545; font-size: 12px; font-weight: 500; }
    @media (max-width: 560px) {
      .dialog-grid { grid-template-columns: 1fr; min-width: 260px; }
    }
  `]
})
export class UserDialogComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly userService = inject(UserService);
  private readonly warehouseService = inject(WarehouseService);
  private readonly notification = inject(NotificationService);

  readonly saving = signal(false);
  readonly hidePass = signal(true);
  readonly errorMessage = signal<string | null>(null);
  readonly warehouses = signal<Warehouse[]>([]);
  readonly isEdit: boolean;

  readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.maxLength(150)]],
    username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(80), Validators.pattern(/^[a-zA-Z0-9._-]+$/)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    password: [''],
    confirmPassword: [''],
    role: ['STOREKEEPER' as UserRole, Validators.required],
    assignedWarehouseId: [null as number | null, Validators.required],
    active: [true, Validators.required],
    sendInviteEmail: [true]
  }, { validators: matchOptionalPasswords });

  constructor(
    public readonly dialogRef: MatDialogRef<UserDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public readonly data: User | null
  ) {
    this.isEdit = Boolean(data?.userId);
  }

  ngOnInit(): void {
    this.warehouseService.getAll().subscribe({
      next: list => {
        this.warehouses.set(list);
        if (!this.isEdit && this.form.controls.role.value === 'STOREKEEPER'
          && !this.form.controls.assignedWarehouseId.value && list.length > 0) {
          this.form.patchValue({ assignedWarehouseId: list[0].warehouseId ?? null });
        }
      },
      error: () => this.warehouses.set([])
    });

    this.form.controls.role.valueChanges.subscribe(role => {
      const whCtrl = this.form.controls.assignedWarehouseId;
      if (role === 'STOREKEEPER') {
        whCtrl.setValidators([Validators.required]);
      } else {
        whCtrl.clearValidators();
        whCtrl.setValue(null);
      }
      whCtrl.updateValueAndValidity();
    });

    if (this.isEdit && this.data) {
      this.form.clearValidators();
      this.form.patchValue({
        fullName: this.data.fullName,
        username: this.data.username,
        email: this.data.email,
        role: this.data.role,
        assignedWarehouseId: this.data.assignedWarehouseId ?? null,
        active: this.data.active
      });
      if (this.data.role !== 'STOREKEEPER') {
        this.form.controls.assignedWarehouseId.clearValidators();
      }
      this.form.controls.assignedWarehouseId.updateValueAndValidity();
      this.form.updateValueAndValidity();
    }
  }

  submit(): void {
    if (this.form.invalid) return;
    const raw = this.form.getRawValue();
    if (!this.isEdit && !raw.sendInviteEmail && !raw.password) {
      this.errorMessage.set('Password is required when invite email is disabled.');
      return;
    }

    this.saving.set(true);
    this.errorMessage.set(null);

    if (this.isEdit && this.data) {
      this.userService.update(this.data.userId, {
        fullName: (raw.fullName || '').trim(),
        username: (raw.username || '').trim(),
        email: (raw.email || '').trim(),
        role: raw.role || 'STOREKEEPER',
        assignedWarehouseId: raw.role === 'STOREKEEPER' ? (raw.assignedWarehouseId ?? null) : null,
        active: Boolean(raw.active)
      }).subscribe({
        next: () => {
          this.notification.success('User account updated.');
          this.dialogRef.close(true);
        },
        error: err => {
          this.errorMessage.set(extractApiErrorMessage(err));
          this.saving.set(false);
        }
      });
    } else {
      const sendInvite = Boolean(raw.sendInviteEmail);
      this.userService.create({
        fullName: (raw.fullName || '').trim(),
        username: (raw.username || '').trim(),
        email: (raw.email || '').trim(),
        password: raw.password?.trim() || undefined,
        confirmPassword: raw.confirmPassword?.trim() || undefined,
        role: raw.role || 'STOREKEEPER',
        assignedWarehouseId: raw.role === 'STOREKEEPER' ? (raw.assignedWarehouseId ?? null) : null,
        active: Boolean(raw.active),
        sendInviteEmail: sendInvite
      }).subscribe({
        next: () => {
          this.notification.success(
            sendInvite
              ? 'User created and password-change email sent.'
              : 'User account created.'
          );
          this.dialogRef.close(true);
        },
        error: err => {
          this.errorMessage.set(extractApiErrorMessage(err));
          this.saving.set(false);
        }
      });
    }
  }
}

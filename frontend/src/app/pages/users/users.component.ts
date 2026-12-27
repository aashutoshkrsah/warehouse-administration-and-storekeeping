import { Component, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { User, UserRole, Warehouse, WarehouseViewPermission } from '../../models/warehouse.models';
import { UserService } from '../../services/user.service';
import { WarehouseService } from '../../services/warehouse.service';
import { AuthService } from '../../services/auth.service';
import { NotificationService } from '../../services/notification.service';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog/confirm-dialog.component';
import { UserDialogComponent } from './user-dialog.component';
import { ResetPasswordDialogComponent } from './reset-password-dialog.component';
import { extractApiErrorMessage } from '../../core/utils/api-error.util';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatTableModule,
    MatPaginatorModule,
    MatSortModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule,
    MatIconModule,
    MatDialogModule,
    MatProgressSpinnerModule,
    MatTooltipModule
  ],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">User Management</h1>
        <p class="page-subtitle">Manage Admin and Storekeeper accounts, roles, and access status</p>
      </div>
      <button mat-flat-button class="btn-primary-navy" (click)="openUserDialog()">
        <mat-icon>person_add</mat-icon>
        Add User
      </button>
    </div>

    <div *ngIf="errorMessage()" class="error-banner">
      <mat-icon>error_outline</mat-icon>
      <span>{{ errorMessage() }}</span>
    </div>

    <div class="enterprise-card">
      <div class="table-toolbar">
        <mat-form-field appearance="outline" class="search-field compact-field">
          <mat-label>Search users</mat-label>
          <mat-icon matPrefix>search</mat-icon>
          <input matInput [(ngModel)]="searchTerm" (ngModelChange)="loadUsers()" placeholder="Full name, username, or email..." />
        </mat-form-field>

        <mat-form-field appearance="outline" class="filter-field compact-field">
          <mat-label>Filter by Role</mat-label>
          <mat-select [(ngModel)]="roleFilter" (ngModelChange)="loadUsers()">
            <mat-option value="">All Roles</mat-option>
            <mat-option value="ADMIN">ADMIN</mat-option>
            <mat-option value="STOREKEEPER">STOREKEEPER</mat-option>
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline" class="filter-field compact-field">
          <mat-label>Filter by Status</mat-label>
          <mat-select [(ngModel)]="statusFilter" (ngModelChange)="loadUsers()">
            <mat-option [value]="null">All Statuses</mat-option>
            <mat-option [value]="true">Active</mat-option>
            <mat-option [value]="false">Inactive</mat-option>
          </mat-select>
        </mat-form-field>
      </div>

      <div *ngIf="loading()" class="loading-container">
        <mat-spinner diameter="40"></mat-spinner>
      </div>

      <div *ngIf="!loading()" class="table-wrapper">
        <table mat-table [dataSource]="dataSource" matSort class="full-width-table">
          <ng-container matColumnDef="userId">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>User ID</th>
            <td mat-cell *matCellDef="let row" class="numeric-cell">#{{ row.userId }}</td>
          </ng-container>

          <ng-container matColumnDef="fullName">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Full Name</th>
            <td mat-cell *matCellDef="let row">
              <strong>{{ row.fullName }}</strong>
              <span *ngIf="isSelf(row)" class="you-tag">You</span>
            </td>
          </ng-container>

          <ng-container matColumnDef="email">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Email</th>
            <td mat-cell *matCellDef="let row">{{ row.email }}</td>
          </ng-container>

          <ng-container matColumnDef="username">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Username</th>
            <td mat-cell *matCellDef="let row" class="mono">{{ row.username }}</td>
          </ng-container>

          <ng-container matColumnDef="role">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Role</th>
            <td mat-cell *matCellDef="let row">
              <span class="role-pill" [class.admin-pill]="row.role === 'ADMIN'">{{ row.role }}</span>
            </td>
          </ng-container>

          <ng-container matColumnDef="assignedWarehouse">
            <th mat-header-cell *matHeaderCellDef>Assigned Warehouse</th>
            <td mat-cell *matCellDef="let row">
              <span *ngIf="row.role === 'ADMIN'" class="wh-pill admin-wh">All Warehouses</span>
              <div *ngIf="row.role === 'STOREKEEPER'" class="wh-cell">
                <span class="wh-pill">{{ row.assignedWarehouseName || 'Unassigned' }}</span>
                <span *ngIf="row.viewOnlyWarehouses?.length" class="view-count-pill">
                  +{{ row.viewOnlyWarehouses.length }} View-Only
                </span>
              </div>
            </td>
          </ng-container>

          <ng-container matColumnDef="active">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Account Status</th>
            <td mat-cell *matCellDef="let row">
              <span class="status-pill" [class.active-pill]="row.active">{{ row.active ? 'ACTIVE' : 'INACTIVE' }}</span>
            </td>
          </ng-container>

          <ng-container matColumnDef="createdAt">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Date Created</th>
            <td mat-cell *matCellDef="let row">{{ row.createdAt | date:'MMM d, y' }}</td>
          </ng-container>

          <ng-container matColumnDef="actions">
            <th mat-header-cell *matHeaderCellDef>Actions</th>
            <td mat-cell *matCellDef="let row">
              <button mat-icon-button color="primary" matTooltip="Edit user" (click)="openUserDialog(row)">
                <mat-icon>edit</mat-icon>
              </button>
              <button mat-icon-button matTooltip="Reset password" (click)="openResetPassword(row)">
                <mat-icon>lock_reset</mat-icon>
              </button>
              <button
                mat-icon-button
                [color]="row.active ? 'warn' : 'primary'"
                [disabled]="isSelf(row) && row.active"
                [matTooltip]="isSelf(row) ? 'Cannot deactivate your own account' : (row.active ? 'Deactivate account' : 'Activate account')"
                (click)="toggleStatus(row)"
              >
                <mat-icon>{{ row.active ? 'person_off' : 'how_to_reg' }}</mat-icon>
              </button>
            </td>
          </ng-container>

          <tr mat-header-row *matHeaderRowDef="displayedColumns"></tr>
          <tr mat-row *matRowDef="let row; columns: displayedColumns;"></tr>
        </table>

        <div *ngIf="dataSource.data.length === 0" class="empty-state">
          <mat-icon>manage_accounts</mat-icon>
          <p>No users match the selected filters.</p>
        </div>

        <mat-paginator [pageSizeOptions]="[10, 25, 50]" showFirstLastButtons></mat-paginator>
      </div>
    </div>

    <!-- WAREHOUSE VIEWING PERMISSIONS SECTION -->
    <div class="enterprise-card permissions-section">
      <div class="section-header-row">
        <div>
          <h2 class="section-title">Warehouse Viewing Permissions</h2>
          <p class="section-subtitle">
            Grant or revoke read-only access for a Storekeeper to inspect additional warehouses without allowing stock edits or transfers.
          </p>
        </div>
      </div>

      <div *ngIf="permissionError()" class="error-banner">
        <mat-icon>error_outline</mat-icon>
        <span>{{ permissionError() }}</span>
      </div>

      <div class="permission-grant-bar">
        <mat-form-field appearance="outline" class="perm-select compact-field">
          <mat-label>Select Storekeeper</mat-label>
          <mat-select [ngModel]="selectedStorekeeperId()" (ngModelChange)="onSelectStorekeeper($event)">
            <mat-option *ngFor="let sk of storekeepers()" [value]="sk.userId">
              {{ sk.fullName }} ({{ sk.username }}) &mdash; Own: {{ sk.assignedWarehouseName || 'Unassigned' }}
            </mat-option>
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline" class="perm-select compact-field">
          <mat-label>Select Warehouse (View Only)</mat-label>
          <mat-select [ngModel]="selectedGrantWarehouseId()" (ngModelChange)="selectedGrantWarehouseId.set($event)" [disabled]="!selectedStorekeeperId()">
            <mat-option *ngFor="let w of grantableWarehouses()" [value]="w.warehouseId">
              {{ w.warehouseName }} ({{ w.location }})
            </mat-option>
          </mat-select>
          <mat-hint *ngIf="selectedStorekeeperId() && grantableWarehouses().length === 0">
            No additional warehouses available to grant
          </mat-hint>
        </mat-form-field>

        <button
          mat-flat-button
          class="btn-primary-navy grant-btn"
          [disabled]="!selectedStorekeeperId() || !selectedGrantWarehouseId() || granting()"
          (click)="grantPermission()"
        >
          <mat-icon>visibility</mat-icon>
          {{ granting() ? 'Granting...' : 'Grant Viewing Permission' }}
        </button>
      </div>

      <div *ngIf="permissions().length === 0" class="empty-state compact-empty">
        <mat-icon>lock</mat-icon>
        <p>No additional warehouse viewing permissions have been granted yet.</p>
      </div>

      <div *ngIf="permissions().length > 0" class="table-wrapper">
        <table class="perm-table">
          <thead>
            <tr>
              <th>Storekeeper</th>
              <th>Own Assigned Warehouse</th>
              <th>Permitted Warehouse (View Only)</th>
              <th>Granted By</th>
              <th>Granted Date</th>
              <th class="actions-col">Action</th>
            </tr>
          </thead>
          <tbody>
            <tr *ngFor="let perm of permissions()">
              <td>
                <strong>{{ perm.userFullName }}</strong>
                <span class="mono muted-user"> ({{ perm.username }})</span>
              </td>
              <td>{{ perm.assignedWarehouseName || 'Unassigned' }}</td>
              <td>
                <span class="wh-pill view-only-pill">{{ perm.warehouseName }} ({{ perm.warehouseLocation }})</span>
              </td>
              <td>{{ perm.grantedByUsername || 'System' }}</td>
              <td>{{ perm.grantedAt | date:'MMM d, y h:mm a' }}</td>
              <td class="actions-col">
                <button
                  mat-stroked-button
                  color="warn"
                  (click)="revokePermission(perm)"
                >
                  <mat-icon>remove_circle_outline</mat-icon>
                  Revoke
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  `,
  styles: [`
    .mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 12.5px; }
    .you-tag {
      margin-left: 6px;
      padding: 1px 7px;
      border-radius: 999px;
      font-size: 10px;
      font-weight: 700;
      background: #dbeafe;
      color: #1d4ed8;
    }
    .role-pill {
      display: inline-block;
      padding: 3px 10px;
      border-radius: 999px;
      font-size: 11px;
      font-weight: 700;
      background: #e0f2fe;
      color: #0369a1;
    }
    .role-pill.admin-pill { background: #ede9fe; color: #6d28d9; }
    .status-pill {
      display: inline-block;
      padding: 3px 10px;
      border-radius: 999px;
      font-size: 11px;
      font-weight: 700;
      background: #fee2e2;
      color: #b91c1c;
    }
    .status-pill.active-pill { background: #dcfce7; color: #15803d; }
    .wh-cell { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
    .wh-pill {
      display: inline-block;
      padding: 3px 10px;
      border-radius: 999px;
      font-size: 11.5px;
      font-weight: 600;
      background: #ecfdf5;
      color: #15803d;
    }
    .wh-pill.admin-wh { background: #f1f5f9; color: #334155; }
    .wh-pill.view-only-pill { background: #fef3c7; color: #92400e; }
    .view-count-pill {
      display: inline-block;
      padding: 2px 8px;
      border-radius: 999px;
      font-size: 10.5px;
      font-weight: 700;
      background: #fef3c7;
      color: #b45309;
    }
    .permissions-section { margin-top: 22px; }
    .section-header-row { margin-bottom: 14px; }
    .section-title { margin: 0; font-size: 18px; font-weight: 700; color: var(--primary-navy); }
    .section-subtitle { margin: 4px 0 0; font-size: 13px; color: var(--text-secondary); }
    .permission-grant-bar {
      display: flex;
      flex-wrap: wrap;
      gap: 12px;
      align-items: flex-start;
      margin-bottom: 16px;
    }
    .perm-select { flex: 1 1 260px; min-width: 240px; }
    .grant-btn { height: 48px; padding: 0 18px; }
    .perm-table { width: 100%; border-collapse: collapse; font-size: 13px; }
    .perm-table th {
      text-align: left;
      padding: 10px 12px;
      border-bottom: 2px solid var(--border-subtle);
      color: var(--text-secondary);
      font-weight: 700;
      font-size: 12px;
      text-transform: uppercase;
    }
    .perm-table td {
      padding: 10px 12px;
      border-bottom: 1px solid var(--border-subtle);
      color: var(--text-primary);
    }
    .perm-table .actions-col { text-align: right; }
    .muted-user { color: var(--text-secondary); }
    .compact-empty { padding: 24px 16px; }
  `]
})
export class UsersComponent implements OnInit {
  private readonly userService = inject(UserService);
  private readonly warehouseService = inject(WarehouseService);
  private readonly authService = inject(AuthService);
  private readonly notification = inject(NotificationService);
  private readonly dialog = inject(MatDialog);

  readonly displayedColumns = ['userId', 'fullName', 'email', 'username', 'role', 'assignedWarehouse', 'active', 'createdAt', 'actions'];
  readonly dataSource = new MatTableDataSource<User>([]);
  readonly allUsers = signal<User[]>([]);
  readonly allWarehouses = signal<Warehouse[]>([]);
  readonly permissions = signal<WarehouseViewPermission[]>([]);
  readonly loading = signal(true);
  readonly granting = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly permissionError = signal<string | null>(null);
  readonly selectedStorekeeperId = signal<number | null>(null);
  readonly selectedGrantWarehouseId = signal<number | null>(null);

  readonly storekeepers = computed(() =>
    this.allUsers().filter(u => u.role === 'STOREKEEPER')
  );

  readonly grantableWarehouses = computed(() => {
    const userId = this.selectedStorekeeperId();
    if (!userId) return [];
    const sk = this.storekeepers().find(u => u.userId === userId);
    const alreadyGranted = new Set(
      this.permissions().filter(p => p.userId === userId).map(p => p.warehouseId)
    );
    return this.allWarehouses().filter(w =>
      w.warehouseId !== sk?.assignedWarehouseId && !alreadyGranted.has(w.warehouseId!)
    );
  });

  searchTerm = '';
  roleFilter: UserRole | '' = '';
  statusFilter: boolean | null = null;

  @ViewChild(MatPaginator) set paginator(p: MatPaginator) { if (p) this.dataSource.paginator = p; }
  @ViewChild(MatSort) set sort(s: MatSort) { if (s) this.dataSource.sort = s; }

  ngOnInit(): void {
    this.loadUsers();
    this.loadWarehouses();
    this.loadPermissions();
  }

  isSelf(user: User): boolean {
    return this.authService.currentUser()?.userId === user.userId;
  }

  loadUsers(): void {
    this.errorMessage.set(null);
    this.userService.getAll(this.searchTerm, this.roleFilter, this.statusFilter).subscribe({
      next: rows => {
        this.dataSource.data = rows;
        if (!this.searchTerm && !this.roleFilter && this.statusFilter === null) {
          this.allUsers.set(rows);
        }
        this.loading.set(false);
      },
      error: err => {
        this.errorMessage.set(extractApiErrorMessage(err));
        this.loading.set(false);
      }
    });
    if (this.searchTerm || this.roleFilter || this.statusFilter !== null) {
      this.userService.getAll().subscribe({
        next: all => this.allUsers.set(all),
        error: () => {}
      });
    }
  }

  loadWarehouses(): void {
    this.warehouseService.getAll().subscribe({
      next: list => this.allWarehouses.set(list),
      error: () => this.allWarehouses.set([])
    });
  }

  loadPermissions(): void {
    this.permissionError.set(null);
    this.userService.getWarehousePermissions().subscribe({
      next: list => this.permissions.set(list),
      error: err => this.permissionError.set(extractApiErrorMessage(err))
    });
  }

  onSelectStorekeeper(userId: number): void {
    this.selectedStorekeeperId.set(userId);
    this.selectedGrantWarehouseId.set(null);
  }

  grantPermission(): void {
    const userId = this.selectedStorekeeperId();
    const warehouseId = this.selectedGrantWarehouseId();
    if (!userId || !warehouseId) return;

    this.granting.set(true);
    this.permissionError.set(null);
    this.userService.grantWarehousePermission({ userId, warehouseId }).subscribe({
      next: granted => {
        this.notification.success(`Granted view-only access to ${granted.warehouseName} for ${granted.userFullName}.`);
        this.selectedGrantWarehouseId.set(null);
        this.granting.set(false);
        this.loadPermissions();
        this.loadUsers();
      },
      error: err => {
        const msg = extractApiErrorMessage(err);
        this.permissionError.set(msg);
        this.notification.error(msg);
        this.granting.set(false);
      }
    });
  }

  revokePermission(perm: WarehouseViewPermission): void {
    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '420px',
      data: {
        title: 'Revoke Warehouse Viewing Permission',
        message: `Revoke ${perm.userFullName}'s read-only permission to view "${perm.warehouseName}"?`,
        confirmLabel: 'Revoke',
        confirmColor: 'warn'
      }
    });
    ref.afterClosed().subscribe(confirmed => {
      if (!confirmed) return;
      this.userService.revokeWarehousePermission(perm.permissionId).subscribe({
        next: () => {
          this.notification.success(`Revoked viewing permission for ${perm.warehouseName}.`);
          this.loadPermissions();
          this.loadUsers();
        },
        error: err => this.notification.error(extractApiErrorMessage(err))
      });
    });
  }

  openUserDialog(user?: User): void {
    const ref = this.dialog.open(UserDialogComponent, {
      width: '540px',
      data: user ?? null
    });
    ref.afterClosed().subscribe(saved => {
      if (saved) {
        this.loadUsers();
        this.loadPermissions();
      }
    });
  }

  openResetPassword(user: User): void {
    this.dialog.open(ResetPasswordDialogComponent, {
      width: '430px',
      data: user
    });
  }

  toggleStatus(user: User): void {
    const nextActive = !user.active;
    const actionLabel = nextActive ? 'Activate' : 'Deactivate';
    const ref = this.dialog.open(ConfirmDialogComponent, {
      width: '410px',
      data: {
        title: `${actionLabel} User Account`,
        message: `Are you sure you want to ${actionLabel.toLowerCase()} "${user.fullName}" (${user.username})?`,
        confirmLabel: actionLabel,
        confirmColor: nextActive ? 'primary' : 'warn'
      }
    });
    ref.afterClosed().subscribe(confirmed => {
      if (!confirmed) return;
      this.userService.updateStatus(user.userId, nextActive).subscribe({
        next: () => {
          this.notification.success(`User ${user.username} ${nextActive ? 'activated' : 'deactivated'}.`);
          this.loadUsers();
        },
        error: err => this.notification.error(extractApiErrorMessage(err))
      });
    });
  }
}

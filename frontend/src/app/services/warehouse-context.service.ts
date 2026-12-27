import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { AuthService } from './auth.service';
import { WarehouseService } from './warehouse.service';
import { WarehouseAccessContext, WarehouseAccessDto } from '../models/warehouse.models';

@Injectable({ providedIn: 'root' })
export class WarehouseContextService {
  private readonly authService = inject(AuthService);
  private readonly warehouseService = inject(WarehouseService);

  private readonly _context = signal<WarehouseAccessContext | null>(null);
  private readonly _selectedWarehouseId = signal<number | null>(null);
  private loadedUserId: number | null = null;

  readonly context = this._context.asReadonly();
  readonly assignedWarehouse = computed<WarehouseAccessDto | null>(() => this._context()?.assignedWarehouse ?? null);
  readonly viewOnlyWarehouses = computed<WarehouseAccessDto[]>(() => this._context()?.viewOnlyWarehouses ?? []);
  readonly accessibleWarehouses = computed<WarehouseAccessDto[]>(() => this._context()?.accessibleWarehouses ?? []);
  readonly selectedWarehouseId = this._selectedWarehouseId.asReadonly();

  readonly selectedWarehouse = computed<WarehouseAccessDto | null>(() => {
    const id = this._selectedWarehouseId();
    if (id === null) {
      return this.assignedWarehouse();
    }
    return this.accessibleWarehouses().find(w => w.warehouseId === id) ?? this.assignedWarehouse();
  });

  readonly isReadOnlyMode = computed<boolean>(() => {
    if (this.authService.isAdmin()) {
      return false;
    }
    const sel = this.selectedWarehouse();
    return sel !== null && sel.accessType === 'VIEW_ONLY';
  });

  constructor() {
    effect(() => {
      const user = this.authService.currentUser();
      if (!user) {
        this.loadedUserId = null;
        this._context.set(null);
        this._selectedWarehouseId.set(null);
        return;
      }
      if (this.loadedUserId !== user.userId) {
        this.loadedUserId = user.userId;
        this.refreshContext(true);
      }
    });
  }

  refreshContext(resetSelection = false): void {
    this.warehouseService.getMyAccess().subscribe({
      next: ctx => {
        this._context.set(ctx);
        if (ctx.role === 'STOREKEEPER') {
          const validIds = new Set(ctx.accessibleWarehouses.map(w => w.warehouseId));
          const current = this._selectedWarehouseId();
          if (resetSelection || current === null || !validIds.has(current)) {
            this._selectedWarehouseId.set(ctx.assignedWarehouse?.warehouseId ?? null);
          }
        } else if (resetSelection) {
          this._selectedWarehouseId.set(null);
        }
      },
      error: () => {
        this._context.set(null);
      }
    });
  }

  selectWarehouse(warehouseId: number | null): void {
    this._selectedWarehouseId.set(warehouseId);
  }
}

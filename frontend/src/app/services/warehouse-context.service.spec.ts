import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { WarehouseContextService } from './warehouse-context.service';
import { AuthService } from './auth.service';
import { WarehouseService } from './warehouse.service';
import { User, WarehouseAccessContext } from '../models/warehouse.models';

describe('WarehouseContextService', () => {
  it('auto-selects assigned warehouse for STOREKEEPER and tracks read-only mode', () => {
    const currentUser = signal<User | null>({
      userId: 2,
      fullName: 'Amit Kumar',
      username: 'amit',
      email: 'amit@warehouse.com',
      role: 'STOREKEEPER',
      assignedWarehouseId: 1,
      assignedWarehouseName: 'Bengaluru Warehouse',
      active: true,
      createdAt: '2026-12-27T00:00:00Z'
    });

    const authStub = {
      currentUser: currentUser.asReadonly(),
      isAdmin: () => currentUser()?.role === 'ADMIN',
      isStorekeeper: () => currentUser()?.role === 'STOREKEEPER'
    };

    const accessContext: WarehouseAccessContext = {
      role: 'STOREKEEPER',
      assignedWarehouse: {
        warehouseId: 1,
        warehouseName: 'Bengaluru Warehouse',
        location: 'Bengaluru',
        capacity: 5000,
        accessType: 'MANAGE'
      },
      viewOnlyWarehouses: [
        {
          warehouseId: 2,
          warehouseName: 'Delhi Warehouse',
          location: 'Delhi',
          capacity: 4000,
          accessType: 'VIEW_ONLY'
        }
      ],
      accessibleWarehouses: [
        {
          warehouseId: 1,
          warehouseName: 'Bengaluru Warehouse',
          location: 'Bengaluru',
          capacity: 5000,
          accessType: 'MANAGE'
        },
        {
          warehouseId: 2,
          warehouseName: 'Delhi Warehouse',
          location: 'Delhi',
          capacity: 4000,
          accessType: 'VIEW_ONLY'
        }
      ]
    };

    const warehouseServiceStub = {
      getMyAccess: () => of(accessContext)
    };

    TestBed.configureTestingModule({
      providers: [
        WarehouseContextService,
        { provide: AuthService, useValue: authStub },
        { provide: WarehouseService, useValue: warehouseServiceStub }
      ]
    });

    const service = TestBed.inject(WarehouseContextService);
    TestBed.flushEffects();

    expect(service.selectedWarehouseId()).toBe(1);
    expect(service.assignedWarehouse()?.warehouseName).toBe('Bengaluru Warehouse');
    expect(service.isReadOnlyMode()).toBeFalse();

    service.selectWarehouse(2);
    expect(service.selectedWarehouse()?.warehouseName).toBe('Delhi Warehouse');
    expect(service.isReadOnlyMode()).toBeTrue();

    currentUser.set(null);
    TestBed.flushEffects();
    expect(service.selectedWarehouseId()).toBeNull();
    expect(service.accessibleWarehouses().length).toBe(0);
  });
});

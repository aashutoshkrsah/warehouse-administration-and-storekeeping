import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  DashboardSummary,
  LowStockAlert,
  StockIssue,
  StockMovement,
  StockReceipt
} from '../models/warehouse.models';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/dashboard`;

  getSummary(warehouseId?: number | null): Observable<DashboardSummary> {
    let params = new HttpParams();
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<DashboardSummary>(`${this.baseUrl}/summary`, { params });
  }

  getRecentMovements(limit = 10, warehouseId?: number | null): Observable<StockMovement[]> {
    let params = new HttpParams().set('limit', limit);
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<StockMovement[]>(`${this.baseUrl}/recent-movements`, { params });
  }

  getLowStockAlerts(warehouseId?: number | null): Observable<LowStockAlert[]> {
    let params = new HttpParams();
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<LowStockAlert[]>(`${this.baseUrl}/low-stock`, { params });
  }

  getRecentReceipts(limit = 5, warehouseId?: number | null): Observable<StockReceipt[]> {
    let params = new HttpParams().set('limit', limit);
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<StockReceipt[]>(`${this.baseUrl}/recent-receipts`, { params });
  }

  getRecentIssues(limit = 5, warehouseId?: number | null): Observable<StockIssue[]> {
    let params = new HttpParams().set('limit', limit);
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<StockIssue[]>(`${this.baseUrl}/recent-issues`, { params });
  }
}

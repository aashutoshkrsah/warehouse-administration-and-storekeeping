import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { StockReceipt, StockReceiptRequest } from '../models/warehouse.models';

@Injectable({ providedIn: 'root' })
export class StockReceiptService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/stock-receipts`;

  getAll(warehouseId?: number | null): Observable<StockReceipt[]> {
    let params = new HttpParams();
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<StockReceipt[]>(this.baseUrl, { params });
  }

  getById(id: number): Observable<StockReceipt> {
    return this.http.get<StockReceipt>(`${this.baseUrl}/${id}`);
  }

  create(payload: StockReceiptRequest): Observable<StockReceipt> {
    return this.http.post<StockReceipt>(this.baseUrl, payload);
  }
}

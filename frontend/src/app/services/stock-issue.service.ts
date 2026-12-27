import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { StockIssue, StockIssueRequest } from '../models/warehouse.models';

@Injectable({ providedIn: 'root' })
export class StockIssueService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/stock-issues`;

  getAll(warehouseId?: number | null): Observable<StockIssue[]> {
    let params = new HttpParams();
    if (warehouseId) params = params.set('warehouseId', String(warehouseId));
    return this.http.get<StockIssue[]>(this.baseUrl, { params });
  }

  getById(id: number): Observable<StockIssue> {
    return this.http.get<StockIssue>(`${this.baseUrl}/${id}`);
  }

  create(payload: StockIssueRequest): Observable<StockIssue> {
    return this.http.post<StockIssue>(this.baseUrl, payload);
  }
}

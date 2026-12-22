import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DashboardStats } from '../entity/dashboard';
import { LOW_STOCK_THRESHOLD } from '../entity/product';
import { API_URL } from './api';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private http = inject(HttpClient);

  getStats(): Observable<DashboardStats> {
    const params = new HttpParams().set('lowStockThreshold', LOW_STOCK_THRESHOLD);
    return this.http.get<DashboardStats>(`${API_URL}/dashboard`, { params });
  }
}

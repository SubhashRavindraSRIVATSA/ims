import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, shareReplay } from 'rxjs';
import { Supermarket } from '../entity/supermarket';
import { API_URL } from './api';

@Injectable({ providedIn: 'root' })
export class SupermarketService {
  private http = inject(HttpClient);

  /** Reference data that rarely changes: fetched once and shared. */
  private list$?: Observable<Supermarket[]>;

  getSupermarkets(): Observable<Supermarket[]> {
    return (this.list$ ??= this.http
      .get<Supermarket[]>(`${API_URL}/supermarkets`)
      .pipe(shareReplay({ bufferSize: 1, refCount: false })));
  }
}

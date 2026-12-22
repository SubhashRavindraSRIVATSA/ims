import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, shareReplay, tap } from 'rxjs';
import { Category } from '../entity/category';
import { API_URL } from './api';

@Injectable({ providedIn: 'root' })
export class CategoryService {
  private http = inject(HttpClient);
  private baseURL = `${API_URL}/categories`;

  /** The category list is shared between pages and only re-fetched after a change. */
  private cache$?: Observable<Category[]>;

  getCategories(): Observable<Category[]> {
    return (this.cache$ ??= this.http.get<Category[]>(this.baseURL).pipe(shareReplay({ bufferSize: 1, refCount: false })));
  }

  createCategory(name: string, icon: string, parentId: number | null = null): Observable<Category> {
    return this.http.post<Category>(this.baseURL, { name, icon, parent: parentId ? { id: parentId } : null }).pipe(tap(() => this.invalidate()));
  }

  updateCategory(id: number, name: string, icon: string, parentId: number | null = null): Observable<Category> {
    return this.http.put<Category>(`${this.baseURL}/${id}`, { name, icon, parent: parentId ? { id: parentId } : null }).pipe(tap(() => this.invalidate()));
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseURL}/${id}`).pipe(tap(() => this.invalidate()));
  }

  invalidate() {
    this.cache$ = undefined;
  }
}

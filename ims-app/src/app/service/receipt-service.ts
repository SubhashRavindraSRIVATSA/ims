import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { UnitCode } from '../entity/unit';
import { API_URL } from './api';
import { CategoryService } from './category-service';

export interface DraftItem {
  name: string;
  quantity: number;
  unit: UnitCode;
  unitPrice: number;
  categoryName: string;
  parentCategoryName: string | null;
  newCategory: boolean;
  description: string | null;
}

export interface ReceiptDraft {
  supermarketName: string | null;
  supermarketId: number | null;
  items: DraftItem[];
  warnings: string[];
}

export interface ImportItem {
  name: string;
  quantity: number;
  unit: UnitCode;
  unitPrice: number;
  categoryName: string;
  parentCategoryName: string | null;
  description: string | null;
}

export interface ImportResult {
  created: number;
  updated: number;
  categoriesCreated: number;
  createdCategories: string[];
}

@Injectable({ providedIn: 'root' })
export class ReceiptService {
  private http = inject(HttpClient);
  private categories = inject(CategoryService);
  private baseURL = `${API_URL}/receipts`;

  /** Uploads a receipt (PDF or image); returns what was read, nothing is saved yet. */
  analyze(file: File): Observable<ReceiptDraft> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<ReceiptDraft>(`${this.baseURL}/analyze`, form);
  }

  importItems(supermarketId: number, items: ImportItem[]): Observable<ImportResult> {
    return this.http
      .post<ImportResult>(`${this.baseURL}/import`, { supermarketId, items })
      .pipe(tap(() => this.categories.invalidate()));
  }
}

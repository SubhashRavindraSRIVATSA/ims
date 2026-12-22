import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Product, ProductPayload } from '../entity/product';
import { API_URL } from './api';

@Injectable({ providedIn: 'root' })
export class ProductService {
  private http = inject(HttpClient);
  private baseURL = `${API_URL}/products`;

  getProductsList(): Observable<Product[]> {
    return this.http.get<Product[]>(this.baseURL);
  }

  getProductById(id: number): Observable<Product> {
    return this.http.get<Product>(`${this.baseURL}/${id}`);
  }

  /** Status 201 = a new product; 200 = an existing one (same name and supermarket) was topped up. */
  createProduct(product: ProductPayload): Observable<HttpResponse<Product>> {
    return this.http.post<Product>(this.baseURL, product, { observe: 'response' });
  }

  updateProduct(id: number, product: ProductPayload): Observable<Product> {
    return this.http.put<Product>(`${this.baseURL}/${id}`, product);
  }

  /** Deletes all of them or none; returns how many were removed. */
  deleteProducts(ids: number[]): Observable<number> {
    return this.http.post<number>(`${this.baseURL}/bulk-delete`, ids);
  }

  deleteProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseURL}/${id}`);
  }
}

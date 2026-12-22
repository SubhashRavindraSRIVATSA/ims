import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_URL } from './api';

export interface Recipe {
  name: string;
  cuisine: string;
  meal: string;
  minutes: number;
  adventurous: boolean;
  egg: boolean;
  have: string[];
  missing: string[];
  extrasInStock: string[];
  extrasNotInStock: string[];
  steps: string[];
}

export interface RecipeSuggestions {
  inStock: { ingredient: string; products: string[] }[];
  pantry: string[];
  recipes: Recipe[];
}

@Injectable({ providedIn: 'root' })
export class RecipeService {
  private http = inject(HttpClient);

  getSuggestions(): Observable<RecipeSuggestions> {
    return this.http.get<RecipeSuggestions>(`${API_URL}/recipes`);
  }
}

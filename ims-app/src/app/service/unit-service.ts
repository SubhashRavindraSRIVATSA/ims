import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { UnitOption } from '../entity/unit';
import { API_URL } from './api';

/** Loads the unit drop-down options once and offers display helpers. */
@Injectable({ providedIn: 'root' })
export class UnitService {
  private http = inject(HttpClient);

  readonly units = signal<UnitOption[]>([]);

  constructor() {
    this.http.get<UnitOption[]>(`${API_URL}/units`).subscribe({
      next: (u) => this.units.set(u),
      error: () => this.units.set([]),
    });
  }

  symbol(code: string | undefined | null): string {
    return this.units().find((u) => u.code === code)?.symbol ?? '';
  }

  label(code: string | undefined | null): string {
    return this.units().find((u) => u.code === code)?.label ?? '';
  }
}

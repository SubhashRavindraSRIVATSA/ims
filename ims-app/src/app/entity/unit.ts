/** Mirrors the backend `Units` enum; the list itself is loaded from GET /api/units. */
export type UnitCode = 'GRAMS' | 'KILOGRAMS' | 'LITRES' | 'MILLILITRES' | 'UNITS';

export interface UnitOption {
  code: UnitCode;
  label: string;
  symbol: string;
}

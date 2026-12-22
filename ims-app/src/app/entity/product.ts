import { Category } from './category';
import { Supermarket } from './supermarket';
import { UnitCode } from './unit';

export interface Product {
  id: number;
  name: string;
  description: string;
  /** Price per one unit. */
  price: number;
  /** Stock on hand, in `unit`. */
  quantity: number;
  unit: UnitCode;
  /** Icon key, optional (UI guesses from the name or falls back to the category icon). */
  icon?: string | null;
  category: Category;
  supermarket: Supermarket;
  updatedAt?: string;
}

/** Payload sent to the backend when creating/updating a product. */
export interface ProductPayload {
  name: string;
  description: string;
  price: number;
  quantity: number;
  unit: UnitCode;
  icon: string | null;
  category: { id: number };
  supermarket: { id: number };
}

export const LOW_STOCK_THRESHOLD = 10;

import { UnitCode } from './unit';

export interface CategorySummary {
  id: number;
  name: string;
  icon?: string | null;
  productCount: number;
  value: number;
}

export interface LowStockItem {
  id: number;
  name: string;
  icon?: string | null;
  categoryName: string;
  categoryIcon?: string | null;
  quantity: number;
  unit: UnitCode;
}

export interface DashboardStats {
  totalProducts: number;
  totalCategories: number;
  inventoryValue: number;
  lowStockThreshold: number;
  lowStockCount: number;
  outOfStockCount: number;
  categories: CategorySummary[];
  lowStockItems: LowStockItem[];
}

import { Routes } from '@angular/router';

// Each page is lazy-loaded so the first paint only downloads what it needs.
export const routes: Routes = [
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  { path: 'dashboard', loadComponent: () => import('./dashboard/dashboard').then((m) => m.Dashboard) },
  { path: 'products', loadComponent: () => import('./product/product-list/product-list').then((m) => m.ProductList) },
  { path: 'create-product', loadComponent: () => import('./product/product-creation/product-creation').then((m) => m.ProductCreation) },
  { path: 'product-update/:id', loadComponent: () => import('./product/product-creation/product-creation').then((m) => m.ProductCreation) },
  { path: 'product-details/:id', loadComponent: () => import('./product/product-details/product-details').then((m) => m.ProductDetails) },
  { path: 'import-receipt', loadComponent: () => import('./receipt/receipt-import').then((m) => m.ReceiptImport) },
  { path: 'categories', loadComponent: () => import('./category/category-list').then((m) => m.CategoryList) },
  { path: 'recipes', loadComponent: () => import('./recipes/recipes').then((m) => m.Recipes) },
  { path: '**', redirectTo: 'dashboard' },
];

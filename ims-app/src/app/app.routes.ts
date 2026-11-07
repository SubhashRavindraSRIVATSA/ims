import { RouterModule, Routes } from '@angular/router';
import { ProductList } from './product/product-list/product-list';
import { ProductCreation } from './product/product-creation/product-creation';
import { ProductUpdate } from './product/product-update/product-update';
import { ProductDetails } from './product/product-details/product-details';
import { NgModule } from '@angular/core';

export const routes: Routes = [
  {path: 'products', component: ProductList},
  {path: '', redirectTo: 'products', pathMatch: 'full'},
  {path: 'create-product', component: ProductCreation},
  {path: 'product-update/:id', component: ProductUpdate},
  {path: 'product-details/:id', component: ProductDetails},
  // {path: 'categories', component: CategoryListComponent},
  // {path: 'create-category', component: CategoryCreationComponent},
  // {path: 'category-update/:id', component: CategoryUpdateComponent}
];

@NgModule({
  imports: [RouterModule.forRoot(routes)],
  exports: [RouterModule]
})
export class AppRoutingModule {}

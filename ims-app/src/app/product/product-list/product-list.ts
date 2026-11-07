import { Component } from '@angular/core';
import { Product } from '../../entity/product';
import { ProductService } from '../../service/product-service';
import { Router } from '@angular/router';
import { NgFor } from '@angular/common';

@Component({
  selector: 'app-product-list',
  imports: [NgFor],
  templateUrl: './product-list.html',
  styleUrl: './product-list.css',
})
export class ProductList {
  searchText='';
  products!: Product[];
  constructor(
    private productService: ProductService,
    private router: Router
  ){}
  ngOnInit(): void {
    this.getProducts();
  }
  
  private getProducts() {
     this.productService.getProductsList().subscribe( data =>{
      this.products = data;
    })
  }

  productDetails(id: number){
    this.router.navigate(['product-details', id]);
  }

  updateProduct(id: number){
    this.router.navigate(['product-update', id]);
  }

  deleteProduct(id: number){
    this.productService.deleteProduct(id).subscribe( data => {
      console.log(data);
      this.getProducts();
    })
  }

  createProduct() {
    this.router.navigate(['create-product']);
  }
}

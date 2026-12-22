import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatDialog } from '@angular/material/dialog';
import { LOW_STOCK_THRESHOLD, Product } from '../../entity/product';
import { ProductService } from '../../service/product-service';
import { UnitService } from '../../service/unit-service';
import { CategoryIcon } from '../../shared/category-icon';
import { ProductIcon } from '../../shared/product-icon';
import { Notifier } from '../../shared/notifier';
import { ConfirmDialog } from '../../shared/confirm-dialog';

@Component({
  selector: 'app-product-details',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CategoryIcon, ProductIcon, CurrencyPipe, DatePipe, RouterLink, MatCardModule, MatButtonModule, MatIconModule],
  templateUrl: './product-details.html',
  styleUrl: './product-details.css',
})
export class ProductDetails implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private service = inject(ProductService);
  private dialog = inject(MatDialog);
  private notifier = inject(Notifier);
  readonly unitService = inject(UnitService);

  readonly lowStock = LOW_STOCK_THRESHOLD;
  product = signal<Product | null>(null);

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.service.getProductById(id).subscribe({
      next: (p) => this.product.set(p),
      error: (e) => {
        this.notifier.error(e, 'Product not found');
        this.router.navigate(['/products']);
      },
    });
  }

  delete() {
    const p = this.product();
    if (!p) return;
    this.dialog
      .open(ConfirmDialog, {
        data: { title: 'Delete product', message: `Delete "${p.name}"? This cannot be undone.`, confirmText: 'Delete' },
      })
      .afterClosed()
      .subscribe((ok) => {
        if (!ok) return;
        this.service.deleteProduct(p.id).subscribe({
          next: () => {
            this.notifier.success('Product deleted');
            this.router.navigate(['/products']);
          },
          error: (e) => this.notifier.error(e, 'Could not delete product'),
        });
      });
  }
}

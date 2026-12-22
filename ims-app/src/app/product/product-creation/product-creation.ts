import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Category, categoryLabel } from '../../entity/category';
import { ProductPayload } from '../../entity/product';
import { UnitCode } from '../../entity/unit';
import { UnitService } from '../../service/unit-service';
import { ProductService } from '../../service/product-service';
import { CategoryService } from '../../service/category-service';
import { SupermarketService } from '../../service/supermarket-service';
import { Supermarket } from '../../entity/supermarket';
import { ProductIcon } from '../../shared/product-icon';
import { PRODUCT_ICONS, resolveProductIcon } from '../../entity/product-icons';
import { Notifier } from '../../shared/notifier';
import { SearchableSelect, SelectOption, normalizeText } from '../../shared/searchable-select';

/** One form for both "create-product" and "product-update/:id". */
@Component({
  selector: 'app-product-creation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    ProductIcon, SearchableSelect, ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatButtonModule, MatIconModule,
  ],
  templateUrl: './product-creation.html',
  styleUrl: './product-creation.css',
})
export class ProductCreation implements OnInit {
  private fb = inject(FormBuilder);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private productService = inject(ProductService);
  private categoryService = inject(CategoryService);
  private notifier = inject(Notifier);

  categories = signal<Category[]>([]);
  supermarkets = signal<Supermarket[]>([]);
  private supermarketService = inject(SupermarketService);
  private productId = signal<number | null>(null);
  saving = signal(false);

  form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(150)]],
    description: [''],
    categoryId: [null as number | null, Validators.required],
    supermarketId: [null as number | null, Validators.required],
    price: [0, [Validators.required, Validators.min(0)]],
    unit: ['UNITS' as UnitCode, Validators.required],
    icon: [null as string | null],
    quantity: [0, [Validators.required, Validators.min(0)]],
  });

  readonly unitService = inject(UnitService);

  /** Whole numbers only for piece counts; decimals allowed for weights/volumes. */
  get quantityStep(): string {
    return this.form.controls.unit.value === 'UNITS' ? '1' : '0.001';
  }

  readonly icons = PRODUCT_ICONS;

  categoryOptions = computed<SelectOption[]>(() => this.categories().map((c) => ({ id: c.id, label: categoryLabel(c), icon: c.icon })));
  supermarketOptions = computed<SelectOption[]>(() => this.supermarkets().map((s) => ({ id: s.id, label: s.name })));

  iconSearch = signal('');
  filteredIcons = computed(() => {
    const q = normalizeText(this.iconSearch());
    return q ? this.icons.filter((i) => normalizeText(i.label + ' ' + i.key + ' ' + i.keywords.join(' ')).includes(q)) : this.icons;
  });


  get selectedCategory() {
    return this.categories().find((c) => c.id === this.form.controls.categoryId.value);
  }

  pickIcon(key: string | null) {
    this.form.controls.icon.setValue(key);
  }

  get unitSymbol(): string {
    return this.unitService.symbol(this.form.controls.unit.value);
  }

  get isEdit(): boolean {
    return this.productId() !== null;
  }

  ngOnInit(): void {
    this.categoryService.getCategories().subscribe({
      next: (c) => this.categories.set(c),
      error: (e) => this.notifier.error(e, 'Could not load categories'),
    });

    this.supermarketService.getSupermarkets().subscribe({
      next: (s) => this.supermarkets.set(s),
      error: (e) => this.notifier.error(e, 'Could not load supermarkets'),
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.productId.set(Number(id));
      this.productService.getProductById(Number(id)).subscribe({
        next: (p) =>
          this.form.patchValue({
            name: p.name,
            description: p.description ?? '',
            categoryId: p.category?.id ?? null,
            supermarketId: p.supermarket?.id ?? null,
            price: p.price,
            quantity: p.quantity,
            unit: p.unit,
            icon: p.icon ?? null,
          }),
        error: (e) => {
          this.notifier.error(e, 'Product not found');
          this.router.navigate(['/products']);
        },
      });
    }
  }

  save() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const payload: ProductPayload = {
      name: v.name.trim(),
      description: v.description.trim(),
      price: v.price,
      quantity: v.quantity,
      unit: v.unit,
      icon: v.icon,
      category: { id: v.categoryId! },
      supermarket: { id: v.supermarketId! },
    };

    this.saving.set(true);
    const request$: Observable<unknown> = this.isEdit
      ? this.productService.updateProduct(this.productId()!, payload)
      : this.productService.createProduct(payload);

    request$.subscribe({
      next: (res) => {
        const restocked = res instanceof HttpResponse && res.status === 200;
        this.notifier.success(this.isEdit ? 'Product updated' : restocked ? 'Already in stock: quantity topped up' : 'Product created');
        this.router.navigate(['/products']);
      },
      error: (e) => {
        this.saving.set(false);
        this.notifier.error(e, 'Could not save product');
      },
    });
  }
}

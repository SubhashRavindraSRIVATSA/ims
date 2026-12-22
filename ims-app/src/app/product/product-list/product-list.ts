import { AfterViewInit, ChangeDetectionStrategy, Component, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { Router } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatTableModule, MatTableDataSource } from '@angular/material/table';
import { MatSort, MatSortModule } from '@angular/material/sort';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatDialog } from '@angular/material/dialog';
import { LOW_STOCK_THRESHOLD, Product } from '../../entity/product';
import { Category, categoryLabel } from '../../entity/category';
import { ProductService } from '../../service/product-service';
import { CategoryService } from '../../service/category-service';
import { UnitService } from '../../service/unit-service';
import { Notifier } from '../../shared/notifier';
import { SearchableSelect, SelectOption, normalizeText } from '../../shared/searchable-select';
import { SupermarketService } from '../../service/supermarket-service';
import { Supermarket } from '../../entity/supermarket';
import { PdfExportService } from '../../service/pdf-export';
import { CategoryIcon } from '../../shared/category-icon';
import { ProductIcon } from '../../shared/product-icon';
import { ConfirmDialog } from '../../shared/confirm-dialog';
import { downloadCsv, productsToCsv } from '../../service/csv-export';

@Component({
  selector: 'app-product-list',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    CategoryIcon, ProductIcon, SearchableSelect,
    FormsModule, MatCheckboxModule, CurrencyPipe, DatePipe, MatTableModule, MatSortModule, MatPaginatorModule, MatButtonModule,
    MatIconModule, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule,
  ],
  templateUrl: './product-list.html',
  styleUrl: './product-list.css',
})
export class ProductList implements OnInit, AfterViewInit {
  private productService = inject(ProductService);
  private categoryService = inject(CategoryService);
  private router = inject(Router);
  private dialog = inject(MatDialog);
  private notifier = inject(Notifier);
  readonly unitService = inject(UnitService);
  private pdfExport = inject(PdfExportService);
  exporting = signal(false);

  @ViewChild(MatSort) sort!: MatSort;
  @ViewChild(MatPaginator) paginator!: MatPaginator;

  readonly lowStock = LOW_STOCK_THRESHOLD;
  displayedColumns = ['select', 'name', 'category', 'supermarket', 'price', 'quantity', 'updatedAt', 'actions'];
  dataSource = new MatTableDataSource<Product>([]);
  categories = signal<Category[]>([]);
  supermarkets = signal<Supermarket[]>([]);
  private supermarketService = inject(SupermarketService);
  categoryOptions = computed<SelectOption[]>(() => this.categories().map((c) => ({ id: c.id, label: categoryLabel(c), icon: c.icon })));
  supermarketOptions = computed<SelectOption[]>(() => this.supermarkets().map((s) => ({ id: s.id, label: s.name })));
  private searchTimer?: ReturnType<typeof setTimeout>;
  loading = signal(true);

  searchText = '';
  /** Ids of ticked products; kept while filtering and paging. */
  selected = signal<ReadonlySet<number>>(new Set());
  /** The products matching the current filters, on all pages. */
  private visible = signal<Product[]>([]);
  selectedCount = computed(() => this.selected().size);
  private visibleSelected = computed(() => this.visible().filter((p) => this.selected().has(p.id)).length);
  allSelected = computed(() => this.visible().length > 0 && this.visibleSelected() === this.visible().length);
  someSelected = computed(() => this.visibleSelected() > 0 && !this.allSelected());
  hiddenSelected = computed(() => this.selectedCount() - this.visibleSelected());
  deleting = signal(false);
  categoryFilter: number | null = null;
  supermarketFilter: number | null = null;
  stockOnly = false;

  ngOnInit(): void {
    this.dataSource.sortingDataAccessor = (p, col) =>
      col === 'category' ? p.category?.name?.toLowerCase() ?? '' : col === 'supermarket' ? p.supermarket?.name?.toLowerCase() ?? '' : (p as any)[col];
    this.dataSource.filterPredicate = (p) => {
      const text = normalizeText(this.searchText);
      const matchesText =
        !text || normalizeText(p.name).includes(text) || normalizeText(p.description ?? '').includes(text);
      const matchesCategory = this.categoryFilter === null || (p.category?.id === this.categoryFilter || p.category?.parent?.id === this.categoryFilter);
      const matchesSupermarket = this.supermarketFilter === null || p.supermarket?.id === this.supermarketFilter;
      const matchesStock = !this.stockOnly || p.quantity <= this.lowStock;
      return matchesText && matchesCategory && matchesSupermarket && matchesStock;
    };
    this.categoryService.getCategories().subscribe((c) => this.categories.set(c));
    this.supermarketService.getSupermarkets().subscribe((s) => this.supermarkets.set(s));
    this.getProducts();
  }

  ngAfterViewInit(): void {
    this.dataSource.sort = this.sort;
    this.dataSource.paginator = this.paginator;
  }

  private getProducts() {
    this.productService.getProductsList().subscribe({
      next: (data) => {
        this.dataSource.data = data;
        this.visible.set(this.dataSource.filteredData);
        const ids = new Set(data.map((p) => p.id));
        this.selected.update((s) => new Set([...s].filter((id) => ids.has(id))));
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.notifier.error(e, 'Could not load products');
      },
    });
  }

  /** Debounced so typing does not re-filter on every keystroke. */
  onSearchChange() {
    clearTimeout(this.searchTimer);
    this.searchTimer = setTimeout(() => this.applyFilters(), 200);
  }

  applyFilters() {
    // Re-trigger the predicate by assigning a new filter value.
    this.dataSource.filter = `${this.searchText}|${this.categoryFilter}|${this.supermarketFilter}|${this.stockOnly}`;
    this.visible.set(this.dataSource.filteredData);
    this.dataSource.paginator?.firstPage();
  }

  // ---- selection and bulk actions ---------------------------------------------------------------

  toggle(id: number) {
    this.selected.update((s) => {
      const next = new Set(s);
      if (!next.delete(id)) next.add(id);
      return next;
    });
  }

  /** The header box ticks or clears everything matching the filters, not only the current page. */
  toggleAll(checked: boolean) {
    this.selected.update((s) => {
      const next = new Set(s);
      for (const p of this.visible()) checked ? next.add(p.id) : next.delete(p.id);
      return next;
    });
  }

  clearSelection() {
    this.selected.set(new Set());
  }

  private selectedProducts(): Product[] {
    return this.dataSource.data.filter((p) => this.selected().has(p.id));
  }

  exportSelectedPdf() {
    return this.downloadPdf(this.selectedProducts(), `${this.selectedCount()} selected products`);
  }

  exportSelectedCsv() {
    const csv = productsToCsv(this.selectedProducts(), (code) => this.unitService.symbol(code));
    downloadCsv(`products-${new Date().toISOString().slice(0, 10)}.csv`, csv);
  }

  deleteSelected() {
    const products = this.selectedProducts();
    if (products.length === 0) return;
    const names = products.slice(0, 5).map((p) => p.name).join(', ') + (products.length > 5 ? ', ...' : '');
    const hidden = this.hiddenSelected() ? ` ${this.hiddenSelected()} of them are hidden by your filters.` : '';
    this.dialog
      .open(ConfirmDialog, {
        data: {
          title: `Delete ${products.length} product${products.length === 1 ? '' : 's'}`,
          message: `Delete ${names}?${hidden} This cannot be undone.`,
          confirmText: 'Delete',
        },
      })
      .afterClosed()
      .subscribe((ok) => {
        if (!ok) return;
        this.deleting.set(true);
        this.productService.deleteProducts(products.map((p) => p.id)).subscribe({
          next: (count) => {
            this.deleting.set(false);
            this.notifier.success(`${count} product${count === 1 ? '' : 's'} deleted`);
            this.clearSelection();
            this.getProducts();
          },
          error: (e) => {
            this.deleting.set(false);
            this.notifier.error(e, 'Could not delete the products');
          },
        });
      });
  }

  clearFilters() {
    this.searchText = '';
    this.categoryFilter = null;
    this.supermarketFilter = null;
    this.stockOnly = false;
    this.applyFilters();
  }

  get hasFilters(): boolean {
    return !!this.searchText || this.categoryFilter !== null || this.supermarketFilter !== null || this.stockOnly;
  }

  productDetails(id: number) {
    this.router.navigate(['product-details', id]);
  }

  updateProduct(id: number) {
    this.router.navigate(['product-update', id]);
  }

  /** Exports everything matching the current filters (not just the visible page). */
  async exportPdf() {
    const rows = this.dataSource.filteredData;
    if (rows.length === 0) {
      this.notifier.error(null, "Nothing to export - no products match the current filters");
      return;
    }
    const notes: string[] = [];
    if (this.searchText) notes.push(`search "${this.searchText}"`);
    if (this.categoryFilter !== null) notes.push(`category ${this.categories().find((c) => c.id === this.categoryFilter)?.name ?? ""}`);
    if (this.supermarketFilter !== null) notes.push(`supermarket ${this.supermarkets().find((s) => s.id === this.supermarketFilter)?.name ?? ""}`);
    if (this.stockOnly) notes.push("low stock only");

    await this.downloadPdf(rows, notes.join(", ") || undefined);
  }

  private async downloadPdf(rows: Product[], filterNote?: string) {
    this.exporting.set(true);
    try {
      await this.pdfExport.exportStock(rows, {
        unitSymbol: (code) => this.unitService.symbol(code),
        filterNote,
      });
      this.notifier.success("Stock report downloaded");
    } catch {
      this.notifier.error(null, "Could not generate the PDF");
    } finally {
      this.exporting.set(false);
    }
  }

  createProduct() {
    this.router.navigate(['create-product']);
  }

  deleteProduct(product: Product) {
    this.dialog
      .open(ConfirmDialog, {
        data: { title: 'Delete product', message: `Delete "${product.name}"? This cannot be undone.`, confirmText: 'Delete' },
      })
      .afterClosed()
      .subscribe((ok) => {
        if (!ok) return;
        this.productService.deleteProduct(product.id).subscribe({
          next: () => {
            this.notifier.success('Product deleted');
            this.getProducts();
          },
          error: (e) => this.notifier.error(e, 'Could not delete product'),
        });
      });
  }
}

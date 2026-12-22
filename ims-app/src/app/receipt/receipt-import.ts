import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Category } from '../entity/category';
import { Supermarket } from '../entity/supermarket';
import { UnitCode } from '../entity/unit';
import { CategoryService } from '../service/category-service';
import { ReceiptDraft, ReceiptService } from '../service/receipt-service';
import { SupermarketService } from '../service/supermarket-service';
import { UnitService } from '../service/unit-service';
import { Notifier } from '../shared/notifier';
import { SearchableSelect, SelectOption, normalizeText } from '../shared/searchable-select';

interface Row {
  include: boolean;
  name: string;
  quantity: number;
  unit: UnitCode;
  unitPrice: number;
  categoryName: string;
  parentCategoryName: string;
  description: string | null;
}

const ACCEPTED = 'application/pdf,image/jpeg,image/png,image/gif,image/bmp';
const MAX_IMAGE = 10 * 1024 * 1024;
const MAX_PDF = 20 * 1024 * 1024;

/** Upload a supermarket receipt, review what was read, then add the products (and any new categories). */
@Component({
  selector: 'app-receipt-import',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CurrencyPipe, FormsModule, MatButtonModule, MatCardModule, MatIconModule, MatProgressBarModule, SearchableSelect],
  templateUrl: './receipt-import.html',
  styleUrl: './receipt-import.css',
})
export class ReceiptImport {
  private receipts = inject(ReceiptService);
  private categoryService = inject(CategoryService);
  private supermarketService = inject(SupermarketService);
  private notifier = inject(Notifier);
  private router = inject(Router);
  units = inject(UnitService).units;

  readonly accept = ACCEPTED;
  dragging = signal(false);
  analyzing = signal(false);
  importing = signal(false);
  fileName = signal('');
  rows = signal<Row[]>([]);
  warnings = signal<string[]>([]);
  detectedShop = signal<string | null>(null);
  supermarketId = signal<number | null>(null);

  private categories = signal<Category[]>([]);
  private supermarkets = signal<Supermarket[]>([]);
  supermarketOptions = computed<SelectOption[]>(() => this.supermarkets().map((s) => ({ id: s.id, label: s.name })));
  categoryNames = computed(() => this.categories().map((c) => c.name).sort((a, b) => a.localeCompare(b)));
  topLevelNames = computed(() => this.categories().filter((c) => !c.parent).map((c) => c.name).sort((a, b) => a.localeCompare(b)));

  selectedCount = computed(() => this.rows().filter((r) => r.include).length);
  total = computed(() => this.rows().filter((r) => r.include).reduce((s, r) => s + r.quantity * r.unitPrice, 0));
  canImport = computed(
    () =>
      !this.importing() &&
      this.supermarketId() !== null &&
      this.selectedCount() > 0 &&
      this.rows().every((r) => !r.include || (r.name.trim() && r.categoryName.trim() && r.quantity >= 0 && r.unitPrice >= 0)),
  );

  constructor() {
    this.categoryService.getCategories().subscribe((c) => this.categories.set(c));
    this.supermarketService.getSupermarkets().subscribe((s) => this.supermarkets.set(s));
  }

  // ---- file selection -------------------------------------------------------------------------

  onPick(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (file) this.analyze(file);
  }

  onDrop(event: DragEvent) {
    event.preventDefault();
    this.dragging.set(false);
    const file = event.dataTransfer?.files?.[0];
    if (file) this.analyze(file);
  }

  onDragOver(event: DragEvent) {
    event.preventDefault();
    this.dragging.set(true);
  }

  private analyze(file: File) {
    const pdf = file.type === 'application/pdf';
    if (!pdf && !file.type.startsWith('image/')) {
      this.notifier.error(null, 'Please choose a PDF or an image (JPEG, PNG, GIF, BMP).');
      return;
    }
    if (file.size > (pdf ? MAX_PDF : MAX_IMAGE)) {
      this.notifier.error(null, `File is too large (max ${pdf ? 20 : 10} MB for ${pdf ? 'PDFs' : 'images'}).`);
      return;
    }
    this.fileName.set(file.name);
    this.analyzing.set(true);
    this.rows.set([]);
    this.receipts.analyze(file).subscribe({
      next: (d) => {
        this.apply(d);
        this.analyzing.set(false);
      },
      error: (e) => {
        this.analyzing.set(false);
        this.fileName.set('');
        this.notifier.error(e, 'Could not read this receipt');
      },
    });
  }

  private apply(d: ReceiptDraft) {
    this.detectedShop.set(d.supermarketName);
    this.supermarketId.set(d.supermarketId);
    this.warnings.set(d.warnings ?? []);
    this.rows.set(
      d.items.map((i) => ({
        include: true,
        name: i.name,
        quantity: i.quantity,
        unit: i.unit,
        unitPrice: i.unitPrice,
        categoryName: i.categoryName,
        parentCategoryName: i.parentCategoryName ?? '',
        description: i.description,
      })),
    );
  }

  // ---- editing --------------------------------------------------------------------------------

  update(index: number, patch: Partial<Row>) {
    this.rows.update((rows) => rows.map((r, i) => (i === index ? { ...r, ...patch } : r)));
  }

  num(event: Event): number {
    const v = parseFloat(String((event.target as HTMLInputElement).value).replace(',', '.'));
    return Number.isFinite(v) ? v : 0;
  }

  text(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  remove(index: number) {
    this.rows.update((rows) => rows.filter((_, i) => i !== index));
  }

  toggleAll(checked: boolean) {
    this.rows.update((rows) => rows.map((r) => ({ ...r, include: checked })));
  }

  /** A category is "new" when no existing category has that name (accents and case ignored). */
  isNew(r: Row): boolean {
    const key = normalizeText(r.categoryName);
    return !!key && !this.categories().some((c) => normalizeText(c.name) === key);
  }

  /** The parent is only editable for new categories; an existing one keeps the parent it already has. */
  existingParent(r: Row): string | null {
    const key = normalizeText(r.categoryName);
    const hit = this.categories().find((c) => normalizeText(c.name) === key);
    return hit ? (hit.parent?.name ?? null) : null;
  }

  reset() {
    this.rows.set([]);
    this.fileName.set('');
    this.warnings.set([]);
    this.detectedShop.set(null);
    this.supermarketId.set(null);
  }

  // ---- import ---------------------------------------------------------------------------------

  import() {
    const shop = this.supermarketId();
    if (shop === null || !this.canImport()) return;
    const items = this.rows()
      .filter((r) => r.include)
      .map((r) => ({
        name: r.name.trim(),
        quantity: r.quantity,
        unit: r.unit,
        unitPrice: r.unitPrice,
        categoryName: r.categoryName.trim(),
        parentCategoryName: this.isNew(r) ? r.parentCategoryName.trim() || null : this.existingParent(r),
        description: r.description,
      }));
    this.importing.set(true);
    this.receipts.importItems(shop, items).subscribe({
      next: (res) => {
        const parts = [`${res.created} added`];
        if (res.updated) parts.push(`${res.updated} restocked`);
        if (res.categoriesCreated) parts.push(`${res.categoriesCreated} new categor${res.categoriesCreated === 1 ? 'y' : 'ies'}`);
        this.notifier.success(`Receipt imported: ${parts.join(', ')}`);
        this.router.navigate(['/products']);
      },
      error: (e) => {
        this.importing.set(false);
        this.notifier.error(e, 'Could not import the receipt');
      },
    });
  }
}

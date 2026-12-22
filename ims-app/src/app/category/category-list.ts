import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatTableModule } from '@angular/material/table';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { Category } from '../entity/category';
import { CATEGORY_ICONS, resolveIcon } from '../entity/category-icons';
import { CategoryService } from '../service/category-service';
import { Notifier } from '../shared/notifier';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { CategoryIcon } from '../shared/category-icon';
import { normalizeText } from '../shared/searchable-select';

interface CategoryForm {
  name: string;
  icon: string;
  parentId: number | null;
}

/** Add / edit dialog with an icon picker. Closes with {name, icon}, or undefined if cancelled. */
@Component({
  selector: 'app-category-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule, MatIconModule, CategoryIcon],
  template: `
    <h2 mat-dialog-title>{{ data ? 'Edit category' : 'Add category' }}</h2>
    <mat-dialog-content>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Category name</mat-label>
        <input matInput [formControl]="name" (keydown.enter)="save()" cdkFocusInitial>
        @if (name.hasError('required')) { <mat-error>Name is required</mat-error> }
        @if (name.hasError('maxlength')) { <mat-error>Max 100 characters</mat-error> }
      </mat-form-field>

      <mat-form-field appearance="outline" class="full">
        <mat-label>Parent category (optional)</mat-label>
        <mat-select [formControl]="parent">
          <mat-option [value]="null">None (top-level category)</mat-option>
          @for (p of parentOptions(); track p.id) {
            <mat-option [value]="p.id">{{ p.name }}</mat-option>
          }
        </mat-select>
        @if (hasChildren()) { <mat-hint>This category has sub-categories, so it stays top-level.</mat-hint> }
      </mat-form-field>

      <div class="pick-label">Icon</div>
      <mat-form-field appearance="outline" class="full" subscriptSizing="dynamic">
        <mat-label>Search icons</mat-label>
        <mat-icon matPrefix>search</mat-icon>
        <input matInput [value]="iconSearch()" (input)="iconSearch.set($any($event.target).value)" placeholder="e.g. milk, fruit">
      </mat-form-field>
      <div class="grid">
        @for (i of filteredIcons(); track i.key) {
          <button type="button" class="opt" [class.sel]="selected() === i.key" [title]="i.label" (click)="choose(i.key)">
            <app-category-icon [icon]="i.key" [size]="40" />
            <span>{{ i.label }}</span>
          </button>
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button (click)="save()">Save</button>
    </mat-dialog-actions>
  `,
  styles: `
    .full { width: 100%; min-width: 340px; }
    .pick-label { font-size: 13px; font-weight: 600; color: var(--ims-muted); margin: 4px 0 8px; }
    .grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(92px, 1fr)); gap: 8px; margin-top: 10px; }
    .opt {
      display: flex; flex-direction: column; align-items: center; gap: 6px;
      padding: 10px 4px; border: 1.5px solid var(--ims-border); border-radius: 12px;
      background: #fff; cursor: pointer; font: inherit; font-size: 11.5px; color: var(--ims-text);
    }
    .opt:hover { border-color: var(--ims-brand); }
    .opt.sel { border-color: var(--ims-brand); background: var(--ims-brand-soft); font-weight: 600; }
  `,
})
export class CategoryDialog {
  data = inject<Category | null>(MAT_DIALOG_DATA);
  private ref = inject(MatDialogRef<CategoryDialog>);
  private service = inject(CategoryService);
  private all = signal<Category[]>([]);
  /** Top-level categories this one may sit under (never itself). */
  parentOptions = computed(() => this.all().filter((c) => !c.parent && c.id !== this.data?.id));
  hasChildren = computed(() => !!this.data && this.all().some((c) => c.parent?.id === this.data!.id));
  parent = new FormControl<number | null>(this.data?.parent?.id ?? null);

  icons = CATEGORY_ICONS;
  iconSearch = signal("");
  filteredIcons = computed(() => {
    const q = normalizeText(this.iconSearch());
    return q ? this.icons.filter((i) => normalizeText(i.label + " " + i.key + " " + i.keywords.join(" ")).includes(q)) : this.icons;
  });
  name = new FormControl(this.data?.name ?? '', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(100)],
  });

  private nameValue = signal(this.name.value);
  private chosen = signal<string | null>(this.data?.icon ?? null);
  /** The picked icon, or a guess from the name until the user picks one. */
  selected = computed(() => resolveIcon(this.chosen(), this.nameValue()));

  constructor() {
    this.name.valueChanges.subscribe((v) => this.nameValue.set(v));
    this.service.getCategories().subscribe((c) => {
      this.all.set(c);
      if (this.hasChildren()) this.parent.disable();
    });
  }

  choose(key: string) {
    this.chosen.set(key);
  }

  save() {
    if (this.name.invalid || !this.name.value.trim()) {
      this.name.markAsTouched();
      return;
    }
    this.ref.close({ name: this.name.value.trim(), icon: this.selected(), parentId: this.parent.value } satisfies CategoryForm);
  }
}

@Component({
  selector: 'app-category-list',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MatTableModule, MatButtonModule, MatIconModule, MatCardModule, CategoryIcon],
  templateUrl: './category-list.html',
  styleUrl: './category-list.css',
})
export class CategoryList implements OnInit {
  private service = inject(CategoryService);
  private dialog = inject(MatDialog);
  private notifier = inject(Notifier);

  displayedColumns = ['name', 'actions'];
  categories = signal<Category[]>([]);
  loading = signal(true);

  ngOnInit(): void {
    this.load();
  }

  private load() {
    this.service.getCategories().subscribe({
      next: (c) => {
        this.categories.set(this.inTreeOrder(c));
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.notifier.error(e, 'Could not load categories');
      },
    });
  }

  /** Top-level categories A-Z, each followed by its sub-categories. */
  private inTreeOrder(list: Category[]): Category[] {
    const byName = (a: Category, b: Category) => a.name.localeCompare(b.name);
    const tops = list.filter((c) => !c.parent).sort(byName);
    const out: Category[] = [];
    for (const t of tops) {
      out.push(t, ...list.filter((c) => c.parent?.id === t.id).sort(byName));
    }
    // Defensive: anything whose parent is missing from the list.
    out.push(...list.filter((c) => c.parent && !tops.some((t) => t.id === c.parent!.id)).sort(byName));
    return out;
  }

  add() {
    this.dialog.open(CategoryDialog, { data: null }).afterClosed().subscribe((r?: CategoryForm) => {
      if (!r) return;
      this.service.createCategory(r.name, r.icon, r.parentId).subscribe({
        next: () => {
          this.notifier.success('Category added');
          this.load();
        },
        error: (e) => this.notifier.error(e, 'Could not add category'),
      });
    });
  }

  edit(category: Category) {
    this.dialog.open(CategoryDialog, { data: category }).afterClosed().subscribe((r?: CategoryForm) => {
      if (!r) return;
      this.service.updateCategory(category.id, r.name, r.icon, r.parentId).subscribe({
        next: () => {
          this.notifier.success('Category updated');
          this.load();
        },
        error: (e) => this.notifier.error(e, 'Could not update category'),
      });
    });
  }

  remove(category: Category) {
    this.dialog
      .open(ConfirmDialog, {
        data: { title: 'Delete category', message: `Delete "${category.name}"?`, confirmText: 'Delete' },
      })
      .afterClosed()
      .subscribe((ok) => {
        if (!ok) return;
        this.service.deleteCategory(category.id).subscribe({
          next: () => {
            this.notifier.success('Category deleted');
            this.load();
          },
          // Backend returns 409 with a clear message when the category still has products.
          error: (e) => this.notifier.error(e, 'Could not delete category'),
        });
      });
  }
}

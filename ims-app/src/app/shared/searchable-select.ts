import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { ControlValueAccessor, NgControl } from '@angular/forms';
import { ErrorStateMatcher } from '@angular/material/core';
import { MatAutocompleteModule, MatAutocompleteSelectedEvent } from '@angular/material/autocomplete';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { CategoryIcon } from './category-icon';

export interface SelectOption {
  id: number;
  label: string;
  /** Category icon key; only used when iconKind="category". */
  icon?: string | null;
}

/** Lower-cases and strips accents so "intermarche" finds "Intermarché". */
export function normalizeText(s: string): string {
  return s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
}

/**
 * A drop-down you can type into to filter the options.
 * Works with formControlName / ngModel; the value is the option id (or null).
 * With `allLabel` set, an extra first option (e.g. "All categories") clears the value.
 */
@Component({
  selector: 'app-searchable-select',
  imports: [MatAutocompleteModule, MatFormFieldModule, MatInputModule, MatIconModule, MatButtonModule, CategoryIcon],
  template: `
    <mat-form-field appearance="outline" class="full" [subscriptSizing]="hint() || errorText() ? 'fixed' : 'dynamic'">
      <mat-label>{{ label() }}</mat-label>
      <input
        matInput
        type="text"
        autocomplete="off"
        [matAutocomplete]="auto"
        [value]="text()"
        [required]="required()"
        [disabled]="disabled()"
        [placeholder]="placeholder()"
        [errorStateMatcher]="matcher"
        (input)="onType($any($event.target).value)"
        (blur)="onTouched()"
      />
      @if (value() !== null && !disabled()) {
        <button matSuffix mat-icon-button type="button" aria-label="Clear" (mousedown)="$event.preventDefault()" (click)="clear()">
          <mat-icon>close</mat-icon>
        </button>
      } @else {
        <mat-icon matSuffix class="arrow">arrow_drop_down</mat-icon>
      }
      @if (hint()) { <mat-hint>{{ hint() }}</mat-hint> }
      @if (errorText()) { <mat-error>{{ errorText() }}</mat-error> }
    </mat-form-field>

    <mat-autocomplete #auto="matAutocomplete" (optionSelected)="onSelected($event)" (closed)="onClosed()" autoActiveFirstOption>
      @if (allLabel() && showAll()) {
        <mat-option [value]="null"><span class="all">{{ allLabel() }}</span></mat-option>
      }
      @for (o of filtered(); track o.id) {
        <mat-option [value]="o.id">
          <span class="opt">
            @if (iconKind() === 'category') {
              <app-category-icon [icon]="o.icon" [name]="o.label" [size]="22" />
            }
            {{ o.label }}
          </span>
        </mat-option>
      }
      @if (filtered().length === 0) {
        <mat-option disabled>No matches for "{{ text() }}"</mat-option>
      }
    </mat-autocomplete>
  `,
  styles: `
    :host { display: block; }
    .full { width: 100%; }
    .opt { display: inline-flex; align-items: center; gap: 10px; }
    .all { color: var(--ims-muted); }
    .arrow { pointer-events: none; color: var(--ims-muted); }
  `,
})
export class SearchableSelect implements ControlValueAccessor {
  label = input('');
  options = input<SelectOption[]>([]);
  /** When set, adds a first option with this text that selects "nothing" (null). */
  allLabel = input<string | null>(null);
  iconKind = input<'category' | null>(null);
  required = input(false);
  placeholder = input('Type to search...');
  hint = input('');
  errorText = input('');

  private ngControl = inject(NgControl, { optional: true, self: true });

  value = signal<number | null>(null);
  text = signal('');
  disabled = signal(false);
  /** True once the user typed; until then the full list is shown. */
  private typing = signal(false);

  private onChange: (v: number | null) => void = () => {};
  onTouched: () => void = () => {};

  /** Show the red error state when the surrounding form control is invalid and touched. */
  readonly matcher: ErrorStateMatcher = {
    isErrorState: () => !!this.ngControl?.invalid && !!this.ngControl?.touched,
  };

  filtered = computed(() => {
    const opts = this.options();
    const q = normalizeText(this.text());
    return this.typing() && q ? opts.filter((o) => normalizeText(o.label).includes(q)) : opts;
  });

  /** The "All ..." entry hides while the user is searching, unless it matches. */
  showAll = computed(() => !this.typing() || !this.text().trim() || normalizeText(this.allLabel() ?? '').includes(normalizeText(this.text())));

  constructor() {
    if (this.ngControl) this.ngControl.valueAccessor = this;
    // Options often arrive after the value (async load): keep the displayed text in sync.
    effect(() => {
      const opts = this.options();
      if (!this.typing()) this.text.set(opts.find((o) => o.id === this.value())?.label ?? '');
    });
  }

  // ---- ControlValueAccessor ----
  writeValue(v: number | null): void {
    this.value.set(v ?? null);
    this.typing.set(false);
    this.text.set(this.options().find((o) => o.id === v)?.label ?? '');
  }
  registerOnChange(fn: (v: number | null) => void): void { this.onChange = fn; }
  registerOnTouched(fn: () => void): void { this.onTouched = fn; }
  setDisabledState(d: boolean): void { this.disabled.set(d); }

  // ---- UI events ----
  onType(text: string) {
    this.text.set(text);
    this.typing.set(true);
    if (this.value() !== null) this.commit(null); // editing invalidates the previous choice
  }

  onSelected(e: MatAutocompleteSelectedEvent) {
    const id = (e.option.value as number | null) ?? null;
    this.typing.set(false);
    this.text.set(this.options().find((o) => o.id === id)?.label ?? '');
    this.commit(id);
  }

  /** Panel closed: accept an exact typed match, otherwise restore the last valid selection. */
  onClosed() {
    if (this.typing()) {
      const q = normalizeText(this.text());
      const exact = this.options().find((o) => normalizeText(o.label) === q);
      if (exact) this.commit(exact.id);
    }
    this.typing.set(false);
    this.text.set(this.options().find((o) => o.id === this.value())?.label ?? '');
    this.onTouched();
  }

  clear() {
    this.typing.set(false);
    this.text.set('');
    this.commit(null);
  }

  private commit(id: number | null) {
    this.value.set(id);
    this.onChange(id);
  }
}

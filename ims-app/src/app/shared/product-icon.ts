import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { resolveIcon } from '../entity/category-icons';
import { resolveProductIcon } from '../entity/product-icons';

/**
 * Small rounded product icon. Uses the product's own icon (or a guess from its name);
 * falls back to the category icon when nothing matches.
 */
@Component({
  selector: 'app-product-icon',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<img [src]="src()" [width]="size()" [height]="size()" alt="" class="ico" decoding="async">`,
  styles: ':host { display: inline-flex; flex-shrink: 0; } .ico { display: block; border-radius: 28%; }',
})
export class ProductIcon {
  icon = input<string | null | undefined>(null);
  name = input<string | null | undefined>(null);
  categoryIcon = input<string | null | undefined>(null);
  categoryName = input<string | null | undefined>(null);
  size = input(36);

  src = computed(() => {
    const key = resolveProductIcon(this.icon(), this.name());
    return key
      ? `icons/products/${key}.svg`
      : `icons/categories/${resolveIcon(this.categoryIcon(), this.categoryName())}.svg`;
  });
}

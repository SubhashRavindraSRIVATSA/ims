import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { resolveIcon } from '../entity/category-icons';

/** Small rounded category icon (SVG from /icons/categories). */
@Component({
  selector: 'app-category-icon',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<img [src]="src()" [width]="size()" [height]="size()" alt="" class="ico" decoding="async">`,
  styles: ':host { display: inline-flex; flex-shrink: 0; } .ico { display: block; border-radius: 28%; }',
})
export class CategoryIcon {
  icon = input<string | null | undefined>(null);
  name = input<string | null | undefined>(null);
  size = input(28);

  src = computed(() => `icons/categories/${resolveIcon(this.icon(), this.name())}.svg`);
}

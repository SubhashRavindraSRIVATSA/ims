import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatChipsModule } from '@angular/material/chips';
import { MatIconModule } from '@angular/material/icon';
import { Recipe, RecipeService, RecipeSuggestions } from '../service/recipe-service';
import { Notifier } from '../shared/notifier';

/** A recipe is "almost there" when this few ingredients are missing. */
const ALMOST = 2;

/** Today's picks plus the full recipe list, matched against what is in stock. */
@Component({
  selector: 'app-recipes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MatButtonModule, MatCardModule, MatCheckboxModule, MatChipsModule, MatIconModule],
  templateUrl: './recipes.html',
  styleUrl: './recipes.css',
})
export class Recipes {
  private service = inject(RecipeService);
  private notifier = inject(Notifier);

  readonly cuisines = ['All', 'North Indian', 'South Indian', 'Indo-Italian', 'Indo-French', 'Fusion'];
  data = signal<RecipeSuggestions | null>(null);
  loading = signal(true);
  cuisine = signal('All');
  withEgg = signal(true);
  onlyCookable = signal(false);
  /** Moves "today's ideas" to other recipes; starts from the date so each day differs. */
  private turn = signal(Math.floor(Date.now() / 86_400_000));

  private matching = computed(() =>
    (this.data()?.recipes ?? []).filter(
      (r) => (this.cuisine() === 'All' || r.cuisine === this.cuisine()) && (this.withEgg() || !r.egg),
    ),
  );

  /** Up to three recipes within reach, from different cuisines, with at most one egg dish. */
  ideas = computed(() => {
    const reachable = this.matching().filter((r) => r.have.length > 0 && r.missing.length <= ALMOST);
    const ready = reachable.filter((r) => r.missing.length === 0);
    const almost = reachable.filter((r) => r.missing.length > 0);
    const rotate = (list: Recipe[]) => list.map((_, i) => list[(i + this.turn()) % list.length]);
    const ordered = [...rotate(ready), ...rotate(almost)];

    const picks: Recipe[] = [];
    for (const distinctCuisine of [true, false]) {
      for (const r of ordered) {
        if (picks.length === 3 || picks.includes(r)) continue;
        if (r.egg && picks.some((p) => p.egg)) continue;
        if (distinctCuisine && picks.some((p) => p.cuisine === r.cuisine)) continue;
        picks.push(r);
      }
    }
    return picks;
  });

  list = computed(() => this.matching().filter((r) => !this.onlyCookable() || r.missing.length === 0));

  constructor() {
    this.service.getSuggestions().subscribe({
      next: (d) => {
        this.data.set(d);
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.notifier.error(e, 'Could not load recipe ideas');
      },
    });
  }

  shuffle() {
    this.turn.update((t) => t + 1);
  }
}

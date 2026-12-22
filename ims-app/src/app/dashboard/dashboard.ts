import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { DashboardService } from '../service/dashboard-service';
import { DashboardStats } from '../entity/dashboard';
import { UnitService } from '../service/unit-service';
import { CategoryIcon } from '../shared/category-icon';
import { ProductIcon } from '../shared/product-icon';
import { Notifier } from '../shared/notifier';

@Component({
  selector: 'app-dashboard',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    CategoryIcon, ProductIcon, CurrencyPipe, RouterLink,
    MatCardModule, MatIconModule, MatButtonModule, MatProgressBarModule,
  ],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class Dashboard implements OnInit {
  private service = inject(DashboardService);
  private notifier = inject(Notifier);
  readonly unitService = inject(UnitService);

  stats = signal<DashboardStats | null>(null);
  loading = signal(true);

  ngOnInit(): void {
    this.service.getStats().subscribe({
      next: (s) => {
        this.stats.set(s);
        this.loading.set(false);
      },
      error: (e) => {
        this.loading.set(false);
        this.notifier.error(e, 'Could not load dashboard');
      },
    });
  }

  /** Share of total inventory value, used for the category bars. */
  share(value: number): number {
    const total = this.stats()?.inventoryValue ?? 0;
    return total > 0 ? (value / total) * 100 : 0;
  }
}

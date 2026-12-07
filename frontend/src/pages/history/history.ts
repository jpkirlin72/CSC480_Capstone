import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api, Movement } from '../../api/api';
import { managers } from '../../core/access';
import { PageRequest } from '../../core/page-request';
import { Session } from '../../core/session';
import { StockData } from '../../core/stock-data';
import { StockPosting } from '../../core/stock-posting';
import { MovementTable } from '../../shared/movement-table/movement-table';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-history',
  imports: [FormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule,
    MovementTable, PageFeedback],
  providers: [PageRequest, StockData],
  templateUrl: './history.html',
})
export class HistoryPage implements OnInit {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  protected readonly request = inject(PageRequest);
  protected readonly stock = inject(StockData);
  protected readonly posting = inject(StockPosting);
  protected readonly canCorrect = computed(() => {
    const user = this.session.user();
    return !!user && managers.includes(user.role);
  });
  protected readonly movements = signal<Movement[]>([]);
  protected readonly hasNext = signal(false);
  protected filters = { itemId: '', date: '', kind: '' };
  private appliedFilters = { ...this.filters };
  protected page = 0;

  ngOnInit() { void this.refresh(); }
  refresh() { return this.request.refresh(() => this.load(this.page)); }
  filter() {
    return this.request.run(async () => {
      const filters = { ...this.filters };
      await this.loadPage(0, filters);
      this.appliedFilters = filters;
    });
  }
  changePage(page: number) { return this.request.run(() => this.loadPage(page)); }

  startCorrection(original: Movement) {
    this.posting.correction = { ...this.posting.emptyEntry(), itemId: original.itemId, original };
  }

  saveCorrection() {
    return this.request.run(async () => {
      const form = this.posting.correction;
      if (!form) return;
      const { itemId, quantity, note } = form;
      const movement = await this.posting.movement({
        itemId, quantity, note, kind: 'ADJUSTMENT', itemVersion: this.stock.version(itemId),
        correctsId: form.original.id, wasteReason: null,
      }, this.stock.store()?.today);
      this.posting.correction = null;
      this.request.message.set(movement.itemName + ' correction recorded for review.');
      await this.load(this.page);
    });
  }

  private async load(page: number) { await Promise.all([this.stock.load(), this.loadPage(page)]); }

  private async loadPage(page: number, filters = this.appliedFilters) {
    const result = await this.api.history(filters, page);
    this.page = page;
    this.movements.set(result.entries);
    this.hasNext.set(result.hasNext);
  }
}

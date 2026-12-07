import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api, Movement } from '../../api/api';
import { PageRequest } from '../../core/page-request';
import { StockData } from '../../core/stock-data';
import { StockPosting } from '../../core/stock-posting';
import { MovementTable } from '../../shared/movement-table/movement-table';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-waste',
  imports: [FormsModule, MatButtonModule, MatCardModule, MatFormFieldModule,
    MatInputModule, MovementTable, PageFeedback],
  providers: [PageRequest, StockData],
  templateUrl: './waste.html',
})
export class WastePage implements OnInit {
  private readonly api = inject(Api);
  protected readonly request = inject(PageRequest);
  protected readonly stock = inject(StockData);
  protected readonly posting = inject(StockPosting);
  protected readonly movements = signal<Movement[]>([]);

  ngOnInit() { void this.refresh(); }
  refresh() { return this.request.refresh(() => this.load()); }

  save() {
    return this.request.run(async () => {
      const { itemId, quantity, note, category } = this.posting.waste;
      const movement = await this.posting.movement({
        itemId, quantity, note, kind: 'WASTE', itemVersion: this.stock.version(itemId),
        wasteReason: category, correctsId: null,
      }, this.stock.store()?.today);
      this.posting.waste = this.posting.emptyWaste();
      this.request.message.set(movement.itemName + ' waste recorded for review.');
      await this.load();
    });
  }

  private async load() {
    const [, page] = await Promise.all([
      this.stock.load(), this.api.history({ itemId: '', date: '', kind: 'WASTE' }, 0),
    ]);
    this.movements.set(page.entries);
  }
}

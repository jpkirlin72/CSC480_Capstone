import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api, Shipment } from '../../api/api';
import { PageRequest } from '../../core/page-request';
import { StockData } from '../../core/stock-data';
import { StockPosting } from '../../core/stock-posting';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-shipments',
  imports: [DatePipe, DecimalPipe, FormsModule, MatButtonModule, MatCardModule,
    MatExpansionModule, MatFormFieldModule, MatInputModule, PageFeedback],
  providers: [PageRequest, StockData],
  templateUrl: './shipments.html',
})
export class ShipmentsPage implements OnInit {
  private readonly api = inject(Api);
  protected readonly request = inject(PageRequest);
  protected readonly stock = inject(StockData);
  protected readonly posting = inject(StockPosting);
  protected readonly shipments = signal<Shipment[]>([]);
  protected readonly hasNext = signal(false);
  protected page = 0;

  ngOnInit() { void this.refresh(); }
  refresh() { return this.request.refresh(() => this.load(this.page)); }
  changePage(page: number) { return this.request.run(() => this.loadPage(page)); }

  addLine() { this.posting.shipment.lines.push({ itemId: '', quantity: null }); }
  removeLine(index: number) { this.posting.shipment.lines.splice(index, 1); }

  receive() {
    return this.request.run(async () => {
      const { reference, lines } = this.posting.shipment;
      const receipt = await this.posting.receive(reference, lines.map(line => ({
        ...line, itemVersion: this.stock.version(line.itemId),
      })), this.stock.store()?.today);
      this.posting.shipment = this.posting.emptyShipment();
      this.request.message.set('Received shipment ' + receipt.reference + '.');
      await this.load(0);
    });
  }

  private async load(page: number) { await Promise.all([this.stock.load(), this.loadPage(page)]); }

  private async loadPage(page: number) {
    const result = await this.api.shipments(page);
    this.page = page;
    this.shipments.set(result.entries);
    this.hasNext.set(result.hasNext);
  }
}

import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { RouterLink } from '@angular/router';
import { visibleDestinations } from '../../core/access';
import { PageRequest } from '../../core/page-request';
import { Session } from '../../core/session';
import { StockData } from '../../core/stock-data';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-home',
  imports: [DecimalPipe, MatButtonModule, MatCardModule, RouterLink, PageFeedback],
  providers: [PageRequest, StockData],
  templateUrl: './home.html',
})
export class HomePage implements OnInit {
  protected readonly session = inject(Session);
  protected readonly request = inject(PageRequest);
  protected readonly stock = inject(StockData);
  protected readonly lowStock = computed(() =>
    this.stock.activeItems().filter(item => item.quantity <= item.minimumQuantity));
  protected readonly links = computed(() => visibleDestinations(this.session.user()?.role));

  ngOnInit() { void this.refresh(); }
  refresh() { return this.request.refresh(() => this.stock.load()); }
}

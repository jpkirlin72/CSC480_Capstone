import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api, Recipe } from '../../api/api';
import { PageRequest } from '../../core/page-request';
import { StockData } from '../../core/stock-data';
import { StockPosting } from '../../core/stock-posting';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';
import { RecipeUsage } from '../../shared/recipe-usage/recipe-usage';

@Component({
  selector: 'deli-inventory',
  imports: [DecimalPipe, FormsModule, MatButtonModule, MatCardModule,
    MatFormFieldModule, MatInputModule, PageFeedback, RecipeUsage],
  providers: [PageRequest, StockData],
  templateUrl: './inventory.html',
})
export class InventoryPage implements OnInit {
  private readonly destroyRef = inject(DestroyRef);
  private readonly api = inject(Api);
  protected readonly recipes = signal<Recipe[]>([]);
  readonly request = inject(PageRequest);
  readonly stock = inject(StockData);
  readonly posting = inject(StockPosting);

  ngOnInit() {
    void this.refresh();
    const timer = setInterval(() => {
      if (!this.request.stale() && !this.request.error() && !document.hidden) {
        void this.request.run(() => this.stock.refreshItems(), false);
      }
    }, 15_000);
    this.destroyRef.onDestroy(() => clearInterval(timer));
  }

  refresh() {
    return this.request.refresh(async () => {
      const [, recipes] = await Promise.all([this.stock.load(), this.loadRecipes()]);
      this.recipes.set(recipes);
    });
  }

  private async loadRecipes() {
    try {
      return await this.api.recipes();
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 404) return [];
      throw error;
    }
  }

  save() {
    return this.request.run(async () => {
      const { itemId, quantity, note } = this.posting.usage;
      const movement = await this.posting.movement({
        itemId, quantity, note, kind: 'USAGE', itemVersion: this.stock.version(itemId),
        wasteReason: null, correctsId: null,
      }, this.stock.store()?.today);
      this.posting.usage = this.posting.emptyEntry();
      this.request.message.set(movement.itemName + ' movement recorded for review.');
      await this.stock.load();
    });
  }
}

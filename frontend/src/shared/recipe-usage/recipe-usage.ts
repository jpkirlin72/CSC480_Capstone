import { DecimalPipe } from '@angular/common';
import { Component, inject, input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Recipe } from '../../api/api';
import { PageRequest } from '../../core/page-request';
import { StockData } from '../../core/stock-data';
import { StockPosting } from '../../core/stock-posting';

@Component({
  selector: 'deli-recipe-usage',
  imports: [DecimalPipe, FormsModule, MatButtonModule, MatCardModule, MatCheckboxModule, MatFormFieldModule, MatInputModule],
  templateUrl: './recipe-usage.html',
})
export class RecipeUsage {
  readonly recipes = input.required<Recipe[]>();
  protected readonly request = inject(PageRequest);
  protected readonly stock = inject(StockData);
  protected readonly posting = inject(StockPosting);

  protected get selected() {
    return this.recipes().find(recipe => recipe.id === this.posting.recipeUse.recipeId);
  }

  protected get validServings() {
    const servings = this.posting.recipeUse.servings;
    return servings !== null && Number.isInteger(servings) && servings >= 1 && servings <= 100;
  }

  protected get included() {
    return this.selected?.ingredients.filter(line => !this.posting.recipeUse.omitted.includes(line.itemId)) ?? [];
  }

  protected choose(recipeId: string) {
    this.posting.recipeUse = { ...this.posting.recipeUse, recipeId, omitted: [] };
  }

  protected toggle(itemId: string, include: boolean) {
    const draft = this.posting.recipeUse;
    draft.omitted = include ? draft.omitted.filter(id => id !== itemId) : [...draft.omitted, itemId];
  }

  protected submit() {
    return this.request.run(async () => {
      const recipe = this.selected;
      const { servings } = this.posting.recipeUse;
      const ingredients = this.included;
      if (!recipe || servings === null || !this.validServings || !ingredients.length) return;
      const lines = ingredients.map(line => ({ itemId: line.itemId, itemVersion: this.stock.version(line.itemId) }));
      await this.posting.recordRecipe({ recipeId: recipe.id, servings, lines }, this.stock.store()?.today);
      this.posting.recipeUse = this.posting.emptyRecipeUse();
      this.request.message.set('Recorded ' + servings + ' × ' + recipe.name + ' for review.');
      await this.stock.load();
    });
  }
}

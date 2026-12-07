import { HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Api, Movement, MovementInput, RecipeUseInput, ShipmentLine, WasteReason } from '../api/api';

interface ItemQuantity { itemId: string; quantity: number | null; }
export interface StockEntry extends ItemQuantity { note: string; }
interface WasteEntry extends StockEntry { category: WasteReason; }
interface ShipmentDraft { reference: string; lines: ItemQuantity[]; }
interface RecipeDraft { recipeId: string; servings: number | null; omitted: string[]; }
export interface Correction extends StockEntry { original: Movement; }
type MovementDraft = Omit<MovementInput, 'businessDate'>;

@Injectable({ providedIn: 'root' })
export class StockPosting {
  private readonly api = inject(Api);
  private readonly requests = new Map<string, { signature: string; id: string; businessDate: string }>();
  usage = this.emptyEntry();
  recipeUse = this.emptyRecipeUse();
  waste: WasteEntry = this.emptyWaste();
  shipment = this.emptyShipment();
  correction: Correction | null = null;

  emptyRecipeUse(): RecipeDraft { return { recipeId: '', servings: 1, omitted: [] }; }
  emptyEntry(): StockEntry { return { itemId: '', quantity: null, note: '' }; }
  emptyWaste(): WasteEntry { return { ...this.emptyEntry(), category: 'SPOILAGE' }; }
  emptyShipment(): ShipmentDraft { return { reference: '', lines: [{ itemId: '', quantity: null }] }; }

  reset() {
    this.requests.clear();
    this.usage = this.emptyEntry();
    this.recipeUse = this.emptyRecipeUse();
    this.waste = this.emptyWaste();
    this.shipment = this.emptyShipment();
    this.correction = null;
  }

  movement(input: MovementDraft, today?: string) {
    return this.post(input.kind, input, today, (id, businessDate) => this.api.movement(id, { ...input, businessDate }));
  }

  recordRecipe(input: RecipeUseInput, today?: string) {
    return this.post('recipe-use', input, today, (id, businessDate) =>
      this.api.recordRecipe(id, businessDate, input));
  }

  receive(reference: string, lines: ShipmentLine[], today?: string) {
    return this.post('shipment', { reference, lines }, today, (id, date) => this.api.receive(id, date, reference, lines));
  }

  private async post<T>(
    operation: string, input: unknown, today: string | undefined, send: (id: string, date: string) => Promise<T>,
  ) {
    const signature = JSON.stringify(input, (key, value) => key === 'itemVersion' ? undefined : value);
    let draft = this.requests.get(operation);
    if (draft?.signature !== signature) {
      if (!today) throw new Error('Refresh the inventory to load the current business date.');
      draft = { signature, id: crypto.randomUUID(), businessDate: today };
      this.requests.set(operation, draft);
    }

    try {
      const result = await send(draft.id, draft.businessDate);
      if (this.requests.get(operation) === draft) this.requests.delete(operation);
      return result;
    } catch (error) {
      // Keep the ID and date when a lost response may have followed a commit.
      if (this.requests.get(operation) === draft &&
          error instanceof HttpErrorResponse && error.status >= 400 && error.status < 500) {
        this.requests.delete(operation);
      }
      throw error;
    }
  }
}

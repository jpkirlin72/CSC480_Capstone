import { computed, inject, Injectable, signal } from '@angular/core';
import { Api, Item, Store } from '../api/api';

@Injectable()
export class StockData {
  private readonly api = inject(Api);
  readonly items = signal<Item[]>([]);
  readonly store = signal<Store | null>(null);
  readonly activeItems = computed(() => this.items().filter(item => item.active));

  async load() {
    const [items, store] = await Promise.all([this.api.items(), this.api.store()]);
    this.items.set(items);
    this.store.set(store);
  }

  async refreshItems() { this.items.set(await this.api.items()); }

  version(id: string) {
    const item = this.items().find(entry => entry.id === id);
    if (!item) throw new Error('Select an item and refresh the inventory if necessary.');
    return item.version;
  }
}

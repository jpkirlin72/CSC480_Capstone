import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { describe, expect, it, vi } from 'vitest';
import { Api } from '../../api/api';
import { InventoryPage } from './inventory';

describe('Inventory submission', () => {
  it('keeps the original request ID and date after a lost response and a next-day refresh', async () => {
    const store = { today: '2026-11-29', zone: 'America/Denver' };
    const item = { id: 'turkey', name: 'Turkey', active: true, unit: 'lb', quantity: 100, minimumQuantity: 10, version: 1 };
    const movement = vi.fn()
      .mockRejectedValueOnce(new HttpErrorResponse({ status: 504 }))
      .mockResolvedValueOnce({ itemName: 'Turkey' });
    TestBed.configureTestingModule({
      providers: [provideRouter([]), {
        provide: Api, useValue: {
          csrf: vi.fn().mockResolvedValue(undefined),
          recipes: vi.fn().mockResolvedValue([]),
          store: vi.fn().mockResolvedValue({ ...store, today: '2026-11-30' }),
          items: vi.fn().mockResolvedValue([{ ...item, quantity: 90, version: 2 }]),
          movement,
        },
      }],
    });
    TestBed.overrideComponent(InventoryPage, { set: { template: '' } });
    const page = TestBed.createComponent(InventoryPage).componentInstance;
    page.stock.store.set(store);
    page.stock.items.set([item]);
    page.posting.usage = { itemId: 'turkey', quantity: 10, note: '' };

    await page.save();
    expect(page.request.stale()).toBe(true);
    expect(page.posting.usage.quantity).toBe(10);
    await page.refresh();
    expect(page.request.stale()).toBe(false);
    expect(page.stock.store()?.today).toBe('2026-11-30');
    await page.save();

    const [first, retry] = movement.mock.calls;
    expect(retry[0]).toBe(first[0]);
    expect(first[1]).toMatchObject({ businessDate: '2026-11-29', itemVersion: 1 });
    expect(retry[1]).toMatchObject({ businessDate: '2026-11-29', itemVersion: 2 });
    expect(page.posting.usage.quantity).toBeNull();
  });
});

import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { Api, Audit, Movement, MovementInput } from './api';

describe('Inventory API client', () => {
  let api: Api;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(Api);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends a movement with the supplied retry ID and displayed item version', async () => {
    const input: MovementInput = {
      itemId: 'turkey', businessDate: '2026-11-29', kind: 'WASTE', quantity: 5, itemVersion: 4,
      wasteReason: 'SPOILAGE', note: 'Expired', correctsId: null,
    };
    const result = api.movement('retry-id', input);
    const request = http.expectOne({ method: 'POST', url: '/api/stock-movements' });
    expect(request.request.body).toEqual({ requestId: 'retry-id', ...input });
    const recorded = { id: 'movement-id', delta: -5, status: 'PENDING_REVIEW' } as Movement;
    request.flush(recorded);
    expect(await result).toEqual(recorded);
  });

  it('submits the selected recipe ingredients as one request', async () => {
    const input = {
      recipeId: 'turkey-meal', servings: 2,
      lines: [{ itemId: 'turkey', itemVersion: 4 }, { itemId: 'water', itemVersion: 1 }],
    };
    const response = api.recordRecipe('batch-id', '2026-11-29', input);
    const request = http.expectOne({ method: 'POST', url: '/api/recipe-uses' });
    expect(request.request.body).toEqual({ requestId: 'batch-id', businessDate: '2026-11-29', ...input });
    const result = { id: 'batch-id', movements: [] };
    request.flush(result);
    expect(await response).toEqual(result);
  });

  it('finalizes the selected date with the captured review revision and submitted counts', async () => {
    const audit: Audit = {
      date: '2026-11-29', revision: 3, status: 'OPEN', reviewer: null,
      finalizedAt: null, rows: [], movements: [],
    };
    const counts = [{ itemId: 'turkey', actual: 85, note: '' }];
    const result = api.finalize(audit, counts);
    const request = http.expectOne({ method: 'POST', url: '/api/audits/2026-11-29/finalize' });
    expect(request.request.body).toEqual({ revision: 3, counts });
    request.flush({ ...audit, status: 'FINALIZED' });
    expect((await result).status).toBe('FINALIZED');
  });
});

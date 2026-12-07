import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export type Role = 'EMPLOYEE' | 'SHIFT_MANAGER' | 'GENERAL_MANAGER';
export type Kind = 'RECEIPT' | 'USAGE' | 'WASTE' | 'ADJUSTMENT';
export type WasteReason = 'DAMAGE' | 'SPOILAGE' | 'CONTAMINATION' | 'OTHER';

export interface User { username: string; role: Role; }
export interface Store { today: string; zone: string; }
export interface ItemInput { name: string; unit: string; minimumQuantity: number; active: boolean; version?: number; }
export interface Item extends ItemInput { id: string; quantity: number; version: number; }
export interface Movement {
  id: string; itemId: string; itemName: string; unit: string; kind: Kind; delta: number;
  reason: string; author: string; enteredAt: string; businessDate: string;
  status: 'PENDING_REVIEW' | 'REVIEWED'; shipmentId: string | null; correctsId: string | null;
}
export interface MovementInput {
  itemId: string; businessDate: string; kind: Kind; quantity: number | null; itemVersion: number;
  wasteReason: WasteReason | null; note: string; correctsId: string | null;
}
export interface RecipeIngredient { itemId: string; itemName: string; unit: string; perServing: number; }
export interface Recipe { id: string; name: string; ingredients: RecipeIngredient[]; }
export interface RecipeUseInput { recipeId: string; servings: number; lines: { itemId: string; itemVersion: number }[]; }
export interface RecipeUse { id: string; movements: Movement[]; }
export interface ShipmentLine { itemId: string; itemVersion: number; quantity: number | null; }
export interface Shipment { id: string; reference: string; author: string; receivedAt: string; lines: Movement[]; }
export interface Page<T> { entries: T[]; hasNext: boolean; }
export interface AuditRow {
  itemId: string; name: string; unit: string; opening: number; receipts: number;
  usage: number; waste: number; corrections: number; expected: number; actual: number | null; note: string | null;
}
export interface Audit {
  date: string; revision: number; status: 'OPEN' | 'FINALIZED'; reviewer: string | null;
  finalizedAt: string | null; rows: AuditRow[]; movements: Movement[];
}

@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);
  async login(username: string, password: string) {
    await this.get<void>('/csrf');
    const form = new HttpParams().set('username', username).set('password', password);
    await firstValueFrom(this.http.post<void>('/api/login', form));
    await this.get<void>('/csrf');
    return this.get<User>('/me');
  }
  logout() { return this.post<void>('/logout', null); }
  me() { return this.get<User>('/me'); }
  csrf() { return this.get<void>('/csrf'); }
  store() { return this.get<Store>('/store'); }
  items() { return this.get<Item[]>('/items'); }
  saveItem(id: string, input: ItemInput) {
    return id ? firstValueFrom(this.http.put<Item>('/api/items/' + id, input)) : this.post<Item>('/items', input);
  }
  recipes() { return this.get<Recipe[]>('/recipes'); }
  recordRecipe(requestId: string, businessDate: string, input: RecipeUseInput) {
    return this.post<RecipeUse>('/recipe-uses', { requestId, businessDate, ...input });
  }
  movement(requestId: string, input: MovementInput) {
    return this.post<Movement>('/stock-movements', { requestId, ...input });
  }
  history(filters: { itemId: string; date: string; kind: string }, page: number) {
    let params = new HttpParams().set('page', page);
    for (const [key, value] of Object.entries(filters)) if (value) params = params.set(key, value);
    return firstValueFrom(this.http.get<Page<Movement>>('/api/stock-movements', { params }));
  }
  shipments(page: number) { return this.get<Page<Shipment>>('/shipments?page=' + page); }
  receive(requestId: string, businessDate: string, reference: string, lines: ShipmentLine[]) {
    return this.post<Shipment>('/shipments', { requestId, businessDate, reference, lines });
  }
  audit(date: string) { return this.get<Audit>('/audits/' + date); }
  finalize(audit: Audit, counts: { itemId: string; actual: number; note: string }[]) {
    return this.post<Audit>('/audits/' + audit.date + '/finalize', { revision: audit.revision, counts });
  }
  users() { return this.get<User[]>('/users'); }
  addUser(input: User & { password: string }) { return this.post<User>('/users', input); }
  private get<T>(path: string) { return firstValueFrom(this.http.get<T>('/api' + path)); }
  private post<T>(path: string, body: unknown) { return firstValueFrom(this.http.post<T>('/api' + path, body)); }
}

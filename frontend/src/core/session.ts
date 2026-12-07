import { HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Api, User } from '../api/api';
import { StockPosting } from './stock-posting';

@Injectable({ providedIn: 'root' })
export class Session {
  private readonly api = inject(Api);
  private readonly posting = inject(StockPosting);
  private restoration?: Promise<User | null>;
  readonly user = signal<User | null>(null);
  readonly notice = signal('');

  restore() {
    this.restoration ??= this.readSession();
    return this.restoration;
  }

  async signIn(username: string, password: string) {
    const user = await this.api.login(username, password);
    this.notice.set('');
    this.user.set(user);
    this.restoration = Promise.resolve(user);
  }

  async signOut() {
    try {
      await this.api.logout();
    } catch (error) {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) throw error;
    }
    this.clear();
  }

  clear(notice = '') {
    this.user.set(null);
    this.notice.set(notice);
    this.restoration = Promise.resolve(null);
    this.posting.reset();
  }

  private async readSession() {
    try {
      const user = await this.api.me();
      await this.api.csrf();
      this.user.set(user);
      return user;
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 401) return null;
      this.restoration = undefined;
      throw error;
    }
  }
}

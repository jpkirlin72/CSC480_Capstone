import { HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Api } from '../api/api';
import { Session } from './session';

export function serviceUnavailable(error: unknown) {
  return error instanceof HttpErrorResponse && [0, 502, 503, 504].includes(error.status);
}

export function problemMessage(error: unknown) {
  if (error instanceof HttpErrorResponse) {
    const fields = error.error?.errors;
    if (Array.isArray(fields)) return fields.join('. ');
    return error.error?.detail || (
      serviceUnavailable(error) ? 'The service is unavailable. Try again when it reconnects.' :
        error.status === 403 ? 'You do not have access to that action.' : 'The request could not be completed.'
    );
  }
  return error instanceof Error ? error.message : 'The request could not be completed.';
}

@Injectable()
export class PageRequest {
  private readonly api = inject(Api);
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  readonly busy = signal(false);
  readonly stale = signal(false);
  readonly error = signal('');
  readonly message = signal('');

  refresh(load: () => Promise<void>) {
    return this.run(async () => {
      await this.api.csrf();
      await load();
      this.stale.set(false);
    });
  }

  async run(action: () => Promise<void>, clearNotices = true) {
    if (this.busy()) return;
    this.busy.set(true);
    if (clearNotices) {
      this.error.set('');
      this.message.set('');
    }
    const user = this.session.user();
    try {
      await action();
    } catch (error) {
      if (this.session.user() !== user) return;
      if (error instanceof HttpErrorResponse && error.status === 401) {
        this.session.clear('Your session ended. Sign in again.');
        await this.router.navigate(['/sign-in'], { queryParams: { returnUrl: this.router.url }, replaceUrl: true });
      } else {
        if (serviceUnavailable(error)) this.stale.set(true);
        this.error.set(problemMessage(error));
      }
    } finally {
      this.busy.set(false);
    }
  }
}

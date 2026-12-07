import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router } from '@angular/router';
import { problemMessage } from '../../core/page-request';
import { Session } from '../../core/session';

@Component({
  selector: 'deli-sign-in',
  imports: [FormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule],
  templateUrl: './sign-in.html',
})
export class SignInPage {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly session = inject(Session);
  protected readonly busy = signal(false);
  protected username = '';
  protected password = '';

  async signIn() {
    if (this.busy()) return;
    this.busy.set(true);
    this.session.notice.set('');
    try {
      await this.session.signIn(this.username, this.password);
      this.password = '';
      const target = this.route.snapshot.queryParamMap.get('returnUrl') ?? '/';
      await this.router.navigateByUrl(target.startsWith('/') && !target.startsWith('//') ? target : '/', { replaceUrl: true });
    } catch (error) {
      this.session.notice.set(error instanceof HttpErrorResponse && error.status === 401
        ? 'Check your username and password.' : problemMessage(error));
    } finally {
      this.busy.set(false);
    }
  }
}

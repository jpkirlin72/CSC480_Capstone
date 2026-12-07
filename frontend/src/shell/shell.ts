import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatListModule } from '@angular/material/list';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { roleNames, visibleDestinations } from '../core/access';
import { PageRequest } from '../core/page-request';
import { Session } from '../core/session';
import { PageFeedback } from '../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-shell',
  imports: [MatButtonModule, MatListModule, MatSidenavModule, MatToolbarModule,
    PageFeedback, RouterLink, RouterLinkActive, RouterOutlet],
  providers: [PageRequest],
  templateUrl: './shell.html',
})
export class Shell {
  private readonly router = inject(Router);
  protected readonly session = inject(Session);
  protected readonly request = inject(PageRequest);
  protected readonly compact = toSignal(inject(BreakpointObserver).observe('(max-width: 760px)')
    .pipe(map(state => state.matches)), { initialValue: false });
  protected readonly menuOpen = signal(false);
  protected readonly roleNames = roleNames;
  protected readonly links = computed(() => visibleDestinations(this.session.user()?.role));

  signOut() {
    return this.request.run(async () => {
      await this.session.signOut();
      await this.router.navigate(['/sign-in'], { replaceUrl: true });
    });
  }
}

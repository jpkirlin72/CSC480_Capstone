import { Component, input } from '@angular/core';
import { PageRequest } from '../../core/page-request';

@Component({
  selector: 'deli-page-feedback',
  template: `
    @if (request().stale()) { <p class="notice warning" role="status">Displayed data may be stale. Refresh to reconnect before saving.</p> }
    @if (request().error()) { <p class="notice error" role="alert">{{ request().error() }}</p> }
    @if (request().message()) { <p class="notice success" role="status">{{ request().message() }}</p> }
  `,
})
export class PageFeedback {
  readonly request = input.required<PageRequest>();
}

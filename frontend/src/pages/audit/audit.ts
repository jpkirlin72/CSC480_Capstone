import { DecimalPipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api, Audit, Store } from '../../api/api';
import { PageRequest } from '../../core/page-request';
import { MovementTable } from '../../shared/movement-table/movement-table';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-audit',
  imports: [DecimalPipe, FormsModule, MatButtonModule, MatFormFieldModule,
    MatInputModule, MovementTable, PageFeedback],
  providers: [PageRequest],
  templateUrl: './audit.html',
})
export class AuditPage implements OnInit {
  private readonly api = inject(Api);
  protected readonly request = inject(PageRequest);
  protected readonly store = signal<Store | null>(null);
  protected readonly audit = signal<Audit | null>(null);
  protected auditDate = '';
  protected counts: Record<string, { actual: number | null; note: string }> = {};

  ngOnInit() { void this.refresh(); }
  refresh() { return this.request.refresh(() => this.load()); }

  chooseDate(date: string) {
    if (this.auditDate === date) return;
    this.auditDate = date;
    this.audit.set(null);
    this.counts = {};
    return this.refresh();
  }

  finalize() {
    return this.request.run(async () => {
      const audit = this.audit();
      if (!audit || audit.date !== this.auditDate) return;
      const counts = audit.rows.flatMap(({ itemId }) => {
        const count = this.counts[itemId];
        return count?.actual == null ? [] : [{ itemId, actual: count.actual, note: count.note }];
      });
      this.audit.set(await this.api.finalize(audit, counts));
      this.request.message.set('Day finalized. Stock quantities are unchanged.');
    });
  }

  private async load() {
    const store = await this.api.store();
    this.store.set(store);
    this.auditDate ||= store.today;
    const audit = await this.api.audit(this.auditDate);
    for (const row of audit.rows) {
      this.counts[row.itemId] ??= { actual: row.actual, note: row.note ?? '' };
    }
    this.audit.set(audit);
  }
}

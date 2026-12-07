import { DecimalPipe, DatePipe } from '@angular/common';
import { Component, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { Movement } from '../../api/api';

@Component({
  selector: 'deli-movement-table',
  imports: [DatePipe, DecimalPipe, MatButtonModule],
  templateUrl: './movement-table.html',
})
export class MovementTable {
  readonly movements = input.required<Movement[]>();
  readonly canCorrect = input(false);
  readonly disabled = input(false);
  readonly correct = output<Movement>();
}

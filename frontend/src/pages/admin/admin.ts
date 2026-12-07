import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Api, Item, ItemInput, Role, User } from '../../api/api';
import { roleNames } from '../../core/access';
import { PageRequest } from '../../core/page-request';
import { StockData } from '../../core/stock-data';
import { PageFeedback } from '../../shared/page-feedback/page-feedback';

@Component({
  selector: 'deli-admin',
  imports: [FormsModule, MatButtonModule, MatCardModule, MatCheckboxModule,
    MatFormFieldModule, MatInputModule, PageFeedback],
  providers: [PageRequest, StockData],
  templateUrl: './admin.html',
})
export class AdminPage implements OnInit {
  private readonly api = inject(Api);
  protected readonly request = inject(PageRequest);
  protected readonly stock = inject(StockData);
  protected readonly roleNames = roleNames;
  protected readonly users = signal<User[]>([]);
  protected itemForm = this.emptyItem();
  protected userForm = this.emptyUser();
  protected editingItem = '';

  ngOnInit() { void this.refresh(); }
  refresh() { return this.request.refresh(() => this.load()); }

  editItem(item: Item) {
    this.editingItem = item.id;
    this.itemForm = {
      name: item.name, unit: item.unit, minimumQuantity: item.minimumQuantity, active: item.active, version: item.version,
    };
  }

  resetItem() { this.editingItem = ''; this.itemForm = this.emptyItem(); }

  saveItem() {
    return this.request.run(async () => {
      const item = await this.api.saveItem(this.editingItem, this.itemForm);
      this.request.message.set('Saved ' + item.name + '.');
      this.resetItem();
      await this.stock.load();
    });
  }

  addUser() {
    return this.request.run(async () => {
      const user = await this.api.addUser(this.userForm);
      this.userForm = this.emptyUser();
      this.request.message.set('Created account for ' + user.username + '.');
      this.users.set(await this.api.users());
    });
  }

  private async load() {
    const [, users] = await Promise.all([this.stock.load(), this.api.users()]);
    this.users.set(users);
  }
  private emptyItem(): ItemInput { return { name: '', unit: '', minimumQuantity: 0, active: true }; }
  private emptyUser() { return { username: '', password: '', role: 'EMPLOYEE' as Role }; }
}

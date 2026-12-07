import { inject } from '@angular/core';
import { CanActivateChildFn, Router, Routes } from '@angular/router';
import { administrators, managers } from './core/access';
import { Session } from './core/session';
import { problemMessage } from './core/page-request';
import { Role } from './api';

const access: CanActivateChildFn = async (route, state) => {
  const session = inject(Session);
  const router = inject(Router);
  try {
    const user = await session.restore();
    const roles: readonly Role[] | undefined = route.data['roles'];
    if (user) return !roles || roles.includes(user.role) ? true : router.parseUrl('/');
  } catch (error) {
    session.notice.set(problemMessage(error));
  }
  return router.createUrlTree(['/sign-in'], { queryParams: { returnUrl: state.url } });
};

export const routes: Routes = [
  { path: 'sign-in', title: 'Sign in | Deli Inventory', loadComponent: () => import('./pages/sign-in').then(m => m.SignInPage) },
  {
    path: '',
    loadComponent: () => import('./shell').then(m => m.Shell),
    canActivateChild: [access],
    children: [
      { path: '', pathMatch: 'full', title: 'Home | Deli Inventory', loadComponent: () => import('./pages/home').then(m => m.HomePage) },
      { path: 'inventory', title: 'Inventory | Deli Inventory', loadComponent: () => import('./pages/inventory').then(m => m.InventoryPage) },
      { path: 'waste', title: 'Waste | Deli Inventory', loadComponent: () => import('./pages/waste').then(m => m.WastePage) },
      { path: 'history', title: 'History | Deli Inventory', loadComponent: () => import('./pages/history').then(m => m.HistoryPage) },
      { path: 'shipments', title: 'Shipments | Deli Inventory', data: { roles: managers }, loadComponent: () => import('./pages/shipments').then(m => m.ShipmentsPage) },
      { path: 'audit', title: 'Daily Audit | Deli Inventory', data: { roles: managers }, loadComponent: () => import('./pages/audit').then(m => m.AuditPage) },
      { path: 'admin', title: 'Admin | Deli Inventory', data: { roles: administrators }, loadComponent: () => import('./pages/admin').then(m => m.AdminPage) },
    ],
  },
  { path: '**', redirectTo: '' },
];

import { Role } from '../api/api';

export const managers: readonly Role[] = ['SHIFT_MANAGER', 'GENERAL_MANAGER'];
export const administrators: readonly Role[] = ['GENERAL_MANAGER'];

export const roleNames: Record<Role, string> = {
  EMPLOYEE: 'Employee',
  SHIFT_MANAGER: 'Shift manager',
  GENERAL_MANAGER: 'General manager',
};

export interface Destination {
  path: string;
  label: string;
  description: string;
  roles?: readonly Role[];
}

const destinations: Destination[] = [
  { path: '/inventory', label: 'Inventory', description: 'Check stock on hand and record what was used.' },
  { path: '/waste', label: 'Waste', description: 'Log spoiled, damaged, or contaminated stock.' },
  { path: '/shipments', label: 'Shipments', description: 'Receive a delivery or look up a past shipment.', roles: managers },
  { path: '/audit', label: 'Daily Audit', description: 'Reconcile counts and review the day’s movements.', roles: managers },
  { path: '/history', label: 'History', description: 'Find stock movements by item, date, or type.' },
  { path: '/admin', label: 'Admin', description: 'Manage the item catalog and create staff accounts.', roles: administrators },
];

export function visibleDestinations(role?: Role) {
  return role ? destinations.filter(link => !link.roles || link.roles.includes(role)) : [];
}

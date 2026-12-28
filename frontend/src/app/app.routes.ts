import { Routes } from '@angular/router';
import { requireRole } from './core/auth';

export const routes: Routes = [
  { path: 'connexion', loadComponent: () => import('./features/login/login').then((m) => m.Login) },
  {
    path: '',
    canActivate: [requireRole()],
    loadComponent: () => import('./shared/layout').then((m) => m.Layout),
    children: [
      { path: 'stock', loadComponent: () => import('./features/stock/stock').then((m) => m.Stock) },
      { path: 'ventes', loadComponent: () => import('./features/sales/sales').then((m) => m.Sales) },
      {
        path: 'produits',
        loadComponent: () => import('./features/catalog/products').then((m) => m.Products),
      },
      {
        path: '',
        canActivate: [requireRole('ADMIN', 'MANAGER')],
        children: [
          {
            path: 'mouvements',
            loadComponent: () => import('./features/stock/movements').then((m) => m.Movements),
          },
          {
            path: 'transferts',
            loadComponent: () => import('./features/transfers/transfers').then((m) => m.Transfers),
          },
          {
            path: 'commandes',
            loadComponent: () => import('./features/purchasing/purchasing').then((m) => m.Purchasing),
          },
          {
            path: 'rapports',
            loadComponent: () => import('./features/reports/reports').then((m) => m.Reports),
          },
        ],
      },
      {
        path: '',
        canActivate: [requireRole('ADMIN')],
        children: [
          {
            path: 'lieux',
            loadComponent: () => import('./features/admin/locations-admin').then((m) => m.LocationsAdmin),
          },
          {
            path: 'comptes',
            loadComponent: () => import('./features/admin/accounts').then((m) => m.Accounts),
          },
        ],
      },
      { path: '**', redirectTo: 'stock' },
    ],
  },
];

import { Routes } from '@angular/router';
import { Shell } from './layout/shell/shell';

export const routes: Routes = [
  {
    path: '',
    component: Shell,
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        title: 'Dashboard',
        loadComponent: () =>
          import('./features/dashboard/dashboard-page/dashboard-page').then((m) => m.DashboardPage),
      },
      {
        path: 'transactions',
        title: 'Transactions',
        loadComponent: () =>
          import('./features/transactions/transactions-page/transactions-page').then(
            (m) => m.TransactionsPage,
          ),
      },
      {
        path: 'review',
        title: 'Review',
        loadComponent: () =>
          import('./features/review/review-page/review-page').then((m) => m.ReviewPage),
      },
      {
        path: 'import',
        title: 'Import',
        loadComponent: () =>
          import('./features/import/import-page/import-page').then((m) => m.ImportPage),
      },
      {
        path: 'rules',
        title: 'Rules',
        loadComponent: () =>
          import('./features/rules/rules-page/rules-page').then((m) => m.RulesPage),
      },
      {
        path: 'budgets',
        title: 'Budgets',
        loadComponent: () =>
          import('./features/budgets/budgets-page/budgets-page').then((m) => m.BudgetsPage),
      },
      {
        path: 'reports',
        title: 'Reports',
        loadComponent: () =>
          import('./features/reports/reports-page/reports-page').then((m) => m.ReportsPage),
      },
      {
        path: 'settings',
        loadChildren: () => import('./features/settings/settings.routes'),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];

import { Routes } from '@angular/router';

/**
 * Routes for the Administrateur feature module.
 */
export const ADMIN_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./admin-dashboard.component').then(
        (m) => m.AdminDashboardComponent
      ),
    title: 'Espace Administrateur',
  },
  {
    path: 'utilisateurs',
    loadComponent: () =>
      import('./user-management.component').then(
        (m) => m.UserManagementComponent
      ),
    title: 'Gestion des utilisateurs',
  },
  {
    path: 'statistiques',
    loadComponent: () =>
      import('./stats-dashboard.component').then(
        (m) => m.StatsDashboardComponent
      ),
    title: 'Statistiques',
  },
];

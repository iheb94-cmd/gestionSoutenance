import { Routes } from '@angular/router';

/**
 * Routes for the Chef de Département feature module.
 */
export const CHEF_DEPARTEMENT_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./chef-departement-dashboard.component').then(
        (m) => m.ChefDepartementDashboardComponent
      ),
    title: 'Espace Chef de Département',
  },
  {
    path: 'enseignants',
    loadComponent: () =>
      import('./enseignant-management.component').then(
        (m) => m.EnseignantManagementComponent
      ),
    title: 'Gestion des enseignants',
  },
  {
    path: 'soutenances',
    loadComponent: () =>
      import('./soutenance-management.component').then(
        (m) => m.SoutenanceManagementComponent
      ),
    title: 'Gestion des soutenances',
  },
];

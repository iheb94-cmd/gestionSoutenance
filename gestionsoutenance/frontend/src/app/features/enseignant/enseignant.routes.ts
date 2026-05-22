import { Routes } from '@angular/router';

/**
 * Routes for the Enseignant feature module.
 */
export const ENSEIGNANT_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./enseignant-dashboard.component').then(
        (m) => m.EnseignantDashboardComponent
      ),
    title: 'Espace Enseignant',
  },
  {
    path: 'demandes',
    loadComponent: () =>
      import('./demandes-recues.component').then(
        (m) => m.DemandesRecuesComponent
      ),
    title: 'Demandes reçues',
  },
  {
    path: 'etudiants',
    loadComponent: () =>
      import('./etudiants-encadres.component').then(
        (m) => m.EtudiantsEncadresComponent
      ),
    title: 'Mes étudiants encadrés',
  },
  {
    path: 'soutenances',
    loadComponent: () =>
      import('./soutenance-enseignant.component').then(
        (m) => m.SoutenanceEnseignantComponent
      ),
    title: 'Mes soutenances',
  },
];

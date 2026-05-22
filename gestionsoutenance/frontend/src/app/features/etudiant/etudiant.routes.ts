import { Routes } from '@angular/router';

/**
 * Routes for the Étudiant feature module.
 */
export const ETUDIANT_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./etudiant-dashboard.component').then(
        (m) => m.EtudiantDashboardComponent
      ),
  },
  {
    path: 'enseignants',
    loadComponent: () =>
      import('./enseignant-list.component').then(
        (m) => m.EnseignantListComponent
      ),
    title: 'Enseignants disponibles',
  },
  {
    path: 'demande',
    loadComponent: () =>
      import('./demande-form.component').then(
        (m) => m.DemandeFormComponent
      ),
    title: 'Soumettre une demande',
  },
  {
    path: 'statut',
    loadComponent: () =>
      import('./demande-status.component').then(
        (m) => m.DemandeStatusComponent
      ),
    title: 'Statut de ma demande',
  },
  {
    path: 'soutenance',
    loadComponent: () =>
      import('./soutenance-etudiant.component').then(
        (m) => m.SoutenanceEtudiantComponent
      ),
    title: 'Ma soutenance',
  },
];

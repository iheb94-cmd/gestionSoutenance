import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';

export const routes: Routes = [
  // Default redirect
  {
    path: '',
    redirectTo: 'login',
    pathMatch: 'full',
  },

  // Public routes
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'register',
    loadComponent: () =>
      import('./features/auth/register.component').then(
        (m) => m.RegisterComponent
      ),
  },
  {
    path: 'unauthorized',
    loadComponent: () =>
      import('./shared/unauthorized.component').then(
        (m) => m.UnauthorizedComponent
      ),
  },

  // Protected routes — Étudiant (STUDENT)
  {
    path: 'etudiant',
    canActivate: [authGuard, roleGuard],
    data: { role: 'STUDENT' },
    loadChildren: () =>
      import('./features/etudiant/etudiant.routes').then(
        (m) => m.ETUDIANT_ROUTES
      ),
  },

  // Protected routes — Enseignant (TEACHER)
  {
    path: 'enseignant',
    canActivate: [authGuard, roleGuard],
    data: { role: 'TEACHER' },
    loadChildren: () =>
      import('./features/enseignant/enseignant.routes').then(
        (m) => m.ENSEIGNANT_ROUTES
      ),
  },

  // Protected routes — Chef de Département (CHEF_DEPT)
  {
    path: 'chef-departement',
    canActivate: [authGuard, roleGuard],
    data: { role: 'CHEF_DEPT' },
    loadChildren: () =>
      import('./features/chef-departement/chef-departement.routes').then(
        (m) => m.CHEF_DEPARTEMENT_ROUTES
      ),
  },

  // Protected routes — Administrateur (ADMIN)
  {
    path: 'admin',
    canActivate: [authGuard, roleGuard],
    data: { role: 'ADMIN' },
    loadChildren: () =>
      import('./features/administrateur/admin.routes').then(
        (m) => m.ADMIN_ROUTES
      ),
  },

  // Wildcard — redirect unknown paths to login
  {
    path: '**',
    redirectTo: 'login',
  },
];

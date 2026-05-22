import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { Role } from '../models';

/**
 * Functional guard that enforces role-based access control.
 * Reads the required role from `route.data['role']` and redirects
 * to `/unauthorized` if the authenticated user's role does not match.
 *
 * Usage in route config:
 * ```ts
 * {
 *   path: 'etudiant',
 *   canActivate: [authGuard, roleGuard],
 *   data: { role: 'STUDENT' },
 *   ...
 * }
 * ```
 */
export const roleGuard: CanActivateFn = (route) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const requiredRole = route.data['role'] as Role | undefined;

  // If no role is specified in route data, allow access
  if (!requiredRole) {
    return true;
  }

  const userRole = authService.getRole();

  if (userRole === requiredRole) {
    return true;
  }

  return router.createUrlTree(['/unauthorized']);
};

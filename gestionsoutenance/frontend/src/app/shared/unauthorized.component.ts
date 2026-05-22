import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatCardModule } from '@angular/material/card';

import { AuthService } from '../core/services/auth.service';
import { Role } from '../core/models';

/** Role → dashboard route mapping */
const ROLE_ROUTES: Record<Role, string> = {
  STUDENT: '/etudiant',
  TEACHER: '/enseignant',
  CHEF_DEPT: '/chef-departement',
  ADMIN: '/admin',
};

/**
 * Displayed when a user attempts to access a route they are not authorized for.
 */
@Component({
  selector: 'app-unauthorized',
  standalone: true,
  imports: [CommonModule, RouterModule, MatButtonModule, MatIconModule, MatCardModule],
  templateUrl: './unauthorized.component.html',
  styleUrl: './unauthorized.component.css',
})
export class UnauthorizedComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  goBack(): void {
    const role = this.authService.getRole();
    if (role && ROLE_ROUTES[role]) {
      this.router.navigateByUrl(ROLE_ROUTES[role]);
    } else {
      this.router.navigateByUrl('/login');
    }
  }
}

import { Component, inject, signal, computed } from '@angular/core';
import { RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { AsyncPipe } from '@angular/common';
import { AuthService } from './core/services/auth.service';
import { Role } from './core/models';

interface NavLink {
  label: string;
  route: string;
  role: Role;
}

const NAV_LINKS: NavLink[] = [
  { label: 'Espace Étudiant', route: '/etudiant', role: 'STUDENT' },
  { label: 'Espace Enseignant', route: '/enseignant', role: 'TEACHER' },
  { label: 'Chef de Département', route: '/chef-departement', role: 'CHEF_DEPT' },
  { label: 'Administration', route: '/admin', role: 'ADMIN' },
];

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, AsyncPipe],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  private readonly authService = inject(AuthService);

  /** Observable of the current user — used in the template via async pipe. */
  readonly currentUser$ = this.authService.currentUser$;

  /** Whether the mobile hamburger menu is open. */
  readonly menuOpen = signal(false);

  /** All nav links filtered to the current user's role. */
  readonly navLinks = computed(() => {
    const role = this.authService.getRole();
    return NAV_LINKS.filter((link) => link.role === role);
  });

  toggleMenu(): void {
    this.menuOpen.update((open) => !open);
  }

  closeMenu(): void {
    this.menuOpen.set(false);
  }

  logout(): void {
    this.authService.logout();
    this.closeMenu();
  }
}

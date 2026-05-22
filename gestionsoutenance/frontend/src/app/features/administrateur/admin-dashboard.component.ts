import { Component } from '@angular/core';
import { RouterModule } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

/**
 * Dashboard for the Administrateur feature.
 * Provides navigation cards to the main admin sections.
 */
@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [RouterModule, MatCardModule, MatButtonModule, MatIconModule],
  template: `
   <section class="dashboard-container" aria-labelledby="admin-dashboard-title">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/@tabler/icons-webfont@latest/tabler-icons.min.css" />

  <div class="page-header">
    <div class="header-accent"></div>
    <div class="header-text">
      <h2 id="admin-dashboard-title" class="page-title">Espace Administrateur</h2>
      <p class="page-subtitle">Gérez les utilisateurs et consultez les statistiques de la plateforme.</p>
    </div>
  </div>

  <div class="cards-grid">

    <a class="nav-card card-blue" routerLink="utilisateurs" tabindex="0" role="article" aria-label="Accéder à la gestion des utilisateurs">
      <div class="card-stripe"></div>
      <div class="icon-wrap"><i class="ti ti-users-group" aria-hidden="true"></i></div>
      <div class="card-content">
        <p class="card-title">Gestion des utilisateurs</p>
        <p class="card-desc">CRUD complet — Enseignants et Chefs de Département</p>
      </div>
      <span class="card-arrow"><i class="ti ti-arrow-right" aria-hidden="true"></i></span>
    </a>

    <a class="nav-card card-violet" routerLink="statistiques" tabindex="0" role="article" aria-label="Accéder au tableau de bord des statistiques">
      <div class="card-stripe"></div>
      <div class="icon-wrap"><i class="ti ti-chart-bar" aria-hidden="true"></i></div>
      <div class="card-content">
        <p class="card-title">Statistiques</p>
        <p class="card-desc">Vue d'ensemble par département</p>
      </div>
      <span class="card-arrow"><i class="ti ti-arrow-right" aria-hidden="true"></i></span>
    </a>

  </div>

</section>
  `,
  styles: [`
    .dashboard-container {
  display: block;
  padding: 24px;
  max-width: 900px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 2rem;
}

.header-accent {
  width: 4px;
  height: 52px;
  border-radius: 2px;
  background: var(--color-text-primary);
  flex-shrink: 0;
}

.page-title {
  font-size: 22px;
  font-weight: 500;
  color: var(--color-text-primary);
  margin: 0 0 4px;
}

.page-subtitle {
  font-size: 14px;
  color: var(--color-text-secondary);
  margin: 0;
}

.cards-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 10px;
}

.nav-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 1rem 1.25rem;
  background: var(--color-background-primary);
  border: 0.5px solid var(--color-border-tertiary);
  border-radius: var(--border-radius-lg);
  text-decoration: none;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
  position: relative;
  overflow: hidden;
}

.nav-card:hover {
  border-color: var(--color-border-primary);
  background: var(--color-background-secondary);
}

.nav-card:hover .card-arrow {
  transform: translateX(3px);
}

.card-stripe {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 3px;
  border-radius: 12px 0 0 12px;
}

.card-blue .card-stripe { background: #378ADD; }
.card-violet .card-stripe { background: #7F77DD; }

.icon-wrap {
  width: 40px;
  height: 40px;
  border-radius: var(--border-radius-md);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  font-size: 20px;
}

.card-blue .icon-wrap { background: #E6F1FB; color: #185FA5; }
.card-violet .icon-wrap { background: #EEEDFE; color: #534AB7; }

.card-content {
  flex: 1;
  min-width: 0;
}

.card-title {
  font-size: 14px;
  font-weight: 500;
  color: var(--color-text-primary);
  margin: 0 0 2px;
}

.card-desc {
  font-size: 12px;
  color: var(--color-text-secondary);
  margin: 0;
  line-height: 1.5;
}

.card-arrow {
  font-size: 16px;
  color: var(--color-text-secondary);
  transition: transform 0.15s;
  flex-shrink: 0;
}

@media (max-width: 768px) {
  .dashboard-container { padding: 16px; }
  .cards-grid { grid-template-columns: 1fr; }
}`],
})
export class AdminDashboardComponent {}

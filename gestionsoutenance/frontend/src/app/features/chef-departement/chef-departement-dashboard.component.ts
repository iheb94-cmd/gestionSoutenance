import { Component } from '@angular/core';
import { RouterModule } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

/**
 * Dashboard for the Chef de Département feature.
 * Provides navigation cards to the main chef sections.
 */
@Component({
  selector: 'app-chef-departement-dashboard',
  standalone: true,
  imports: [RouterModule, MatCardModule, MatButtonModule, MatIconModule],
  template: `
    <section class="dashboard-container" aria-labelledby="chef-dashboard-title">
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/@tabler/icons-webfont@latest/tabler-icons.min.css" />
  <div class="page-header">
    <div class="header-accent"></div>
    <div class="header-text">
      <h2 id="chef-dashboard-title" class="page-title">Espace Chef de Département</h2>
      <p class="page-subtitle">Gérez les enseignants et les soutenances de votre département.</p>
    </div>
  </div>

  <div class="cards-grid">

    <a class="nav-card card-blue" routerLink="enseignants" tabindex="0" role="article" aria-label="Accéder à la gestion des enseignants">
      <div class="card-stripe"></div>
      <div class="icon-wrap"><i class="ti ti-users" aria-hidden="true"></i></div>
      <div class="card-content">
        <p class="card-title">Enseignants</p>
        <p class="card-desc">Gérer les enseignants du département</p>
      </div>
      <span class="card-arrow"><i class="ti ti-arrow-right" aria-hidden="true"></i></span>
    </a>

    <a class="nav-card card-teal" routerLink="soutenances" tabindex="0" role="article" aria-label="Accéder à la gestion des soutenances">
      <div class="card-stripe"></div>
      <div class="icon-wrap"><i class="ti ti-calendar-event" aria-hidden="true"></i></div>
      <div class="card-content">
        <p class="card-title">Soutenances</p>
        <p class="card-desc">Planifier et gérer les soutenances</p>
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

.card-blue .card-stripe  { background: #378ADD; }
.card-teal .card-stripe  { background: #1D9E75; }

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

.card-blue .icon-wrap  { background: #E6F1FB; color: #185FA5; }
.card-teal .icon-wrap  { background: #E1F5EE; color: #0F6E56; }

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
}
  `],
})
export class ChefDepartementDashboardComponent {}

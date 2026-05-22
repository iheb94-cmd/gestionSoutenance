import { Component, OnInit, inject, PLATFORM_ID, signal, computed } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { StatistiquesService } from '../../core/services/statistiques.service';
import { StatsDepartement } from '../../core/models';

@Component({
  selector: 'app-stats-dashboard',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './stats-dashboard.component.html',
  styleUrls: ['./stats-dashboard.component.css'],
})
export class StatsDashboardComponent implements OnInit {
  private readonly statistiquesService = inject(StatistiquesService);
  private readonly platformId = inject(PLATFORM_ID);

  stats = signal<StatsDepartement[]>([]);
  loading = signal(false);
  errorMessage = signal('');

  // ─── Computed KPIs ───
  totalEtudiants = computed(() =>
    this.stats().reduce((acc, d) => acc + d.nbEtudiants, 0)
  );

  totalSoutenances = computed(() =>
    this.stats().reduce((acc, d) => acc + d.nbSoutenancesPlanifiees, 0)
  );

  totalEnseignants = computed(() =>
    this.stats().reduce((acc, d) => acc + d.nbEnseignantsActifs, 0)
  );

  avgTaux = computed(() => {
    const data = this.stats();
    if (data.length === 0) return 0;
    return data.reduce((acc, d) => acc + d.tauxAcceptation, 0) / data.length;
  });

  moyenneTaux = computed(() => this.formatTaux(this.avgTaux()));

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadStats();
    }
  }

  loadStats(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.statistiquesService.getAllStats().subscribe({
      next: (data) => {
        this.stats.set(data ?? []);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger les statistiques. Veuillez réessayer.');
        this.loading.set(false);
      },
    });
  }

  /** Format tauxAcceptation (0.0–1.0) as a percentage string. */
  formatTaux(value: number): string {
    return (value * 100).toFixed(1) + ' %';
  }
}
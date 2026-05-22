import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { DemandeService } from '../../core/services/demande.service';
import { DemandeEncadrement, StatutDemande } from '../../core/models';

@Component({
  selector: 'app-demande-status',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './demande-status.component.html',
  styleUrls: ['./demande-status.component.css'],
})
export class DemandeStatusComponent implements OnInit {
  private readonly demandeService = inject(DemandeService);
  private readonly platformId = inject(PLATFORM_ID);

  demande = signal<DemandeEncadrement | null>(null);
  loading = signal(false);
  errorMessage = signal('');

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadDemande();
    }
  }

  statutLabel(statut: StatutDemande): string {
    const labels: Record<StatutDemande, string> = {
      EN_ATTENTE: 'En attente',
      ACCEPTEE:   'Acceptée',
      REFUSEE:    'Refusée',
    };
    return labels[statut] ?? statut;
  }

  statutIcon(statut: StatutDemande): string {
    const icons: Record<StatutDemande, string> = {
      EN_ATTENTE: '⏳',
      ACCEPTEE:   '✓',
      REFUSEE:    '✗',
    };
    return icons[statut] ?? 'ℹ';
  }

  loadDemande(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.demandeService.getDemandes().subscribe({
      next: (demandes) => {
        this.demande.set(demandes.length > 0 ? demandes[demandes.length - 1] : null);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger le statut de votre demande. Veuillez réessayer.');
        this.loading.set(false);
      },
    });
  }
}
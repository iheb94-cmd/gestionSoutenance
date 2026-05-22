import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { DemandeService } from '../../core/services/demande.service';
import { DemandeEncadrement, StatutDemande } from '../../core/models';

@Component({
  selector: 'app-demandes-recues',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './demandes-recues.component.html',
  styleUrls: ['./demandes-recues.component.css'],
})
export class DemandesRecuesComponent implements OnInit {
  private readonly demandeService = inject(DemandeService);
  private readonly platformId = inject(PLATFORM_ID);

  demandes = signal<DemandeEncadrement[]>([]);
  loading = signal(false);
  errorMessage = signal('');
  toastMessage = signal('');
  toastType = signal<'success' | 'error'>('success');

  private processingIds = new Set<number>();

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadDemandes();
    }
  }

  loadDemandes(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.demandeService.getDemandes().subscribe({
      next: (data) => {
        this.demandes.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger les demandes. Veuillez reessayer.');
        this.loading.set(false);
      },
    });
  }

  accepter(demande: DemandeEncadrement): void {
    this.processingIds.add(demande.id);
    this.demandeService.accepterDemande(demande.id).subscribe({
      next: (updated) => {
        this.updateDemande(updated);
        this.processingIds.delete(demande.id);
        this.showToast('Demande acceptee avec succes.', 'success');
      },
      error: (err: HttpErrorResponse) => {
        this.processingIds.delete(demande.id);
        const msg =
          err.status === 409
            ? err.error?.message ?? 'Quota atteint : vous ne pouvez pas accepter plus de 5 etudiants.'
            : 'Une erreur est survenue. Veuillez reessayer.';
        this.showToast(msg, 'error');
      },
    });
  }

  refuser(demande: DemandeEncadrement): void {
    this.processingIds.add(demande.id);
    this.demandeService.refuserDemande(demande.id).subscribe({
      next: (updated) => {
        this.updateDemande(updated);
        this.processingIds.delete(demande.id);
        this.showToast('Demande refusee.', 'success');
      },
      error: () => {
        this.processingIds.delete(demande.id);
        this.showToast('Une erreur est survenue. Veuillez reessayer.', 'error');
      },
    });
  }

  isProcessing(id: number): boolean {
    return this.processingIds.has(id);
  }

  statutLabel(statut: StatutDemande): string {
    const labels: Record<StatutDemande, string> = {
      EN_ATTENTE: 'En attente',
      ACCEPTEE: 'Acceptee',
      REFUSEE: 'Refusee',
    };
    return labels[statut] ?? statut;
  }

  statutIcon(statut: StatutDemande): string {
    const icons: Record<StatutDemande, string> = {
      EN_ATTENTE: '⏳',
      ACCEPTEE: '✓',
      REFUSEE: '✗',
    };
    return icons[statut] ?? 'ℹ';
  }

  private updateDemande(updated: DemandeEncadrement): void {
    const idx = this.demandes().findIndex((d) => d.id === updated.id);
    if (idx !== -1) {
      this.demandes.update((list) => [
        ...list.slice(0, idx),
        updated,
        ...list.slice(idx + 1),
      ]);
    }
  }

  private showToast(msg: string, type: 'success' | 'error'): void {
    this.toastMessage.set(msg);
    this.toastType.set(type);
    setTimeout(() => this.toastMessage.set(''), 4000);
  }
}
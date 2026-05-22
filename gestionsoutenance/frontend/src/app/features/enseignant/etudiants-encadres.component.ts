import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { EnseignantService, EnseignantDetailResponse } from '../../core/services/enseignant.service';
import { AuthService } from '../../core/services/auth.service';
import { DemandeEncadrement } from '../../core/models';

@Component({
  selector: 'app-etudiants-encadres',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './etudiants-encadres.component.html',
  styleUrls: ['./etudiants-encadres.component.css'],
})
export class EtudiantsEncadresComponent implements OnInit {
  private readonly enseignantService = inject(EnseignantService);
  private readonly authService = inject(AuthService);
  private readonly platformId = inject(PLATFORM_ID);

  detail = signal<EnseignantDetailResponse | null>(null);
  loading = signal(false);
  errorMessage = signal('');

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadEtudiants();
    }
  }

  loadEtudiants(): void {
    const teacherId = this.authService.getUserId();
    if (!teacherId) {
      this.errorMessage.set('Impossible de recuperer votre identifiant. Veuillez vous reconnecter.');
      return;
    }
    this.loading.set(true);
    this.errorMessage.set('');
    this.enseignantService.getEtudiantsEncadres(teacherId).subscribe({
      next: (data) => {
        this.detail.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger la liste des etudiants encadres. Veuillez reessayer.');
        this.loading.set(false);
      },
    });
  }

  get encadrementCount(): number {
    return this.detail()?.enseignant?.nbEtudiantsEncadres ?? 0;
  }

  get etudiants(): DemandeEncadrement[] {
    return this.detail()?.etudiantsEncadres ?? [];
  }
}
import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { EnseignantDetail, EnseignantService } from '../../core/services/enseignant.service';

@Component({
  selector: 'app-enseignant-list',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './enseignant-list.component.html',
  styleUrls: ['./enseignant-list.component.css'],
})
export class EnseignantListComponent implements OnInit {
  private readonly enseignantService = inject(EnseignantService);
  private readonly platformId = inject(PLATFORM_ID);

  enseignants = signal<EnseignantDetail[]>([]);
  loading = signal(false);
  errorMessage = signal('');

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadEnseignants();
    }
  }

  loadEnseignants(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.enseignantService.getEnseignants().subscribe({
      next: (data) => {
        this.enseignants.set(data ?? []);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger la liste. Veuillez réessayer.');
        this.loading.set(false);
      },
    });
  }

  getAvatarClass(index: number): string {
    return `av-${index % 5}`;
  }

  getQuotaPercent(n: number): number {
    return Math.round((n / 5) * 100);
  }
}
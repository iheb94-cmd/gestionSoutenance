import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder } from '@angular/forms';
import { SoutenanceService } from '../../core/services/soutenance.service';
import { Soutenance } from '../../core/models';

@Component({
  selector: 'app-soutenance-etudiant',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './soutenance-etudiant.component.html',
  styleUrls: ['./soutenance-etudiant.component.css'],
})
export class SoutenanceEtudiantComponent implements OnInit {
  private readonly soutenanceService = inject(SoutenanceService);
  private readonly fb = inject(FormBuilder);
  private readonly platformId = inject(PLATFORM_ID);

  soutenances = signal<Soutenance[]>([]);
  loading = signal(false);
  errorMessage = signal('');

  filterForm = this.fb.group({
    dateFilter: [''],
  });

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadSoutenances();
    }
  }

  applyFilter(): void {
    const date = this.filterForm.get('dateFilter')?.value ?? '';
    this.loadSoutenances(date || undefined);
  }

  clearFilter(): void {
    this.filterForm.reset();
    this.loadSoutenances();
  }

  typeLabel(type: string): string {
    return type === 'TECHNIQUE' ? 'Technique' : 'Finale';
  }

  loadSoutenances(dateFilter?: string): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.soutenanceService.getSoutenances(dateFilter).subscribe({
      next: (data) => {
        this.soutenances.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger les informations de soutenance. Veuillez réessayer.');
        this.loading.set(false);
      },
    });
  }
}
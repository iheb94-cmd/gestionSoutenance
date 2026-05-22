import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder } from '@angular/forms';
import { SoutenanceService } from '../../core/services/soutenance.service';
import { AuthService } from '../../core/services/auth.service';
import { Soutenance } from '../../core/models';

type RoleJury = 'Encadrant' | 'Rapporteur' | 'President du jury' | 'Participant';

@Component({
  selector: 'app-soutenance-enseignant',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './soutenance-enseignant.component.html',
  styleUrls: ['./soutenance-enseignant.component.css'],
})
export class SoutenanceEnseignantComponent implements OnInit {
  private readonly soutenanceService = inject(SoutenanceService);
  private readonly authService = inject(AuthService);
  private readonly fb = inject(FormBuilder);
  private readonly platformId = inject(PLATFORM_ID);

  soutenances = signal<Soutenance[]>([]);
  loading = signal(false);
  errorMessage = signal('');

  private teacherName = '';

  filterForm = this.fb.group({
    dateFilter: [''],
  });

  ngOnInit(): void {
    this.authService.currentUser$.subscribe((user) => {
      if (user) {
        this.teacherName = `${user.prenom} ${user.nom}`.trim();
      }
    });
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

  getRoleInSoutenance(soutenance: Soutenance): RoleJury {
    if (!this.teacherName) return 'Participant';
    const name = this.teacherName.toLowerCase();
    if (soutenance.nomEncadrant?.toLowerCase().includes(name)) return 'Encadrant';
    if (soutenance.nomRapporteur?.toLowerCase().includes(name)) return 'Rapporteur';
    if (soutenance.nomPresidentJury?.toLowerCase().includes(name)) return 'President du jury';
    return 'Participant';
  }

  getRoleClass(role: RoleJury): string {
    const map: Record<RoleJury, string> = {
      'Encadrant': 'encadrant',
      'Rapporteur': 'rapporteur',
      'President du jury': 'president',
      'Participant': 'participant',
    };
    return map[role];
  }

  roleIcon(role: RoleJury): string {
    const map: Record<RoleJury, string> = {
      'Encadrant': '👨‍🏫',
      'Rapporteur': '📝',
      'President du jury': '⚖️',
      'Participant': '👤',
    };
    return map[role];
  }

  typeLabel(type: string): string {
    return type === 'TECHNIQUE' ? 'Technique' : 'Finale';
  }

  private loadSoutenances(dateFilter?: string): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.soutenanceService.getSoutenances(dateFilter).subscribe({
      next: (data) => {
        this.soutenances.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger les soutenances. Veuillez reessayer.');
        this.loading.set(false);
      },
    });
  }
}
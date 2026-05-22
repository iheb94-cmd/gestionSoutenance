import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { SoutenanceService, CreateSoutenanceRequest, UpdateSoutenanceRequest } from '../../core/services/soutenance.service';
import { EnseignantService, EnseignantDetail } from '../../core/services/enseignant.service';
import { Soutenance, TypeSoutenance } from '../../core/models';

interface DeleteModalData {
  title: string;
  message: string;
  conflictError?: string;
  soutenance?: Soutenance;
}

@Component({
  selector: 'app-soutenance-management',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './soutenance-management.component.html',
  styleUrls: ['./soutenance-management.component.css'],
})
export class SoutenanceManagementComponent implements OnInit {
  private readonly soutenanceService = inject(SoutenanceService);
  private readonly enseignantService = inject(EnseignantService);
  private readonly fb = inject(FormBuilder);
  private readonly platformId = inject(PLATFORM_ID);

  soutenances = signal<Soutenance[]>([]);
  enseignants = signal<EnseignantDetail[]>([]);
  loading = signal(false);
  errorMessage = signal('');
  showForm = signal(false);
  editingId = signal<number | null>(null);
  formLoading = signal(false);
  formError = signal('');
  toastMessage = signal('');
  toastType = signal<'success' | 'error'>('success');
  deleteModal = signal<DeleteModalData | null>(null);

  private processingIds = new Set<number>();
  private pendingDelete: Soutenance | null = null;

  filterForm = this.fb.group({ dateFilter: [''] });

  soutenanceForm = this.fb.group({
    type: ['FINALE' as TypeSoutenance, Validators.required],
    demandeId: [null as number | null, Validators.required],
    date: ['', Validators.required],
    heureDebut: ['', [Validators.required, Validators.pattern(/^\d{2}:\d{2}$/)]],
    heureFin: ['', [Validators.required, Validators.pattern(/^\d{2}:\d{2}$/)]],
    salle: ['', [Validators.required, Validators.maxLength(100)]],
    rapporteurId: [null as number | null, Validators.required],
    presidentJuryId: [null as number | null, Validators.required],
  });

  readonly typeOptions: { value: TypeSoutenance; label: string }[] = [
    { value: 'TECHNIQUE', label: 'Technique' },
    { value: 'FINALE', label: 'Finale' },
  ];

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadSoutenances();
      this.loadEnseignants();
    }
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
        this.errorMessage.set('Impossible de charger les soutenances. Veuillez reessayer.');
        this.loading.set(false);
      },
    });
  }

  loadEnseignants(): void {
    this.enseignantService.getEnseignants().subscribe({
      next: (data) => this.enseignants.set(data),
      error: () => {},
    });
  }

  applyFilter(): void {
    const date = this.filterForm.get('dateFilter')?.value ?? '';
    this.loadSoutenances(date || undefined);
  }

  clearFilter(): void {
    this.filterForm.reset();
    this.loadSoutenances();
  }

  openCreateForm(): void {
    this.editingId.set(null);
    this.soutenanceForm.reset({ type: 'FINALE' });
    this.formError.set('');
    this.showForm.set(true);
  }

  openEditForm(soutenance: Soutenance): void {
    this.editingId.set(soutenance.id);
    this.formError.set('');
    this.soutenanceForm.patchValue({
      type: soutenance.type,
      date: soutenance.dateSoutenance,
      heureDebut: soutenance.heureDebut,
      heureFin: soutenance.heureFin,
      salle: soutenance.salle,
      rapporteurId: null,
      presidentJuryId: null,
      demandeId: null,
    });
    this.showForm.set(true);
  }

  cancelForm(): void {
    this.showForm.set(false);
    this.editingId.set(null);
    this.formError.set('');
    this.soutenanceForm.reset({ type: 'FINALE' });
  }

  submitForm(): void {
    if (this.soutenanceForm.invalid) {
      this.soutenanceForm.markAllAsTouched();
      return;
    }
    this.formLoading.set(true);
    this.formError.set('');
    const v = this.soutenanceForm.value;

    if (this.editingId() !== null) {
      const req: UpdateSoutenanceRequest = {
        type: v.type as TypeSoutenance,
        date: v.date!,
        heureDebut: v.heureDebut!,
        heureFin: v.heureFin!,
        salle: v.salle!,
        rapporteurId: v.rapporteurId ?? undefined,
        presidentJuryId: v.presidentJuryId ?? undefined,
      };
      this.soutenanceService.updateSoutenance(this.editingId()!, req).subscribe({
        next: (updated) => {
          this.soutenances.update((list) => list.map((s) => s.id === updated.id ? updated : s));
          this.formLoading.set(false);
          this.cancelForm();
          this.showToast('Soutenance mise a jour.', 'success');
        },
        error: (err: HttpErrorResponse) => {
          this.formLoading.set(false);
          this.formError.set(this.extractConflictMessage(err));
        },
      });
    } else {
      const req: CreateSoutenanceRequest = {
        type: v.type as TypeSoutenance,
        demandeId: v.demandeId!,
        date: v.date!,
        heureDebut: v.heureDebut!,
        heureFin: v.heureFin!,
        salle: v.salle!,
        rapporteurId: v.rapporteurId!,
        presidentJuryId: v.presidentJuryId!,
      };
      this.soutenanceService.createSoutenance(req).subscribe({
        next: (created) => {
          this.soutenances.update((list) => [...list, created]);
          this.formLoading.set(false);
          this.cancelForm();
          this.showToast('Soutenance creee avec succes.', 'success');
        },
        error: (err: HttpErrorResponse) => {
          this.formLoading.set(false);
          this.formError.set(this.extractConflictMessage(err));
        },
      });
    }
  }

  openDeleteModal(soutenance: Soutenance): void {
    this.pendingDelete = soutenance;
    this.deleteModal.set({
      title: 'Supprimer la soutenance',
      message: `Etes-vous sur de vouloir supprimer la soutenance de ${soutenance.nomEtudiant} ?`,
      soutenance,
    });
  }

  closeDeleteModal(): void {
    this.deleteModal.set(null);
    this.pendingDelete = null;
  }

  confirmDeleteAction(): void {
    if (!this.pendingDelete) return;
    const soutenance = this.pendingDelete;
    this.deleteModal.set(null);
    this.processingIds.add(soutenance.id);

    this.soutenanceService.deleteSoutenance(soutenance.id).subscribe({
      next: () => {
        this.soutenances.update((list) => list.filter((s) => s.id !== soutenance.id));
        this.processingIds.delete(soutenance.id);
        this.pendingDelete = null;
        this.showToast('Soutenance supprimee.', 'success');
      },
      error: (err: HttpErrorResponse) => {
        this.processingIds.delete(soutenance.id);
        this.pendingDelete = null;
        this.deleteModal.set({
          title: 'Suppression impossible',
          message: `Impossible de supprimer la soutenance de ${soutenance.nomEtudiant}.`,
          conflictError: err.error?.message ?? 'Une erreur est survenue. Veuillez reessayer.',
        });
      },
    });
  }

  isProcessing(id: number): boolean {
    return this.processingIds.has(id);
  }

  typeLabel(type: TypeSoutenance): string {
    return type === 'TECHNIQUE' ? 'Technique' : 'Finale';
  }

  enseignantLabel(enseignant: EnseignantDetail): string {
    return `${enseignant.prenom} ${enseignant.nom}`;
  }

  private extractConflictMessage(err: HttpErrorResponse): string {
    if (err.status === 409) return err.error?.message ?? 'Conflit detecte : verifiez la salle et les disponibilites du jury.';
    if (err.status === 403) return 'Vous n\'etes pas autorise a effectuer cette action.';
    return 'Une erreur est survenue. Veuillez reessayer.';
  }

  private showToast(msg: string, type: 'success' | 'error'): void {
    this.toastMessage.set(msg);
    this.toastType.set(type);
    setTimeout(() => this.toastMessage.set(''), 4000);
  }
}
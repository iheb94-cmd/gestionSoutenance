import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormControl, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { EnseignantService, EnseignantDetail } from '../../core/services/enseignant.service';
import { AuthService } from '../../core/services/auth.service';

interface DeleteModalData {
  title: string;
  message: string;
  conflictError?: string;
  enseignant?: EnseignantDetail;
}

@Component({
  selector: 'app-enseignant-management',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './enseignant-management.component.html',
  styleUrls: ['./enseignant-management.component.css'],
})
export class EnseignantManagementComponent implements OnInit {
  private readonly enseignantService = inject(EnseignantService);
  private readonly authService = inject(AuthService);
  private readonly fb = inject(FormBuilder);
  private readonly platformId = inject(PLATFORM_ID);

  enseignants = signal<EnseignantDetail[]>([]);
  loading = signal(false);
  errorMessage = signal('');
  showCreateForm = signal(false);
  editingId = signal<number | null>(null);
  createLoading = signal(false);
  createError = signal('');
  editError = signal('');
  toastMessage = signal('');
  toastType = signal<'success' | 'error'>('success');
  deleteModal = signal<DeleteModalData | null>(null);

  private processingIds = new Set<number>();
  private pendingDelete: EnseignantDetail | null = null;

  createForm = this.fb.group({
    nom: ['', [Validators.required, Validators.maxLength(100)]],
    prenom: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
  });

  editForm = this.fb.group({
    nom: ['', [Validators.required, Validators.maxLength(100)]],
    prenom: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
  });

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
        this.enseignants.set(data);
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger les enseignants. Veuillez reessayer.');
        this.loading.set(false);
      },
    });
  }

  toggleCreateForm(): void {
    this.showCreateForm.update((v) => !v);
    if (!this.showCreateForm()) {
      this.createForm.reset();
      this.createError.set('');
    }
  }

  submitCreate(): void {
    if (this.createForm.invalid) {
      this.createForm.markAllAsTouched();
      return;
    }
    this.createLoading.set(true);
    this.createError.set('');
    const { nom, prenom, email, password } = this.createForm.value;

    this.enseignantService.createEnseignant({
      nom: nom!,
      prenom: prenom!,
      email: email!,
      password: password!,
      departementId: null,
    }).subscribe({
      next: (created) => {
        this.enseignants.update((list) => [...list, created]);
        this.createForm.reset();
        this.showCreateForm.set(false);
        this.createLoading.set(false);
        this.showToast('Enseignant cree avec succes.', 'success');
      },
      error: (err: HttpErrorResponse) => {
        this.createLoading.set(false);
        this.createError.set(
          err.status === 409
            ? err.error?.message ?? 'Un enseignant avec cet email existe deja.'
            : 'Une erreur est survenue. Veuillez reessayer.'
        );
      },
    });
  }

  startEdit(enseignant: EnseignantDetail): void {
    this.editingId.set(enseignant.id);
    this.editError.set('');
    this.editForm.setValue({ nom: enseignant.nom, prenom: enseignant.prenom, email: enseignant.email });
  }

  cancelEdit(): void {
    this.editingId.set(null);
    this.editError.set('');
    this.editForm.reset();
  }

  saveEdit(enseignant: EnseignantDetail): void {
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      return;
    }
    this.processingIds.add(enseignant.id);
    this.editError.set('');
    const { nom, prenom, email } = this.editForm.value;

    this.enseignantService.updateEnseignant(enseignant.id, { nom: nom!, prenom: prenom!, email: email! }).subscribe({
      next: (updated) => {
        this.enseignants.update((list) => list.map((e) => (e.id === updated.id ? updated : e)));
        this.processingIds.delete(enseignant.id);
        this.editingId.set(null);
        this.showToast('Enseignant mis a jour.', 'success');
      },
      error: (err: HttpErrorResponse) => {
        this.processingIds.delete(enseignant.id);
        this.editError.set(
          err.status === 409
            ? err.error?.message ?? 'Un enseignant avec cet email existe deja.'
            : 'Une erreur est survenue. Veuillez reessayer.'
        );
      },
    });
  }

  openDeleteModal(enseignant: EnseignantDetail): void {
    this.pendingDelete = enseignant;
    this.deleteModal.set({
      title: 'Supprimer l\'enseignant',
      message: `Etes-vous sur de vouloir supprimer ${enseignant.prenom} ${enseignant.nom} ?`,
      enseignant,
    });
  }

  closeDeleteModal(): void {
    this.deleteModal.set(null);
    this.pendingDelete = null;
  }

  confirmDeleteAction(): void {
    if (!this.pendingDelete) return;
    const enseignant = this.pendingDelete;
    this.deleteModal.set(null);
    this.processingIds.add(enseignant.id);

    this.enseignantService.deleteEnseignant(enseignant.id).subscribe({
      next: () => {
        this.enseignants.update((list) => list.filter((e) => e.id !== enseignant.id));
        this.processingIds.delete(enseignant.id);
        this.pendingDelete = null;
        this.showToast('Enseignant supprime.', 'success');
      },
      error: (err: HttpErrorResponse) => {
        this.processingIds.delete(enseignant.id);
        this.pendingDelete = null;
        if (err.status === 409) {
          this.deleteModal.set({
            title: 'Suppression impossible',
            message: `Impossible de supprimer ${enseignant.prenom} ${enseignant.nom}.`,
            conflictError: err.error?.message ?? 'Cet enseignant encadre des etudiants ou participe a des soutenances planifiees.',
          });
        } else {
          this.showToast('Une erreur est survenue. Veuillez reessayer.', 'error');
        }
      },
    });
  }

  isProcessing(id: number): boolean {
    return this.processingIds.has(id);
  }

  isEditing(id: number): boolean {
    return this.editingId() === id;
  }

  private showToast(msg: string, type: 'success' | 'error'): void {
    this.toastMessage.set(msg);
    this.toastType.set(type);
    setTimeout(() => this.toastMessage.set(''), 4000);
  }
}
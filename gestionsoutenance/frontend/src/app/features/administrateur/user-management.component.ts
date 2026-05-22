import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { UserService } from '../../core/services/user.service';
import { User } from '../../core/models';
import { ConfirmDeleteDialogComponent, ConfirmDeleteDialogData } from '../chef-departement/confirm-delete-dialog.component';

/**
 * Full CRUD management for Enseignant and Chef_Département users.
 * Material removed from template; MatDialog + MatSnackBar kept in TS
 * since ConfirmDeleteDialogComponent depends on them.
 */
@Component({
  selector: 'app-user-management',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatDialogModule,
    MatSnackBarModule,
  ],
  templateUrl: './user-management.component.html',
  styleUrls: ['./user-management.component.css'],
})
export class UserManagementComponent implements OnInit {
  private readonly userService  = inject(UserService);
  private readonly dialog       = inject(MatDialog);
  private readonly snackBar     = inject(MatSnackBar);
  private readonly fb           = inject(FormBuilder);
  private readonly platformId   = inject(PLATFORM_ID);

  users          = signal<User[]>([]);
  loading        = signal(false);
  errorMessage   = signal('');

  /** ID of the row currently being edited (null = no row in edit mode) */
  editingId: number | null = null;

  /** Whether the create form panel is visible */
  showCreateForm = false;

  /** IDs currently being saved/deleted */
  processingIds = new Set<number>();

  readonly roleOptions: { value: 'TEACHER' | 'CHEF_DEPT'; label: string }[] = [
    { value: 'TEACHER',   label: 'Enseignant' },
    { value: 'CHEF_DEPT', label: 'Chef de Département' },
  ];

  // ── Create form ──────────────────────────────────────────────────────────
  createForm = this.fb.group({
    nom:          ['', [Validators.required, Validators.maxLength(100)]],
    prenom:       ['', [Validators.required, Validators.maxLength(100)]],
    email:        ['', [Validators.required, Validators.email]],
    password:     ['', [Validators.required, Validators.minLength(8)]],
    role:         ['TEACHER' as 'TEACHER' | 'CHEF_DEPT', Validators.required],
    departementId:[null as number | null],
  });
  createError   = '';
  createLoading = false;

  // ── Edit form (one active at a time) ─────────────────────────────────────
  editForm = this.fb.group({
    nom:    ['', [Validators.required, Validators.maxLength(100)]],
    prenom: ['', [Validators.required, Validators.maxLength(100)]],
    email:  ['', [Validators.required, Validators.email]],
  });
  editError = '';

  ngOnInit(): void {
    if (isPlatformBrowser(this.platformId)) {
      this.loadUsers();
    }
  }

  loadUsers(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.userService.getUsers().subscribe({
      next: (data) => {
        this.users.set(
          (data ?? []).filter((u) => u.role === 'TEACHER' || u.role === 'CHEF_DEPT')
        );
        this.loading.set(false);
      },
      error: () => {
        this.errorMessage.set('Impossible de charger les utilisateurs. Veuillez réessayer.');
        this.loading.set(false);
      },
    });
  }

  // ── Create ────────────────────────────────────────────────────────────────

  toggleCreateForm(): void {
    this.showCreateForm = !this.showCreateForm;
    if (!this.showCreateForm) {
      this.createForm.reset({ role: 'TEACHER' });
      this.createError = '';
    }
  }

  submitCreate(): void {
    if (this.createForm.invalid) {
      this.createForm.markAllAsTouched();
      return;
    }
    this.createLoading = true;
    this.createError   = '';

    const { nom, prenom, email, password, role, departementId } = this.createForm.value;
    const request = {
      nom:          nom!,
      prenom:       prenom!,
      email:        email!,
      password:     password!,
      role:         role as 'TEACHER' | 'CHEF_DEPT',
      departementId: departementId ?? null,
    };

    const create$ =
      role === 'CHEF_DEPT'
        ? this.userService.createChefDepartement(request)
        : this.userService.createTeacher(request);

    create$.subscribe({
      next: (created) => {
        this.users.update((list) => [...list, created]);
        this.createForm.reset({ role: 'TEACHER' });
        this.showCreateForm = false;
        this.createLoading  = false;
        this.snackBar.open('Utilisateur créé avec succès.', 'Fermer', { duration: 3000 });
      },
      error: (err: HttpErrorResponse) => {
        this.createLoading = false;
        this.createError   =
          err.status === 409
            ? (err.error?.message ?? 'Un utilisateur avec cet email existe déjà.')
            : 'Une erreur est survenue. Veuillez réessayer.';
      },
    });
  }

  // ── Edit ──────────────────────────────────────────────────────────────────

  startEdit(user: User): void {
    this.editingId = user.id;
    this.editError = '';
    this.editForm.setValue({ nom: user.nom, prenom: user.prenom, email: user.email });
  }

  cancelEdit(): void {
    this.editingId = null;
    this.editError = '';
    this.editForm.reset();
  }

  saveEdit(user: User): void {
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      return;
    }
    this.processingIds.add(user.id);
    this.editError = '';

    const { nom, prenom, email } = this.editForm.value;

    this.userService
      .updateUser(user.id, { nom: nom!, prenom: prenom!, email: email! })
      .subscribe({
        next: (updated) => {
          this.users.update((list) => list.map((u) => (u.id === updated.id ? updated : u)));
          this.processingIds.delete(user.id);
          this.editingId = null;
          this.snackBar.open('Utilisateur mis à jour.', 'Fermer', { duration: 3000 });
        },
        error: (err: HttpErrorResponse) => {
          this.processingIds.delete(user.id);
          this.editError =
            err.status === 409
              ? (err.error?.message ?? 'Un utilisateur avec cet email existe déjà.')
              : 'Une erreur est survenue. Veuillez réessayer.';
        },
      });
  }

  // ── Delete ────────────────────────────────────────────────────────────────

  confirmDelete(user: User): void {
    const dialogRef = this.dialog.open<
      ConfirmDeleteDialogComponent,
      ConfirmDeleteDialogData,
      boolean
    >(ConfirmDeleteDialogComponent, {
      width: '420px',
      data: {
        title:   "Supprimer l'utilisateur",
        message: `Êtes-vous sûr de vouloir supprimer ${user.prenom} ${user.nom} ?`,
      },
    });

    dialogRef.afterClosed().subscribe((confirmed) => {
      if (confirmed) {
        this.deleteUser(user);
      }
    });
  }

  private deleteUser(user: User): void {
    this.processingIds.add(user.id);
    this.userService.deleteUser(user.id).subscribe({
      next: () => {
        this.users.update((list) => list.filter((u) => u.id !== user.id));
        this.processingIds.delete(user.id);
        this.snackBar.open('Utilisateur supprimé.', 'Fermer', { duration: 3000 });
      },
      error: (err: HttpErrorResponse) => {
        this.processingIds.delete(user.id);
        if (err.status === 409) {
          this.dialog.open<ConfirmDeleteDialogComponent, ConfirmDeleteDialogData>(
            ConfirmDeleteDialogComponent,
            {
              width: '420px',
              data: {
                title:         'Suppression impossible',
                message:       `Impossible de supprimer ${user.prenom} ${user.nom}.`,
                conflictError:
                  err.error?.message ??
                  'Cet utilisateur encadre des étudiants ou participe à des soutenances planifiées.',
              },
            }
          );
        } else {
          this.snackBar.open('Une erreur est survenue. Veuillez réessayer.', 'Fermer', {
            duration: 5000,
            panelClass: 'snack-error',
          });
        }
      },
    });
  }

  // ── Helpers ───────────────────────────────────────────────────────────────

  isProcessing(id: number): boolean { return this.processingIds.has(id); }
  isEditing(id: number):    boolean { return this.editingId === id; }

  getRoleLabel(role: string): string {
    switch (role) {
      case 'TEACHER':   return 'Enseignant';
      case 'CHEF_DEPT': return 'Chef de Département';
      default:          return role;
    }
  }
}
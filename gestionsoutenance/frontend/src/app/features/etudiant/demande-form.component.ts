import { Component, OnInit, inject, PLATFORM_ID, signal } from '@angular/core';
import { isPlatformBrowser, CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators, AbstractControl, ValidationErrors } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { DemandeService } from '../../core/services/demande.service';
import { EnseignantDetail, EnseignantService } from '../../core/services/enseignant.service';

const MAX_FILE_SIZE_BYTES = 2 * 1024 * 1024;
const ALLOWED_MIME_TYPES = ['image/jpeg', 'image/png'];

function photoValidator(control: AbstractControl): ValidationErrors | null {
  const file = control.value as File | null;
  if (!file) return null;
  if (!ALLOWED_MIME_TYPES.includes(file.type)) {
    return { invalidType: 'Le fichier doit etre au format JPEG ou PNG.' };
  }
  if (file.size > MAX_FILE_SIZE_BYTES) {
    return { tooLarge: 'Le fichier ne doit pas depasser 2 Mo.' };
  }
  return null;
}

@Component({
  selector: 'app-demande-form',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterModule,
  ],
  templateUrl: './demande-form.component.html',
  styleUrls: ['./demande-form.component.css'],
})
export class DemandeFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly demandeService = inject(DemandeService);
  private readonly enseignantService = inject(EnseignantService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly platformId = inject(PLATFORM_ID);

  enseignants = signal<EnseignantDetail[]>([]);
  submitting = signal(false);
  conflictMessage = signal('');
  generalError = signal('');
  selectedFileName = signal('');

  form = this.fb.group({
    enseignantId: ['' as string | number, Validators.required],
    nomBinome1: ['', Validators.required],
    nomBinome2: [''],
    titreProjet: ['', [Validators.required, Validators.maxLength(500)]],
    descriptionProjet: [''],
    photo: [null as File | null, photoValidator],
  });

  ngOnInit(): void {
    this.route.queryParams.subscribe((params) => {
      if (params['enseignantId']) {
        this.form.patchValue({ enseignantId: params['enseignantId'] });
      }
    });

    if (isPlatformBrowser(this.platformId)) {
      this.enseignantService.getEnseignants().subscribe({
        next: (data) => this.enseignants.set(data),
        error: () => this.generalError.set('Impossible de charger la liste des enseignants.'),
      });
    }
  }

  onFileChange(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    this.selectedFileName.set(file ? file.name : '');
    this.form.patchValue({ photo: file });
    this.form.get('photo')?.markAsTouched();
    this.form.get('photo')?.updateValueAndValidity();
  }

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.conflictMessage.set('');
    this.generalError.set('');

    const raw = this.form.getRawValue();
    const request = {
      enseignantId: Number(raw.enseignantId),
      nomBinome1: raw.nomBinome1 ?? '',
      nomBinome2: raw.nomBinome2 || undefined,
      titreProjet: raw.titreProjet ?? '',
      descriptionProjet: raw.descriptionProjet || undefined,
      photoUrl: undefined as string | undefined,
    };

    this.demandeService.submitDemande(request).subscribe({
      next: () => {
        this.submitting.set(false);
        this.form.reset();
        this.selectedFileName.set('');
        setTimeout(() => void this.router.navigate(['/etudiant/statut']), 1500);
      },
      error: (err: HttpErrorResponse) => {
        this.submitting.set(false);
        if (err.status === 409) {
          this.conflictMessage.set(
            (err.error as { message?: string })?.message ??
            'Conflit : vous avez deja une demande active ou le quota de cet enseignant est atteint.'
          );
        } else {
          this.generalError.set('Une erreur est survenue. Veuillez reessayer.');
        }
      },
    });
  }
}




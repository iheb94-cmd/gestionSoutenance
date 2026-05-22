import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { AuthService, RegisterRequest } from '../../core/services/auth.service';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterModule,
  ],
  templateUrl: './register.component.html',
  styleUrl: './register.component.css',
})
export class RegisterComponent {
  private readonly fb          = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router      = inject(Router);

  readonly form = this.fb.nonNullable.group({
    nom:        ['', Validators.required],
    prenom:     ['', Validators.required],
    email:      ['', [Validators.required, Validators.email]],
    password:   ['', [Validators.required, Validators.minLength(8)]],
    filiere:    [''],
    anneeEtude: [null as number | null],
  });

  readonly loading      = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly hidePassword = signal(true);

  readonly filieres = [
    'Informatique',
    'Génie Logiciel',
    'Réseaux et Télécommunications',
    'Intelligence Artificielle',
    'Systèmes Embarqués',
    'Autre',
  ];

  readonly annees = [1, 2, 3, 4, 5];

  onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);

    const raw = this.form.getRawValue();
    const payload: RegisterRequest = {
      nom:        raw.nom,
      prenom:     raw.prenom,
      email:      raw.email,
      password:   raw.password,
      filiere:    raw.filiere || undefined,
      anneeEtude: raw.anneeEtude ?? undefined,
    };

    this.authService.register(payload).subscribe({
      next: () => {
        this.loading.set(false);
        this.router.navigateByUrl('/login');
      },
      error: (err) => {
        this.loading.set(false);
        if (err?.status === 409) {
          this.errorMessage.set('Cette adresse e-mail est déjà utilisée.');
        } else if (err?.status === 403) {
          this.errorMessage.set("L'inscription est réservée aux étudiants.");
        } else if (err?.status === 400 && err?.error?.fieldErrors) {
          const fields = Object.keys(err.error.fieldErrors).join(', ');
          this.errorMessage.set(`Champs invalides : ${fields}`);
        } else {
          this.errorMessage.set('Une erreur est survenue. Veuillez réessayer.');
        }
      },
    });
  }

  togglePasswordVisibility(): void {
    this.hidePassword.update((v) => !v);
  }
}
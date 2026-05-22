import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { User } from '../models';
import { DemandeEncadrement } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

export interface EnseignantDetail extends User {
  nbEtudiantsEncadres: number;
}

export interface EnseignantDetailResponse {
  enseignant: EnseignantDetail;
  etudiantsEncadres: DemandeEncadrement[];
}

export interface CreateTeacherRequest {
  nom: string;
  prenom: string;
  email: string;
  password: string;
  departementId?: number | null;
}

export interface UpdateTeacherRequest {
  nom: string;
  prenom: string;
  email: string;
}

@Injectable({ providedIn: 'root' })
export class EnseignantService {
  private readonly http = inject(HttpClient);

  /**
   * Returns the list of available teachers (quota < 5).
   * GET /api/v1/enseignants
   */
  getEnseignants(): Observable<EnseignantDetail[]> {
    return this.http.get<EnseignantDetail[]>(`${API_BASE}/enseignants`);
  }

  /**
   * Returns the teacher detail with their encadred students (accepted demandes).
   * GET /api/v1/enseignants/{id}/etudiants
   */
  getEtudiantsEncadres(id: number): Observable<EnseignantDetailResponse> {
    return this.http.get<EnseignantDetailResponse>(`${API_BASE}/enseignants/${id}/etudiants`);
  }

  /**
   * Creates a new teacher in the chef's department.
   * POST /api/v1/enseignants
   * May return 409 if email already exists.
   */
  createEnseignant(request: CreateTeacherRequest): Observable<EnseignantDetail> {
    return this.http
      .post<EnseignantDetail>(`${API_BASE}/enseignants`, request)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Updates an existing teacher's information.
   * PUT /api/v1/enseignants/{id}
   */
  updateEnseignant(id: number, request: UpdateTeacherRequest): Observable<EnseignantDetail> {
    return this.http
      .put<EnseignantDetail>(`${API_BASE}/enseignants/${id}`, request)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Deletes a teacher by ID.
   * DELETE /api/v1/enseignants/{id}
   * May return 409 if teacher has active encadrements or planned soutenances.
   */
  deleteEnseignant(id: number): Observable<void> {
    return this.http
      .delete<void>(`${API_BASE}/enseignants/${id}`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }
}

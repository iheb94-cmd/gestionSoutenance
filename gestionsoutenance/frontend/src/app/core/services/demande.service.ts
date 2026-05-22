import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { DemandeEncadrement, DemandeEncadrementRequest } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

export interface ConflictError {
  status: number;
  message: string;
}

@Injectable({ providedIn: 'root' })
export class DemandeService {
  private readonly http = inject(HttpClient);

  /**
   * Returns the current user's demande(s).
   * For a TEACHER, returns all demandes addressed to them.
   * For a STUDENT, returns their own demande(s).
   * GET /api/v1/demandes
   */
  getDemandes(): Observable<DemandeEncadrement[]> {
    return this.http.get<DemandeEncadrement[]>(`${API_BASE}/demandes`);
  }

  /**
   * Submits a new demande d'encadrement.
   * POST /api/v1/demandes
   * May return 409 if quota exceeded or active demande already exists.
   */
  submitDemande(request: DemandeEncadrementRequest): Observable<DemandeEncadrement> {
    return this.http
      .post<DemandeEncadrement>(`${API_BASE}/demandes`, request)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Accept a pending demande (teacher action).
   * PATCH /api/v1/demandes/{id}/accepter
   */
  accepterDemande(id: number): Observable<DemandeEncadrement> {
    return this.http
      .patch<DemandeEncadrement>(`${API_BASE}/demandes/${id}/accepter`, {})
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Refuse a pending demande (teacher action).
   * PATCH /api/v1/demandes/{id}/refuser
   */
  refuserDemande(id: number): Observable<DemandeEncadrement> {
    return this.http
      .patch<DemandeEncadrement>(`${API_BASE}/demandes/${id}/refuser`, {})
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }
}

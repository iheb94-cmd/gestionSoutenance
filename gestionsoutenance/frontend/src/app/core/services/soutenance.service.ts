import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { Soutenance } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

export interface CreateSoutenanceRequest {
  type: 'TECHNIQUE' | 'FINALE';
  demandeId: number;
  date: string;       // YYYY-MM-DD
  heureDebut: string; // HH:mm
  heureFin: string;   // HH:mm
  salle: string;
  rapporteurId: number;
  presidentJuryId: number;
}

export interface UpdateSoutenanceRequest {
  type?: 'TECHNIQUE' | 'FINALE';
  date?: string;
  heureDebut?: string;
  heureFin?: string;
  salle?: string;
  rapporteurId?: number;
  presidentJuryId?: number;
}

@Injectable({ providedIn: 'root' })
export class SoutenanceService {
  private readonly http = inject(HttpClient);

  /**
   * Returns the list of soutenances, optionally filtered by date.
   * GET /api/v1/soutenances[?date=YYYY-MM-DD]
   */
  getSoutenances(dateFilter?: string): Observable<Soutenance[]> {
    let params = new HttpParams();
    if (dateFilter) {
      params = params.set('date', dateFilter);
    }
    return this.http.get<Soutenance[]>(`${API_BASE}/soutenances`, { params });
  }

  /**
   * Returns a single soutenance by ID.
   * GET /api/v1/soutenances/{id}
   */
  getSoutenance(id: number): Observable<Soutenance> {
    return this.http.get<Soutenance>(`${API_BASE}/soutenances/${id}`);
  }

  /**
   * Creates a new soutenance (CHEF_DEPT only).
   * POST /api/v1/soutenances
   * May return 409 for room or jury conflicts.
   */
  createSoutenance(request: CreateSoutenanceRequest): Observable<Soutenance> {
    return this.http
      .post<Soutenance>(`${API_BASE}/soutenances`, request)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Updates an existing soutenance (CHEF_DEPT only).
   * PUT /api/v1/soutenances/{id}
   * May return 409 for room or jury conflicts.
   */
  updateSoutenance(id: number, request: UpdateSoutenanceRequest): Observable<Soutenance> {
    return this.http
      .put<Soutenance>(`${API_BASE}/soutenances/${id}`, request)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Deletes a soutenance by ID (CHEF_DEPT, ADMIN).
   * DELETE /api/v1/soutenances/{id}
   */
  deleteSoutenance(id: number): Observable<void> {
    return this.http
      .delete<void>(`${API_BASE}/soutenances/${id}`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }
}

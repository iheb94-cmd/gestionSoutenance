import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { StatsDepartement } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

/**
 * Service for ADMIN-only statistics endpoints.
 *
 * Endpoints:
 *   GET /api/v1/stats                    — all departments (ADMIN)
 *   GET /api/v1/stats/departements/{id}  — single department (ADMIN, CHEF_DEPT)
 */
@Injectable({ providedIn: 'root' })
export class StatistiquesService {
  private readonly http = inject(HttpClient);

  /**
   * Returns statistics for all departments.
   * GET /api/v1/stats
   */
  getAllStats(): Observable<StatsDepartement[]> {
    return this.http
      .get<StatsDepartement[]>(`${API_BASE}/stats`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Returns statistics for a single department.
   * GET /api/v1/stats/departements/{id}
   */
  getStatsByDepartement(id: number): Observable<StatsDepartement> {
    return this.http
      .get<StatsDepartement>(`${API_BASE}/stats/departements/${id}`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }
}

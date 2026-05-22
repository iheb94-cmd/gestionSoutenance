import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { User } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

export interface CreateUserRequest {
  nom: string;
  prenom: string;
  email: string;
  password: string;
  role: 'TEACHER' | 'CHEF_DEPT';
  departementId?: number | null;
}

export interface UpdateUserRequest {
  nom: string;
  prenom: string;
  email: string;
}

@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly http = inject(HttpClient);

  getUsers(): Observable<User[]> {
    return this.http
      .get<User[]>(`${API_BASE}/users`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  getUserById(id: number): Observable<User> {
    return this.http
      .get<User>(`${API_BASE}/users/${id}`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Creates a new teacher account.
   * POST /api/v1/enseignants
   */
  createTeacher(request: CreateUserRequest): Observable<User> {
    const payload = {
      nom: request.nom,
      prenom: request.prenom,
      email: request.email,
      password: request.password,
      departementId: request.departementId ?? null,
    };
    return this.http
      .post<User>(`${API_BASE}/enseignants`, payload)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  /**
   * Creates a new Chef_Département account.
   * POST /api/v1/enseignants  ← مش /users
   */
  createChefDepartement(request: CreateUserRequest): Observable<User> {
    const payload = {
      nom: request.nom,
      prenom: request.prenom,
      email: request.email,
      password: request.password,
      departementId: request.departementId ?? null,
    };
    return this.http
      .post<User>(`${API_BASE}/enseignants`, payload)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  updateUser(id: number, request: UpdateUserRequest): Observable<User> {
    return this.http
      .put<User>(`${API_BASE}/users/${id}`, request)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }

  deleteUser(id: number): Observable<void> {
    return this.http
      .delete<void>(`${API_BASE}/users/${id}`)
      .pipe(catchError((err: HttpErrorResponse) => throwError(() => err)));
  }
}
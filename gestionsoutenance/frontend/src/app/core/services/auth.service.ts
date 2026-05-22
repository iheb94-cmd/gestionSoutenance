import { Injectable, Inject, PLATFORM_ID } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, tap } from 'rxjs';
import { AuthResponse, Role, User } from '../models';
import { isPlatformBrowser } from '@angular/common';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  nom: string;
  prenom: string;
  email: string;
  password: string;
  filiere?: string;
  anneeEtude?: number;
}

const API_BASE = 'http://localhost:8081/api/v1';
const TOKEN_KEY = 'token';

@Injectable({ providedIn: 'root' })
export class AuthService {

  private readonly currentUserSubject =
    new BehaviorSubject<User | null>(null);

  readonly currentUser$: Observable<User | null> =
    this.currentUserSubject.asObservable();

  // ← getter mzid
  get currentUserSnapshot(): User | null {
    return this.currentUserSubject.value;
  }

  constructor(
    private readonly http: HttpClient,
    @Inject(PLATFORM_ID) private platformId: Object
  ) {
    if (isPlatformBrowser(this.platformId)) {
      this.currentUserSubject.next(this.loadUserFromToken());
    }
  }

  // ---------------- LOGIN ----------------
  login(email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${API_BASE}/auth/login`, { email, password } satisfies LoginRequest)
      .pipe(
        tap((response) => {
          if (isPlatformBrowser(this.platformId)) {
            localStorage.setItem(TOKEN_KEY, response.token);
          }
          this.currentUserSubject.next(this.buildUserFromResponse(response));
        })
      );
  }

  // ---------------- REGISTER ----------------
  register(data: RegisterRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${API_BASE}/auth/register`, data).pipe(
      tap((response) => {
        if (isPlatformBrowser(this.platformId)) {
          localStorage.setItem(TOKEN_KEY, response.token);
        }
        this.currentUserSubject.next(this.buildUserFromResponse(response));
      })
    );
  }

  // ---------------- LOGOUT ----------------
  logout(): void {
    if (isPlatformBrowser(this.platformId)) {
      localStorage.removeItem(TOKEN_KEY);
    }
    this.currentUserSubject.next(null);
  }

  // ---------------- TOKEN ----------------
  getToken(): string | null {
    if (!isPlatformBrowser(this.platformId)) return null;
    return localStorage.getItem(TOKEN_KEY);
  }

  // ---------------- ROLE ----------------
  getRole(): Role | null {
    const payload = this.decodePayload();
    return payload ? (payload['role'] as Role) : null;
  }

  // ---------------- USER ID ----------------
  getUserId(): number | null {
    const payload = this.decodePayload();
    return payload ? (payload['userId'] as number) : null;
  }

  // ---------------- AUTH CHECK ----------------
  isAuthenticated(): boolean {
    const token = this.getToken();
    if (!token) return false;

    const payload = this.decodePayload();
    if (!payload) return false;

    const expMs = (payload['exp'] as number) * 1000;
    return Date.now() < expMs;
  }

  // ---------------- PRIVATE HELPERS ----------------

  private decodePayload(): Record<string, unknown> | null {
    const token = this.getToken();
    if (!token) return null;

    const parts = token.split('.');
    if (parts.length !== 3) return null;

    try {
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      return JSON.parse(atob(base64)) as Record<string, unknown>;
    } catch {
      return null;
    }
  }

  private buildUserFromResponse(response: AuthResponse): User {
    return {
      id: response.userId,
      nom: '',
      prenom: '',
      email: this.decodeEmailFromToken(response.token) ?? '',
      role: response.role,
    };
  }

  private decodeEmailFromToken(token: string): string | null {
    const parts = token.split('.');
    if (parts.length !== 3) return null;

    try {
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const payload = JSON.parse(atob(base64)) as Record<string, unknown>;
      return (payload['sub'] as string) ?? null;
    } catch {
      return null;
    }
  }

  private loadUserFromToken(): User | null {
    if (!isPlatformBrowser(this.platformId)) return null;

    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return null;

    const parts = token.split('.');
    if (parts.length !== 3) return null;

    try {
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const payload = JSON.parse(atob(base64)) as Record<string, unknown>;

      const expMs = (payload['exp'] as number) * 1000;
      if (Date.now() >= expMs) {
        localStorage.removeItem(TOKEN_KEY);
        return null;
      }

      return {
        id: payload['userId'] as number,
        nom: '',
        prenom: '',
        email: (payload['sub'] as string) ?? '',
        role: payload['role'] as Role,
      };
    } catch {
      return null;
    }
  }
}
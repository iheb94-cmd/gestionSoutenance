import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';

import { AuthService } from './auth.service';
import { AuthResponse } from '../models';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Build a minimal JWT whose payload contains the given claims.
 * The signature segment is a dummy value — we only need the payload to be
 * decodable by the service's `decodePayload()` helper.
 */
function buildJwt(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
  return `${header}.${body}.dummy-signature`;
}

/** Future expiry (now + 24 h) in seconds. */
const futureExp = () => Math.floor(Date.now() / 1000) + 86400;

/** Past expiry (now − 1 h) in seconds. */
const pastExp = () => Math.floor(Date.now() / 1000) - 3600;

const API_BASE = 'http://localhost:8081/api/v1';

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    // Clear localStorage before each test to avoid state leakage
    localStorage.clear();

    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
        AuthService,
      ],
    });

    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  // -------------------------------------------------------------------------
  // login()
  // -------------------------------------------------------------------------

  describe('login()', () => {
    it('should POST to the login endpoint', () => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 1, expiresIn: 86400 };

      service.login('user@test.com', 'password123').subscribe();

      const req = httpMock.expectOne(`${API_BASE}/auth/login`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual({ email: 'user@test.com', password: 'password123' });
      req.flush(mockResponse);
    });

    it('should store the token in localStorage after a successful login', () => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 1, expiresIn: 86400 };

      const setItemSpy = spyOn(localStorage, 'setItem').and.callThrough();

      service.login('user@test.com', 'password123').subscribe();

      const req = httpMock.expectOne(`${API_BASE}/auth/login`);
      req.flush(mockResponse);

      expect(setItemSpy).toHaveBeenCalledWith('token', token);
      expect(localStorage.getItem('token')).toBe(token);
    });

    it('should update currentUser$ with the authenticated user after login', (done) => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 42, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 42, expiresIn: 86400 };

      service.login('user@test.com', 'password123').subscribe(() => {
        service.currentUser$.subscribe((user) => {
          expect(user).not.toBeNull();
          expect(user?.id).toBe(42);
          expect(user?.role).toBe('STUDENT');
          done();
        });
      });

      const req = httpMock.expectOne(`${API_BASE}/auth/login`);
      req.flush(mockResponse);
    });
  });

  // -------------------------------------------------------------------------
  // logout()
  // -------------------------------------------------------------------------

  describe('logout()', () => {
    it('should remove the token from localStorage', () => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      localStorage.setItem('token', token);

      const removeItemSpy = spyOn(localStorage, 'removeItem').and.callThrough();

      service.logout();

      expect(removeItemSpy).toHaveBeenCalledWith('token');
      expect(localStorage.getItem('token')).toBeNull();
    });

    it('should emit null on currentUser$ after logout', (done) => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 1, expiresIn: 86400 };

      // First log in so there is a user
      service.login('user@test.com', 'password123').subscribe(() => {
        service.logout();

        service.currentUser$.subscribe((user) => {
          expect(user).toBeNull();
          done();
        });
      });

      const req = httpMock.expectOne(`${API_BASE}/auth/login`);
      req.flush(mockResponse);
    });

    it('should be safe to call when no token is stored', () => {
      expect(() => service.logout()).not.toThrow();
      expect(localStorage.getItem('token')).toBeNull();
    });
  });

  // -------------------------------------------------------------------------
  // isAuthenticated()
  // -------------------------------------------------------------------------

  describe('isAuthenticated()', () => {
    it('should return false when no token is stored', () => {
      expect(service.isAuthenticated()).toBeFalse();
    });

    it('should return true when a valid non-expired token is stored', () => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      localStorage.setItem('token', token);

      expect(service.isAuthenticated()).toBeTrue();
    });

    it('should return false when the stored token is expired', () => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: pastExp() });
      localStorage.setItem('token', token);

      expect(service.isAuthenticated()).toBeFalse();
    });

    it('should return false when the stored token is malformed', () => {
      localStorage.setItem('token', 'not.a.valid.jwt.at.all');

      expect(service.isAuthenticated()).toBeFalse();
    });
  });

  // -------------------------------------------------------------------------
  // getToken()
  // -------------------------------------------------------------------------

  describe('getToken()', () => {
    it('should return null when no token is stored', () => {
      expect(service.getToken()).toBeNull();
    });

    it('should return the stored token', () => {
      const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      localStorage.setItem('token', token);

      expect(service.getToken()).toBe(token);
    });
  });

  // -------------------------------------------------------------------------
  // getRole() / getUserId()
  // -------------------------------------------------------------------------

  describe('getRole()', () => {
    it('should return null when no token is stored', () => {
      expect(service.getRole()).toBeNull();
    });

    it('should return the role encoded in the token', () => {
      const token = buildJwt({ sub: 'chef@test.com', role: 'CHEF_DEPT', userId: 5, exp: futureExp() });
      localStorage.setItem('token', token);

      expect(service.getRole()).toBe('CHEF_DEPT');
    });
  });

  describe('getUserId()', () => {
    it('should return null when no token is stored', () => {
      expect(service.getUserId()).toBeNull();
    });

    it('should return the userId encoded in the token', () => {
      const token = buildJwt({ sub: 'teacher@test.com', role: 'TEACHER', userId: 99, exp: futureExp() });
      localStorage.setItem('token', token);

      expect(service.getUserId()).toBe(99);
    });
  });

  // -------------------------------------------------------------------------
  // register()
  // -------------------------------------------------------------------------

  describe('register()', () => {
    it('should POST to the register endpoint and store the token', () => {
      const token = buildJwt({ sub: 'new@test.com', role: 'STUDENT', userId: 10, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 10, expiresIn: 86400 };

      const setItemSpy = spyOn(localStorage, 'setItem').and.callThrough();

      service
        .register({ nom: 'Doe', prenom: 'Jane', email: 'new@test.com', password: 'password123' })
        .subscribe();

      const req = httpMock.expectOne(`${API_BASE}/auth/register`);
      expect(req.request.method).toBe('POST');
      req.flush(mockResponse);

      expect(setItemSpy).toHaveBeenCalledWith('token', token);
    });
  });
});

import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';

import { UserService, CreateUserRequest, UpdateUserRequest } from './user.service';
import { User } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function mockUser(overrides: Partial<User> = {}): User {
  return {
    id: 1,
    nom: 'Dupont',
    prenom: 'Jean',
    email: 'jean.dupont@example.com',
    role: 'TEACHER',
    departementId: 5,
    nbEtudiantsEncadres: 2,
    ...overrides,
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('UserService', () => {
  let service: UserService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
        UserService,
      ],
    });

    service = TestBed.inject(UserService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  // -------------------------------------------------------------------------
  // getUsers()
  // -------------------------------------------------------------------------

  describe('getUsers()', () => {
    it('should make a GET request to /api/v1/users and return an array', () => {
      const mockData: User[] = [mockUser(), mockUser({ id: 2, email: 'marie@example.com' })];

      service.getUsers().subscribe((result) => {
        expect(result).toEqual(mockData);
        expect(result.length).toBe(2);
      });

      const req = httpMock.expectOne(`${API_BASE}/users`);
      expect(req.request.method).toBe('GET');
      req.flush(mockData);
    });

    it('should return an empty array when no users exist', () => {
      service.getUsers().subscribe((result) => {
        expect(result).toEqual([]);
      });

      const req = httpMock.expectOne(`${API_BASE}/users`);
      req.flush([]);
    });

    it('should propagate errors to the subscriber', () => {
      let capturedError: { status: number } | null = null;

      service.getUsers().subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/users`);
      req.flush({ status: 403, message: 'Accès refusé' }, { status: 403, statusText: 'Forbidden' });

      expect(capturedError!.status).toBe(403);
    });
  });

  // -------------------------------------------------------------------------
  // createTeacher()
  // -------------------------------------------------------------------------

  describe('createTeacher()', () => {
    it('should make a POST request to /api/v1/enseignants and return the created user', () => {
      const request: CreateUserRequest = {
        nom: 'Martin',
        prenom: 'Sophie',
        email: 'sophie.martin@example.com',
        password: 'password123',
        role: 'TEACHER',
        departementId: 5,
      };
      const created = mockUser({ id: 3, nom: 'Martin', prenom: 'Sophie', email: 'sophie.martin@example.com' });

      service.createTeacher(request).subscribe((result) => {
        expect(result).toEqual(created);
      });

      const req = httpMock.expectOne(`${API_BASE}/enseignants`);
      expect(req.request.method).toBe('POST');
      // createTeacher strips the role field and sends nom, prenom, email, password, departementId
      expect(req.request.body).toEqual({
        nom: request.nom,
        prenom: request.prenom,
        email: request.email,
        password: request.password,
        departementId: request.departementId,
      });
      req.flush(created);
    });

    it('should propagate a 409 error when email already exists', () => {
      const request: CreateUserRequest = {
        nom: 'Martin',
        prenom: 'Sophie',
        email: 'existing@example.com',
        password: 'password123',
        role: 'TEACHER',
      };

      let capturedError: { status: number } | null = null;

      service.createTeacher(request).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/enseignants`);
      req.flush(
        { status: 409, message: 'Email déjà utilisé' },
        { status: 409, statusText: 'Conflict' }
      );

      expect(capturedError!.status).toBe(409);
    });
  });

  // -------------------------------------------------------------------------
  // updateUser()
  // -------------------------------------------------------------------------

  describe('updateUser()', () => {
    it('should make a PUT request to /api/v1/users/{id} and return the updated user', () => {
      const updateRequest: UpdateUserRequest = {
        nom: 'Dupont',
        prenom: 'Jean-Pierre',
        email: 'jp.dupont@example.com',
      };
      const updated = mockUser({ prenom: 'Jean-Pierre', email: 'jp.dupont@example.com' });

      service.updateUser(1, updateRequest).subscribe((result) => {
        expect(result).toEqual(updated);
      });

      const req = httpMock.expectOne(`${API_BASE}/users/1`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual(updateRequest);
      req.flush(updated);
    });

    it('should propagate a 409 error when the new email already exists', () => {
      let capturedError: { status: number } | null = null;

      service.updateUser(1, { nom: 'X', prenom: 'Y', email: 'taken@example.com' }).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/users/1`);
      req.flush(
        { status: 409, message: 'Email déjà utilisé' },
        { status: 409, statusText: 'Conflict' }
      );

      expect(capturedError!.status).toBe(409);
    });
  });

  // -------------------------------------------------------------------------
  // deleteUser()
  // -------------------------------------------------------------------------

  describe('deleteUser()', () => {
    it('should make a DELETE request to /api/v1/users/{id}', () => {
      let completed = false;

      service.deleteUser(1).subscribe({
        next: () => { completed = true; },
        complete: () => { completed = true; },
      });

      const req = httpMock.expectOne(`${API_BASE}/users/1`);
      expect(req.request.method).toBe('DELETE');
      req.flush(null);

      expect(completed).toBeTrue();
    });

    it('should propagate a 409 error when the user has active constraints', () => {
      let capturedError: { status: number } | null = null;

      service.deleteUser(1).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/users/1`);
      req.flush(
        { status: 409, message: 'Enseignant encadre des étudiants' },
        { status: 409, statusText: 'Conflict' }
      );

      expect(capturedError!.status).toBe(409);
    });
  });
});

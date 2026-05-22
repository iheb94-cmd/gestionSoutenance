import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';

import { DemandeService } from './demande.service';
import { DemandeEncadrement, DemandeEncadrementRequest } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function mockDemande(overrides: Partial<DemandeEncadrement> = {}): DemandeEncadrement {
  return {
    id: 1,
    etudiantId: 10,
    enseignantId: 20,
    nomBinome1: 'Alice Dupont',
    titreProjet: 'Projet PFE',
    statut: 'EN_ATTENTE',
    createdAt: '2024-01-01T10:00:00',
    ...overrides,
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('DemandeService', () => {
  let service: DemandeService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
        DemandeService,
      ],
    });

    service = TestBed.inject(DemandeService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  // -------------------------------------------------------------------------
  // getDemandes()
  // -------------------------------------------------------------------------

  describe('getDemandes()', () => {
    it('should make a GET request to /api/v1/demandes', () => {
      const mockData: DemandeEncadrement[] = [mockDemande(), mockDemande({ id: 2 })];

      service.getDemandes().subscribe((result) => {
        expect(result).toEqual(mockData);
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes`);
      expect(req.request.method).toBe('GET');
      req.flush(mockData);
    });

    it('should return an empty array when no demandes exist', () => {
      service.getDemandes().subscribe((result) => {
        expect(result).toEqual([]);
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes`);
      req.flush([]);
    });
  });

  // -------------------------------------------------------------------------
  // submitDemande()
  // -------------------------------------------------------------------------

  describe('submitDemande()', () => {
    it('should make a POST request to /api/v1/demandes and return the created demande', () => {
      const request: DemandeEncadrementRequest = {
        enseignantId: 20,
        nomBinome1: 'Alice Dupont',
        titreProjet: 'Projet PFE',
      };
      const created = mockDemande();

      service.submitDemande(request).subscribe((result) => {
        expect(result).toEqual(created);
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(request);
      req.flush(created);
    });

    it('should propagate a 409 conflict error to the subscriber', () => {
      const request: DemandeEncadrementRequest = {
        enseignantId: 20,
        nomBinome1: 'Alice Dupont',
        titreProjet: 'Projet PFE',
      };

      let capturedError: { status: number } | null = null;

      service.submitDemande(request).subscribe({
        next: () => fail('Expected an error, not a success'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes`);
      req.flush({ status: 409, message: 'Quota atteint' }, { status: 409, statusText: 'Conflict' });

      expect(capturedError).not.toBeNull();
      expect(capturedError!.status).toBe(409);
    });
  });

  // -------------------------------------------------------------------------
  // accepterDemande()
  // -------------------------------------------------------------------------

  describe('accepterDemande()', () => {
    it('should make a PATCH request to /api/v1/demandes/{id}/accepter', () => {
      const updated = mockDemande({ statut: 'ACCEPTEE' });

      service.accepterDemande(1).subscribe((result) => {
        expect(result).toEqual(updated);
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes/1/accepter`);
      expect(req.request.method).toBe('PATCH');
      req.flush(updated);
    });

    it('should propagate a 409 error when teacher quota is reached', () => {
      let capturedError: { status: number } | null = null;

      service.accepterDemande(1).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes/1/accepter`);
      req.flush(
        { status: 409, message: 'Quota enseignant atteint' },
        { status: 409, statusText: 'Conflict' }
      );

      expect(capturedError!.status).toBe(409);
    });
  });

  // -------------------------------------------------------------------------
  // refuserDemande()
  // -------------------------------------------------------------------------

  describe('refuserDemande()', () => {
    it('should make a PATCH request to /api/v1/demandes/{id}/refuser', () => {
      const updated = mockDemande({ statut: 'REFUSEE' });

      service.refuserDemande(1).subscribe((result) => {
        expect(result).toEqual(updated);
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes/1/refuser`);
      expect(req.request.method).toBe('PATCH');
      req.flush(updated);
    });

    it('should propagate errors to the subscriber', () => {
      let capturedError: { status: number } | null = null;

      service.refuserDemande(99).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/demandes/99/refuser`);
      req.flush({ status: 404, message: 'Demande introuvable' }, { status: 404, statusText: 'Not Found' });

      expect(capturedError!.status).toBe(404);
    });
  });
});

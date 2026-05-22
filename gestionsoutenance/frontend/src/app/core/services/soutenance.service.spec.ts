import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';

import { SoutenanceService, CreateSoutenanceRequest, UpdateSoutenanceRequest } from './soutenance.service';
import { Soutenance } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function mockSoutenance(overrides: Partial<Soutenance> = {}): Soutenance {
  return {
    id: 1,
    type: 'FINALE',
    dateSoutenance: '2024-06-15',
    heureDebut: '09:00',
    heureFin: '10:00',
    salle: 'A101',
    nomEtudiant: 'Alice Dupont',
    titreProjet: 'Projet PFE',
    nomRapporteur: 'Prof. Martin',
    nomPresidentJury: 'Prof. Bernard',
    nomEncadrant: 'Prof. Leclerc',
    ...overrides,
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('SoutenanceService', () => {
  let service: SoutenanceService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
        SoutenanceService,
      ],
    });

    service = TestBed.inject(SoutenanceService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  // -------------------------------------------------------------------------
  // getSoutenances()
  // -------------------------------------------------------------------------

  describe('getSoutenances()', () => {
    it('should make a GET request to /api/v1/soutenances', () => {
      const mockData: Soutenance[] = [mockSoutenance(), mockSoutenance({ id: 2 })];

      service.getSoutenances().subscribe((result) => {
        expect(result).toEqual(mockData);
      });

      const req = httpMock.expectOne(`${API_BASE}/soutenances`);
      expect(req.request.method).toBe('GET');
      req.flush(mockData);
    });

    it('should append a date query parameter when dateFilter is provided', () => {
      service.getSoutenances('2024-06-15').subscribe();

      const req = httpMock.expectOne((r) => r.url === `${API_BASE}/soutenances`);
      expect(req.request.params.get('date')).toBe('2024-06-15');
      req.flush([]);
    });

    it('should return an empty array when no soutenances exist', () => {
      service.getSoutenances().subscribe((result) => {
        expect(result).toEqual([]);
      });

      const req = httpMock.expectOne(`${API_BASE}/soutenances`);
      req.flush([]);
    });
  });

  // -------------------------------------------------------------------------
  // createSoutenance()
  // -------------------------------------------------------------------------

  describe('createSoutenance()', () => {
    it('should make a POST request to /api/v1/soutenances and return the created soutenance', () => {
      const request: CreateSoutenanceRequest = {
        type: 'FINALE',
        demandeId: 5,
        date: '2024-06-15',
        heureDebut: '09:00',
        heureFin: '10:00',
        salle: 'A101',
        rapporteurId: 30,
        presidentJuryId: 31,
      };
      const created = mockSoutenance();

      service.createSoutenance(request).subscribe((result) => {
        expect(result).toEqual(created);
      });

      const req = httpMock.expectOne(`${API_BASE}/soutenances`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(request);
      req.flush(created);
    });

    it('should propagate a 409 conflict error (room conflict) to the subscriber', () => {
      const request: CreateSoutenanceRequest = {
        type: 'FINALE',
        demandeId: 5,
        date: '2024-06-15',
        heureDebut: '09:00',
        heureFin: '10:00',
        salle: 'A101',
        rapporteurId: 30,
        presidentJuryId: 31,
      };

      let capturedError: { status: number } | null = null;

      service.createSoutenance(request).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/soutenances`);
      req.flush(
        { status: 409, message: 'Conflit de salle' },
        { status: 409, statusText: 'Conflict' }
      );

      expect(capturedError!.status).toBe(409);
    });
  });

  // -------------------------------------------------------------------------
  // updateSoutenance()
  // -------------------------------------------------------------------------

  describe('updateSoutenance()', () => {
    it('should make a PUT request to /api/v1/soutenances/{id}', () => {
      const updateRequest: UpdateSoutenanceRequest = { salle: 'B202', date: '2024-06-20' };
      const updated = mockSoutenance({ salle: 'B202', dateSoutenance: '2024-06-20' });

      service.updateSoutenance(1, updateRequest).subscribe((result) => {
        expect(result).toEqual(updated);
      });

      const req = httpMock.expectOne(`${API_BASE}/soutenances/1`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual(updateRequest);
      req.flush(updated);
    });

    it('should propagate a 409 conflict error when updating causes a conflict', () => {
      let capturedError: { status: number } | null = null;

      service.updateSoutenance(1, { salle: 'A101' }).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/soutenances/1`);
      req.flush(
        { status: 409, message: 'Conflit de jury' },
        { status: 409, statusText: 'Conflict' }
      );

      expect(capturedError!.status).toBe(409);
    });
  });
});

import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideZonelessChangeDetection } from '@angular/core';

import { StatistiquesService } from './statistiques.service';
import { StatsDepartement } from '../models';

const API_BASE = 'http://localhost:8081/api/v1';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function mockStats(overrides: Partial<StatsDepartement> = {}): StatsDepartement {
  return {
    departementId: 1,
    nomDepartement: 'Informatique',
    nbEtudiants: 50,
    nbSoutenancesPlanifiees: 20,
    nbEnseignantsActifs: 10,
    tauxAcceptation: 0.75,
    ...overrides,
  };
}

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('StatistiquesService', () => {
  let service: StatistiquesService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
        StatistiquesService,
      ],
    });

    service = TestBed.inject(StatistiquesService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  // -------------------------------------------------------------------------
  // getAllStats()
  // -------------------------------------------------------------------------

  describe('getAllStats()', () => {
    it('should make a GET request to /api/v1/stats and return an array', () => {
      const mockData: StatsDepartement[] = [
        mockStats(),
        mockStats({ departementId: 2, nomDepartement: 'Génie Civil', tauxAcceptation: 0.5 }),
      ];

      service.getAllStats().subscribe((result) => {
        expect(result).toEqual(mockData);
        expect(result.length).toBe(2);
      });

      const req = httpMock.expectOne(`${API_BASE}/stats`);
      expect(req.request.method).toBe('GET');
      req.flush(mockData);
    });

    it('should return an empty array when no departments have data', () => {
      service.getAllStats().subscribe((result) => {
        expect(result).toEqual([]);
      });

      const req = httpMock.expectOne(`${API_BASE}/stats`);
      req.flush([]);
    });

    it('should propagate errors to the subscriber', () => {
      let capturedError: { status: number } | null = null;

      service.getAllStats().subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/stats`);
      req.flush({ status: 403, message: 'Accès refusé' }, { status: 403, statusText: 'Forbidden' });

      expect(capturedError!.status).toBe(403);
    });
  });

  // -------------------------------------------------------------------------
  // getStatsByDepartement()
  // -------------------------------------------------------------------------

  describe('getStatsByDepartement()', () => {
    it('should make a GET request to /api/v1/stats/departements/{id}', () => {
      const mockData = mockStats({ departementId: 3, nomDepartement: 'Électronique' });

      service.getStatsByDepartement(3).subscribe((result) => {
        expect(result).toEqual(mockData);
      });

      const req = httpMock.expectOne(`${API_BASE}/stats/departements/3`);
      expect(req.request.method).toBe('GET');
      req.flush(mockData);
    });

    it('should return tauxAcceptation of 0.0 for a department with no demandes', () => {
      const mockData = mockStats({ tauxAcceptation: 0.0 });

      service.getStatsByDepartement(1).subscribe((result) => {
        expect(result.tauxAcceptation).toBe(0.0);
      });

      const req = httpMock.expectOne(`${API_BASE}/stats/departements/1`);
      req.flush(mockData);
    });

    it('should propagate errors to the subscriber', () => {
      let capturedError: { status: number } | null = null;

      service.getStatsByDepartement(999).subscribe({
        next: () => fail('Expected an error'),
        error: (err) => {
          capturedError = err;
        },
      });

      const req = httpMock.expectOne(`${API_BASE}/stats/departements/999`);
      req.flush({ status: 404, message: 'Département introuvable' }, { status: 404, statusText: 'Not Found' });

      expect(capturedError!.status).toBe(404);
    });
  });
});

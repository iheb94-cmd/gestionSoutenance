import { TestBed } from '@angular/core/testing';
import { ComponentFixture } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { Observable, of, throwError } from 'rxjs';

import { StatsDashboardComponent } from './stats-dashboard.component';
import { StatistiquesService } from '../../core/services/statistiques.service';
import { StatsDepartement } from '../../core/models';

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

describe('StatsDashboardComponent', () => {
  let fixture: ComponentFixture<StatsDashboardComponent>;
  let component: StatsDashboardComponent;
  let statsServiceSpy: jasmine.SpyObj<StatistiquesService>;

  beforeEach(async () => {
    statsServiceSpy = jasmine.createSpyObj<StatistiquesService>('StatistiquesService', ['getAllStats']);

    await TestBed.configureTestingModule({
      imports: [StatsDashboardComponent, NoopAnimationsModule],
      providers: [
        provideZonelessChangeDetection(),
        { provide: StatistiquesService, useValue: statsServiceSpy },
      ],
    }).compileComponents();
  });

  // -------------------------------------------------------------------------
  // Loading state
  // -------------------------------------------------------------------------

  describe('loading state', () => {
    it('should show a loading spinner while data is being fetched', () => {
      // Use a never-resolving observable to keep loading=true
      statsServiceSpy.getAllStats.and.returnValue(new Observable(() => {}));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      expect(component.loading).toBeTrue();
      const compiled: HTMLElement = fixture.nativeElement;
      const spinner = compiled.querySelector('mat-spinner');
      expect(spinner).not.toBeNull();
    });

    it('should hide the loading spinner after data is loaded', () => {
      statsServiceSpy.getAllStats.and.returnValue(of([mockStats()]));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      expect(component.loading).toBeFalse();
    });
  });

  // -------------------------------------------------------------------------
  // Data rendering
  // -------------------------------------------------------------------------

  describe('data rendering', () => {
    beforeEach(() => {
      const data: StatsDepartement[] = [
        mockStats({ departementId: 1, nomDepartement: 'Informatique', nbEtudiants: 50 }),
        mockStats({ departementId: 2, nomDepartement: 'Génie Civil', nbEtudiants: 30, tauxAcceptation: 0.5 }),
      ];
      statsServiceSpy.getAllStats.and.returnValue(of(data));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('should render a table when data is loaded', () => {
      const compiled: HTMLElement = fixture.nativeElement;
      const table = compiled.querySelector('table');
      expect(table).not.toBeNull();
    });

    it('should render a row for each department', () => {
      expect(component.stats.length).toBe(2);
    });

    it('should include a summary row at the bottom of the table', () => {
      // tableData should have stats.length + 1 rows (departments + summary)
      expect(component.tableData.length).toBe(3); // 2 departments + 1 summary
    });

    it('should mark the last row as a summary row', () => {
      const lastRow = component.tableData[component.tableData.length - 1];
      expect(component.isSummaryRow(0, lastRow)).toBeTrue();
    });

    it('should compute the correct total nbEtudiants in the summary row', () => {
      const summaryRow = component.tableData[component.tableData.length - 1] as StatsDepartement;
      expect(summaryRow.nbEtudiants).toBe(80); // 50 + 30
    });

    it('should compute the correct total nbSoutenancesPlanifiees in the summary row', () => {
      const summaryRow = component.tableData[component.tableData.length - 1] as StatsDepartement;
      expect(summaryRow.nbSoutenancesPlanifiees).toBe(40); // 20 + 20
    });

    it('should compute the correct total nbEnseignantsActifs in the summary row', () => {
      const summaryRow = component.tableData[component.tableData.length - 1] as StatsDepartement;
      expect(summaryRow.nbEnseignantsActifs).toBe(20); // 10 + 10
    });
  });

  // -------------------------------------------------------------------------
  // tauxAcceptation formatting
  // -------------------------------------------------------------------------

  describe('formatTaux()', () => {
    beforeEach(() => {
      statsServiceSpy.getAllStats.and.returnValue(of([]));
      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();
    });

    it('should format 0.75 as "75.0 %"', () => {
      expect(component.formatTaux(0.75)).toBe('75.0 %');
    });

    it('should format 0.0 as "0.0 %"', () => {
      expect(component.formatTaux(0.0)).toBe('0.0 %');
    });

    it('should format 1.0 as "100.0 %"', () => {
      expect(component.formatTaux(1.0)).toBe('100.0 %');
    });

    it('should format 0.333 as "33.3 %"', () => {
      expect(component.formatTaux(0.333)).toBe('33.3 %');
    });

    it('should render tauxAcceptation as a percentage in the table', () => {
      const data: StatsDepartement[] = [mockStats({ tauxAcceptation: 0.75 })];
      statsServiceSpy.getAllStats.and.returnValue(of(data));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      const compiled: HTMLElement = fixture.nativeElement;
      expect(compiled.textContent).toContain('75.0 %');
    });
  });

  // -------------------------------------------------------------------------
  // Error state
  // -------------------------------------------------------------------------

  describe('error state', () => {
    it('should show an error message when the service fails', () => {
      statsServiceSpy.getAllStats.and.returnValue(throwError(() => new Error('Server error')));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      expect(component.errorMessage).toBeTruthy();
      expect(component.errorMessage).toBe(
        'Impossible de charger les statistiques. Veuillez réessayer.'
      );
    });

    it('should render the error message in the DOM when the service fails', () => {
      statsServiceSpy.getAllStats.and.returnValue(throwError(() => new Error('Server error')));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      const compiled: HTMLElement = fixture.nativeElement;
      expect(compiled.textContent).toContain('Impossible de charger les statistiques');
    });

    it('should not render the table when the service fails', () => {
      statsServiceSpy.getAllStats.and.returnValue(throwError(() => new Error('Server error')));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      const compiled: HTMLElement = fixture.nativeElement;
      const table = compiled.querySelector('table');
      expect(table).toBeNull();
    });

    it('should set loading to false after an error', () => {
      statsServiceSpy.getAllStats.and.returnValue(throwError(() => new Error('Server error')));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      expect(component.loading).toBeFalse();
    });
  });

  // -------------------------------------------------------------------------
  // Empty state
  // -------------------------------------------------------------------------

  describe('empty state', () => {
    it('should not render the table when stats array is empty', () => {
      statsServiceSpy.getAllStats.and.returnValue(of([]));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      const compiled: HTMLElement = fixture.nativeElement;
      const table = compiled.querySelector('table');
      expect(table).toBeNull();
    });

    it('should have an empty tableData when stats array is empty', () => {
      statsServiceSpy.getAllStats.and.returnValue(of([]));

      fixture = TestBed.createComponent(StatsDashboardComponent);
      component = fixture.componentInstance;
      fixture.detectChanges();

      expect(component.tableData.length).toBe(0);
    });
  });
});

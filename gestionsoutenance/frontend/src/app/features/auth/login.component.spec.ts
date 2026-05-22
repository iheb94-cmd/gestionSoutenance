import { TestBed } from '@angular/core/testing';
import { ComponentFixture } from '@angular/core/testing';
import { provideZonelessChangeDetection } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { of, throwError } from 'rxjs';

import { LoginComponent } from './login.component';
import { AuthService } from '../../core/services/auth.service';
import { AuthResponse } from '../../core/models';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function buildJwt(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
  return `${header}.${body}.dummy-signature`;
}

const futureExp = () => Math.floor(Date.now() / 1000) + 86400;

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('LoginComponent', () => {
  let fixture: ComponentFixture<LoginComponent>;
  let component: LoginComponent;
  let authServiceSpy: jasmine.SpyObj<AuthService>;

  beforeEach(async () => {
    authServiceSpy = jasmine.createSpyObj<AuthService>('AuthService', ['login']);

    await TestBed.configureTestingModule({
      imports: [LoginComponent, NoopAnimationsModule],
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: authServiceSpy },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(LoginComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  // -------------------------------------------------------------------------
  // Rendering
  // -------------------------------------------------------------------------

  describe('rendering', () => {
    it('should create the component', () => {
      expect(component).toBeTruthy();
    });

    it('should render an email input field', () => {
      const compiled: HTMLElement = fixture.nativeElement;
      const emailInput = compiled.querySelector('input[type="email"]');
      expect(emailInput).not.toBeNull();
    });

    it('should render a password input field', () => {
      const compiled: HTMLElement = fixture.nativeElement;
      const passwordInput = compiled.querySelector('input[type="password"]');
      expect(passwordInput).not.toBeNull();
    });

    it('should render a submit button', () => {
      const compiled: HTMLElement = fixture.nativeElement;
      const submitBtn = compiled.querySelector('button[type="submit"]');
      expect(submitBtn).not.toBeNull();
    });
  });

  // -------------------------------------------------------------------------
  // Form validation
  // -------------------------------------------------------------------------

  describe('form validation', () => {
    it('should be invalid when both fields are empty', () => {
      expect(component.form.invalid).toBeTrue();
    });

    it('should be invalid when email is empty', () => {
      component.form.controls.email.setValue('');
      component.form.controls.password.setValue('password123');
      expect(component.form.invalid).toBeTrue();
    });

    it('should be invalid when password is empty', () => {
      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('');
      expect(component.form.invalid).toBeTrue();
    });

    it('should be invalid when email format is wrong', () => {
      component.form.controls.email.setValue('not-an-email');
      component.form.controls.password.setValue('password123');
      expect(component.form.controls.email.hasError('email')).toBeTrue();
      expect(component.form.invalid).toBeTrue();
    });

    it('should be invalid when email is missing the domain part', () => {
      component.form.controls.email.setValue('user@');
      component.form.controls.password.setValue('password123');
      expect(component.form.invalid).toBeTrue();
    });

    it('should be valid with a correct email and non-empty password', () => {
      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('password123');
      expect(component.form.valid).toBeTrue();
    });
  });

  // -------------------------------------------------------------------------
  // Form submission
  // -------------------------------------------------------------------------

  describe('onSubmit()', () => {
    it('should not call AuthService.login() when the form is invalid', () => {
      component.form.controls.email.setValue('');
      component.form.controls.password.setValue('');

      component.onSubmit();

      expect(authServiceSpy.login).not.toHaveBeenCalled();
    });

    it('should not call AuthService.login() when email is invalid', () => {
      component.form.controls.email.setValue('bad-email');
      component.form.controls.password.setValue('password123');

      component.onSubmit();

      expect(authServiceSpy.login).not.toHaveBeenCalled();
    });

    it('should call AuthService.login() with email and password when form is valid', () => {
      const token = buildJwt({ sub: 'user@example.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 1, expiresIn: 86400 };
      authServiceSpy.login.and.returnValue(of(mockResponse));

      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('password123');

      component.onSubmit();

      expect(authServiceSpy.login).toHaveBeenCalledWith('user@example.com', 'password123');
    });

    it('should set loading to false after the request completes', () => {
      const token = buildJwt({ sub: 'user@example.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      const mockResponse: AuthResponse = { token, role: 'STUDENT', userId: 1, expiresIn: 86400 };
      authServiceSpy.login.and.returnValue(of(mockResponse));

      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('password123');

      component.onSubmit();

      // of() resolves synchronously, so loading should be false immediately
      expect(component.loading()).toBeFalse();
    });

    it('should show an error message on 401 response', () => {
      const error = { status: 401, statusText: 'Unauthorized' };
      authServiceSpy.login.and.returnValue(throwError(() => error));

      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('wrongpassword');

      component.onSubmit();

      expect(component.errorMessage()).toBe('Email ou mot de passe incorrect.');
    });

    it('should show a generic error message on non-401 server errors', () => {
      const error = { status: 500, statusText: 'Internal Server Error' };
      authServiceSpy.login.and.returnValue(throwError(() => error));

      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('password123');

      component.onSubmit();

      expect(component.errorMessage()).toBe('Une erreur est survenue. Veuillez réessayer.');
    });

    it('should clear the error message before a new submission attempt', () => {
      // First attempt fails
      authServiceSpy.login.and.returnValue(throwError(() => ({ status: 401 })));
      component.form.controls.email.setValue('user@example.com');
      component.form.controls.password.setValue('wrong');
      component.onSubmit();
      expect(component.errorMessage()).not.toBeNull();

      // Second attempt succeeds
      const token = buildJwt({ sub: 'user@example.com', role: 'STUDENT', userId: 1, exp: futureExp() });
      authServiceSpy.login.and.returnValue(of({ token, role: 'STUDENT', userId: 1, expiresIn: 86400 }));
      component.onSubmit();

      // Error should be cleared at the start of the new attempt
      // (it may be set again if the second call also fails, but here it succeeds)
      expect(component.errorMessage()).toBeNull();
    });
  });
});

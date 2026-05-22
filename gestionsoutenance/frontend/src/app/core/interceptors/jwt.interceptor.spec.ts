import { TestBed } from '@angular/core/testing';
import {
  HttpClient,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideZonelessChangeDetection } from '@angular/core';

import { jwtInterceptor } from './jwt.interceptor';
import { AuthService } from '../services/auth.service';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/** Build a minimal JWT with the given payload (signature is a dummy). */
function buildJwt(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
  return `${header}.${body}.dummy-signature`;
}

const futureExp = () => Math.floor(Date.now() / 1000) + 86400;

const TEST_URL = 'http://localhost:8081/api/v1/test-endpoint';

// ---------------------------------------------------------------------------
// Tests
// ---------------------------------------------------------------------------

describe('jwtInterceptor', () => {
  let httpClient: HttpClient;
  let httpMock: HttpTestingController;
  let authService: AuthService;

  beforeEach(() => {
    localStorage.clear();

    TestBed.configureTestingModule({
      providers: [
        provideZonelessChangeDetection(),
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting(),
        AuthService,
      ],
    });

    httpClient = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  // -------------------------------------------------------------------------
  // Token present
  // -------------------------------------------------------------------------

  it('should attach Authorization: Bearer <token> header when a token is stored', () => {
    const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
    localStorage.setItem('token', token);

    httpClient.get(TEST_URL).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    expect(req.request.headers.has('Authorization')).toBeTrue();
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush({});
  });

  it('should use the exact token value returned by AuthService.getToken()', () => {
    const token = buildJwt({ sub: 'admin@test.com', role: 'ADMIN', userId: 7, exp: futureExp() });
    localStorage.setItem('token', token);

    spyOn(authService, 'getToken').and.returnValue(token);

    httpClient.get(TEST_URL).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush({});
  });

  // -------------------------------------------------------------------------
  // No token
  // -------------------------------------------------------------------------

  it('should NOT attach an Authorization header when no token is stored', () => {
    // localStorage is already clear from beforeEach
    httpClient.get(TEST_URL).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    expect(req.request.headers.has('Authorization')).toBeFalse();
    req.flush({});
  });

  it('should NOT attach an Authorization header when getToken() returns null', () => {
    spyOn(authService, 'getToken').and.returnValue(null);

    httpClient.get(TEST_URL).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    expect(req.request.headers.has('Authorization')).toBeFalse();
    req.flush({});
  });

  // -------------------------------------------------------------------------
  // Request forwarding
  // -------------------------------------------------------------------------

  it('should forward the request to the next handler', () => {
    const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
    localStorage.setItem('token', token);

    let responseReceived = false;
    httpClient.get<{ ok: boolean }>(TEST_URL).subscribe((res) => {
      responseReceived = true;
      expect(res.ok).toBeTrue();
    });

    const req = httpMock.expectOne(TEST_URL);
    req.flush({ ok: true });

    expect(responseReceived).toBeTrue();
  });

  it('should not mutate the original request object', () => {
    const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
    localStorage.setItem('token', token);

    httpClient.get(TEST_URL).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    // The interceptor clones the request; the original URL must be preserved
    expect(req.request.url).toBe(TEST_URL);
    req.flush({});
  });

  // -------------------------------------------------------------------------
  // POST / PUT requests
  // -------------------------------------------------------------------------

  it('should attach the Authorization header on POST requests', () => {
    const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
    localStorage.setItem('token', token);

    httpClient.post(TEST_URL, { data: 'value' }).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush({});
  });

  it('should attach the Authorization header on PUT requests', () => {
    const token = buildJwt({ sub: 'user@test.com', role: 'STUDENT', userId: 1, exp: futureExp() });
    localStorage.setItem('token', token);

    httpClient.put(TEST_URL, { data: 'value' }).subscribe();

    const req = httpMock.expectOne(TEST_URL);
    expect(req.request.method).toBe('PUT');
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush({});
  });
});

import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { fakeAuth } from '../../testing/fixtures';
import { authInterceptor } from '../interceptors/auth.interceptor';
import { errorInterceptor } from '../interceptors/error.interceptor';
import { ApiError } from '../utils/api-error';
import { API } from './api-base';
import { AuthService } from './auth.service';
import { SESSION_KEY } from './token-storage';

const settle = () => new Promise((resolve) => setTimeout(resolve));

describe('session', () => {
  let http: HttpTestingController;
  let client: HttpClient;
  let auth: AuthService;

  function setup(session?: ReturnType<typeof fakeAuth>): void {
    if (session) {
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
    }
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([{ path: '**', children: [] }]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
    auth = TestBed.inject(AuthService);
  }

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });
  afterEach(() => http.verify());

  const bearer = (token: string) => `Bearer ${token}`;

  it('ouvre la session et lit le rôle dans le jeton', () => {
    setup();
    auth.login({ email: 'a@b.tn', password: 'x' }, false).subscribe();
    const request = http.expectOne(`${API.auth}/login`);
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush(fakeAuth('ADMIN'));
    expect(auth.role()).toBe('ADMIN');
    expect(auth.homeUrl()).toBe('/admin');
    expect(sessionStorage.getItem(SESSION_KEY)).not.toBeNull();
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('garde la session après fermeture quand on le demande', () => {
    setup();
    auth.login({ email: 'a@b.tn', password: 'x' }, true).subscribe();
    http.expectOne(`${API.auth}/login`).flush(fakeAuth());
    expect(localStorage.getItem(SESSION_KEY)).not.toBeNull();
  });

  it('envoie le jeton à la Gateway, jamais ailleurs', () => {
    const session = fakeAuth();
    setup(session);
    client.get(API.bookings).subscribe();
    client.get('https://exemple.tn/x').subscribe();
    const own = http.expectOne(API.bookings);
    const other = http.expectOne('https://exemple.tn/x');
    expect(own.request.headers.get('Authorization')).toBe(bearer(session.accessToken));
    expect(other.request.headers.has('Authorization')).toBe(false);
    own.flush([]);
    other.flush({});
  });

  it('renouvelle un jeton périmé une seule fois pour plusieurs requêtes', async () => {
    setup(fakeAuth('CLIENT', { exp: 1000 }));
    const results: unknown[] = [];
    client.get(API.bookings).subscribe((value) => results.push(value));
    client.get(API.payments).subscribe((value) => results.push(value));
    await settle();
    const refresh = http.expectOne(`${API.auth}/refresh`);
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    const renewed = fakeAuth('CLIENT', { refreshToken: 'refresh-2' });
    refresh.flush(renewed);
    await settle();
    for (const url of [API.bookings, API.payments]) {
      const request = http.expectOne(url);
      expect(request.request.headers.get('Authorization')).toBe(bearer(renewed.accessToken));
      request.flush([]);
    }
    expect(results).toHaveLength(2);
    expect(JSON.parse(sessionStorage.getItem(SESSION_KEY)!).refreshToken).toBe('refresh-2');
  });

  it('après un 401, renouvelle puis rejoue une seule fois', async () => {
    setup(fakeAuth());
    let failure: ApiError | undefined;
    client.get(API.bookings).subscribe({ error: (error: ApiError) => (failure = error) });
    http.expectOne(API.bookings).flush({ message: 'x' }, { status: 401, statusText: '' });
    await settle();
    http.expectOne(`${API.auth}/refresh`).flush(fakeAuth());
    await settle();
    http.expectOne(API.bookings).flush({ message: 'x' }, { status: 401, statusText: '' });
    expect(failure?.status).toBe(401);
  });

  it('ferme la session quand le renouvellement est refusé', async () => {
    setup(fakeAuth('CLIENT', { exp: 1000 }));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    client.get(API.bookings).subscribe({ error: () => undefined });
    await settle();
    http.expectOne(`${API.auth}/refresh`).flush({}, { status: 401, statusText: '' });
    await settle();
    expect(auth.isLoggedIn()).toBe(false);
    expect(navigate).toHaveBeenCalledWith(['/connexion'], expect.anything());
  });

  it('garde la session quand la Gateway est en panne', async () => {
    setup(fakeAuth('CLIENT', { exp: 1000 }));
    client.get(API.bookings).subscribe({ error: () => undefined });
    await settle();
    http.expectOne(`${API.auth}/refresh`).flush({}, { status: 503, statusText: '' });
    await settle();
    expect(auth.isLoggedIn()).toBe(true);
  });

  it('un 403 ne ferme pas la session', () => {
    setup(fakeAuth());
    let failure: ApiError | undefined;
    client.get(API.users).subscribe({ error: (error: ApiError) => (failure = error) });
    http.expectOne(API.users).flush({ message: 'Access denied' }, { status: 403, statusText: '' });
    expect(failure?.message).toBe("Vous n'avez pas le droit de faire cette action.");
    expect(auth.isLoggedIn()).toBe(true);
  });

  it('se déconnecte tout de suite et révoque le jeton', () => {
    setup(fakeAuth());
    auth.logout();
    expect(auth.isLoggedIn()).toBe(false);
    const request = http.expectOne(`${API.auth}/logout`);
    expect(request.request.body).toEqual({ refreshToken: 'refresh-1' });
    request.flush(null);
  });
});

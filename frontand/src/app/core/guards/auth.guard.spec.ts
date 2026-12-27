import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Component } from '@angular/core';
import { fakeAuth } from '../../testing/fixtures';
import { Role } from '../models';
import { SESSION_KEY } from '../services/token-storage';
import { guestGuard, roleGuard } from './auth.guard';

@Component({ template: '' })
class Page {}

describe('accès aux espaces', () => {
  async function visit(url: string, role?: Role): Promise<string> {
    sessionStorage.clear();
    localStorage.clear();
    if (role) {
      sessionStorage.setItem(SESSION_KEY, JSON.stringify(fakeAuth(role)));
    }
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([
          { path: 'client', component: Page, canActivate: [roleGuard('CLIENT')] },
          { path: 'prestataire', component: Page, canActivate: [roleGuard('PROVIDER')] },
          { path: 'admin', component: Page, canActivate: [roleGuard('ADMIN')] },
          { path: 'connexion', component: Page, canActivate: [guestGuard] },
          { path: 'acces-refuse', component: Page },
        ]),
      ],
    });
    const router = TestBed.inject(Router);
    await router.navigateByUrl(url);
    return router.url;
  }

  it('renvoie un visiteur à la connexion en gardant la page voulue', async () => {
    expect(await visit('/admin')).toBe('/connexion?retour=%2Fadmin');
  });

  it.each<[Role, string]>([
    ['CLIENT', '/client'],
    ['PROVIDER', '/prestataire'],
    ['ADMIN', '/admin'],
  ])('%s entre dans son espace et pas dans les autres', async (role, home) => {
    expect(await visit(home, role)).toBe(home);
    for (const other of ['/client', '/prestataire', '/admin'].filter((url) => url !== home)) {
      TestBed.resetTestingModule();
      expect(await visit(other, role)).toBe('/acces-refuse');
    }
  });

  it("renvoie un utilisateur connecté vers son espace depuis la page de connexion", async () => {
    expect(await visit('/connexion', 'PROVIDER')).toBe('/prestataire');
  });
});

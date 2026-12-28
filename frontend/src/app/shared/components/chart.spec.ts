import { TestBed } from '@angular/core/testing';
import { Chart, niceCeiling } from './chart';

describe('graphique', () => {
  it.each([
    [0, 2],
    [2, 2],
    [3, 4],
    [7, 8],
    [11, 20],
    [160, 200],
    [610, 800],
  ])('pour un maximum de %i, l’axe monte à %i', (max, expected) => {
    expect(niceCeiling(max)).toBe(expected);
  });

  it('affiche le texte vide quand tout est à zéro, et un tableau à la demande', async () => {
    const fixture = TestBed.createComponent(Chart);
    fixture.componentRef.setInput('title', 'Test');
    fixture.componentRef.setInput('points', [{ label: 'a', value: 0 }]);
    fixture.componentRef.setInput('emptyText', 'Rien ici');
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('Rien ici');
    fixture.componentRef.setInput('points', [{ label: 'a', value: 3 }]);
    await fixture.whenStable();
    element.querySelector('button')!.click();
    await fixture.whenStable();
    expect(element.querySelector('table')?.textContent).toContain('3');
  });
});

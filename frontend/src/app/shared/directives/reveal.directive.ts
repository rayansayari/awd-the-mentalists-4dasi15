import { DestroyRef, Directive, ElementRef, afterNextRender, inject, input } from '@angular/core';

/** Fait entrer l'élément en douceur quand il devient visible. Sans effet si les animations sont réduites. */
@Directive({ selector: '[appReveal]' })
export class Reveal {
  /** Rang dans une grille, pour décaler l'entrée. */
  readonly appReveal = input<number | ''>('');

  constructor() {
    const element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    const destroyRef = inject(DestroyRef);
    afterNextRender(() => {
      if (
        typeof IntersectionObserver === 'undefined' ||
        window.matchMedia('(prefers-reduced-motion: reduce)').matches ||
        element.getBoundingClientRect().top < window.innerHeight
      ) {
        return;
      }
      element.classList.add('reveal');
      element.style.transitionDelay = `${Math.min(Number(this.appReveal() || 0), 6) * 50}ms`;
      const observer = new IntersectionObserver(
        ([entry]) => {
          if (entry.isIntersecting) {
            element.classList.add('reveal-in');
            observer.disconnect();
          }
        },
        { rootMargin: '0px 0px -5% 0px' },
      );
      observer.observe(element);
      destroyRef.onDestroy(() => observer.disconnect());
    });
  }
}

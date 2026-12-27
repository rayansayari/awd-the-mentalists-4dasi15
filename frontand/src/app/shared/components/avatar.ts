import { ChangeDetectionStrategy, Component, computed, input, linkedSignal } from '@angular/core';

@Component({
  selector: 'app-avatar',
  template: `
    @if (image() && !broken()) {
      <img [src]="image()" alt="" referrerpolicy="no-referrer" (error)="broken.set(true)" />
    } @else {
      <span aria-hidden="true">{{ initials() }}</span>
    }
  `,
  host: { '[style.--size.px]': 'size()' },
  styles: `
    :host {
      display: inline-grid;
      place-items: center;
      flex: none;
      inline-size: var(--size);
      block-size: var(--size);
      border-radius: 50%;
      overflow: hidden;
      background: var(--primary-soft);
      color: var(--primary-ink);
      font-weight: 650;
      font-size: calc(var(--size) * 0.38);
      user-select: none;
    }
    img {
      inline-size: 100%;
      block-size: 100%;
      object-fit: cover;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Avatar {
  readonly name = input.required<string>();
  readonly image = input<string | null>(null);
  readonly size = input(40);
  protected readonly broken = linkedSignal({ source: this.image, computation: () => false });
  protected readonly initials = computed(() =>
    this.name()
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((word) => word[0].toLocaleUpperCase('fr'))
      .join(''),
  );
}

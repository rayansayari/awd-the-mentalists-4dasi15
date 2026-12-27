import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  input,
  output,
  viewChild,
} from '@angular/core';
import { Icon } from './icon';

/** Fenêtre modale native : focus piégé et touche Échap gérés par le navigateur. À afficher avec `@if`. */
@Component({
  selector: 'app-modal',
  imports: [Icon],
  template: `
    <dialog #dialog (cancel)="onCancel($event)" (mousedown)="onBackdrop($event)" [attr.aria-label]="title()">
      <header>
        <h2>{{ title() }}</h2>
        <button type="button" class="icon-btn" aria-label="Fermer" (click)="closed.emit()">
          <app-icon name="close" />
        </button>
      </header>
      <div class="body"><ng-content /></div>
    </dialog>
  `,
  styles: `
    dialog {
      inline-size: min(34rem, calc(100vw - 2rem));
      max-block-size: calc(100dvh - 2rem);
      margin: auto;
      padding: 0;
      border: 0;
      border-radius: var(--radius-lg);
      background: var(--surface);
      color: var(--ink);
      box-shadow: var(--shadow-lg);
      overflow: auto;
      animation: rise 0.22s ease-out;
    }
    dialog::backdrop {
      background: rgb(8 14 28 / 0.55);
      animation: fade 0.22s ease-out;
    }
    header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 1rem;
      padding: 1.1rem 1.25rem 0.4rem 1.5rem;
    }
    h2 {
      font-size: 1.25rem;
    }
    .body {
      padding: 0.5rem 1.5rem 1.5rem;
    }
    @keyframes rise {
      from {
        opacity: 0;
        transform: translateY(12px);
      }
    }
    @keyframes fade {
      from {
        opacity: 0;
      }
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Modal {
  readonly title = input.required<string>();
  /** L'utilisateur demande la fermeture : le parent retire la modale. */
  readonly closed = output<void>();
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal?.());
  }

  protected onCancel(event: Event): void {
    event.preventDefault();
    this.closed.emit();
  }

  protected onBackdrop(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement) {
      const box = this.dialog().nativeElement.getBoundingClientRect();
      const inside =
        event.clientX >= box.left &&
        event.clientX <= box.right &&
        event.clientY >= box.top &&
        event.clientY <= box.bottom;
      if (!inside) {
        this.closed.emit();
      }
    }
  }
}

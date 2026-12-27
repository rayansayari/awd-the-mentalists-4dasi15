import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin, of, switchMap } from 'rxjs';
import { Payment, PaymentMethod } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { ConfirmService } from '../../core/services/confirm.service';
import { PaymentApi } from '../../core/services/payment-api';
import { ToastService } from '../../core/services/toast.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { FieldError } from '../../shared/components/field-error';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { PageHeader } from '../../shared/components/page-header';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { PAYMENT_METHOD } from '../../shared/labels';
import { DayPipe, MoneyPipe, formatMoney } from '../../shared/pipes/format.pipes';

/** Un paiement, sa facture et ses remboursements. */
@Component({
  selector: 'app-payment-detail',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, Icon, Modal, FieldError, Skeleton, ErrorState, StatusBadge, DayPipe, MoneyPipe],
  templateUrl: './payment-detail.html',
  styleUrl: './payment-detail.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaymentDetail {
  readonly id = input.required<string>();

  private readonly api = inject(PaymentApi);
  private readonly auth = inject(AuthService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly root = this.auth.homeUrl();
  protected readonly methods = PAYMENT_METHOD;
  protected readonly data = loader(
    () =>
      this.api.get(Number(this.id())).pipe(
        switchMap((payment) =>
          forkJoin({
            payment: of(payment),
            refunds: this.api.refunds(payment.id),
            // Une facture n'existe que pour un paiement abouti.
            invoice: hasInvoice(payment) ? this.api.invoice(payment.id) : of(null),
          }),
        ),
      ),
    { auto: false },
  );
  protected readonly remaining = computed(() => {
    const data = this.data.data();
    if (!data || data.payment.status !== 'SUCCEEDED') {
      return 0;
    }
    const refunded = data.refunds.reduce((total, refund) => total + refund.amount, 0);
    // Trois décimales au plus : on évite les restes du calcul binaire.
    return Math.round((data.payment.amount - refunded) * 1000) / 1000;
  });
  protected readonly editable = computed(() => {
    const status = this.data.data()?.payment.status;
    return status === 'PENDING' || status === 'FAILED';
  });

  protected readonly refunding = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    amount: [0, [Validators.required, Validators.min(0.001)]],
    reason: ['', Validators.maxLength(255)],
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.data.reset());
    });
  }

  protected print(): void {
    window.print();
  }

  protected openRefund(): void {
    this.form.reset({ amount: this.remaining(), reason: '' });
    this.form.controls.amount.setValidators([
      Validators.required,
      Validators.min(0.001),
      Validators.max(this.remaining()),
    ]);
    this.form.controls.amount.updateValueAndValidity();
    this.error.set(null);
    this.refunding.set(true);
  }

  protected refund(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    const { amount, reason } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set(null);
    this.api.refund(Number(this.id()), { amount, ...(reason.trim() ? { reason: reason.trim() } : {}) }).subscribe({
      next: (refund) => {
        this.busy.set(false);
        this.refunding.set(false);
        this.toast.success(`Remboursement de ${formatMoney(refund.amount)} enregistré.`);
        this.data.load();
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }

  protected changeMethod(payment: Payment, method: PaymentMethod): void {
    this.api.update(payment.id, { amount: payment.amount, method }).subscribe({
      next: (updated) => {
        this.toast.success('Moyen de paiement modifié.');
        this.data.update((data) => ({ ...data, payment: updated }));
      },
      error: (error: unknown) => {
        this.toast.error(error);
        this.data.load();
      },
    });
  }

  protected async remove(payment: Payment): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: 'Supprimer ce paiement ?',
      message: "Il n'a pas abouti : aucun montant n'a été encaissé. Il disparaîtra de l'historique.",
      confirmLabel: 'Supprimer le paiement',
      danger: true,
    });
    if (confirmed) {
      this.api.delete(payment.id).subscribe({
        next: () => {
          this.toast.success('Paiement supprimé.');
          void this.router.navigateByUrl(`${this.root}/paiements`);
        },
        error: (error: unknown) => this.toast.error(error),
      });
    }
  }
}

const hasInvoice = (payment: Payment): boolean =>
  payment.status === 'SUCCEEDED' || payment.status === 'REFUNDED';

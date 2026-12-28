package com.reserv.payment.service.impl;

import com.reserv.payment.dto.BookingDto;
import com.reserv.payment.dto.InvoiceResponse;
import com.reserv.payment.dto.PaymentRequest;
import com.reserv.payment.dto.PaymentResponse;
import com.reserv.payment.dto.PaymentUpdateRequest;
import com.reserv.payment.dto.RefundRequest;
import com.reserv.payment.dto.RefundResponse;
import com.reserv.payment.entity.Invoice;
import com.reserv.payment.entity.Payment;
import com.reserv.payment.entity.PaymentMethod;
import com.reserv.payment.entity.PaymentStatus;
import com.reserv.payment.entity.Refund;
import com.reserv.payment.event.PaymentEventPublisher;
import com.reserv.payment.exception.ConflictException;
import com.reserv.payment.exception.InvalidPaymentException;
import com.reserv.payment.exception.PaymentDeclinedException;
import com.reserv.payment.exception.RemoteResourceNotFoundException;
import com.reserv.payment.exception.RemoteServiceUnavailableException;
import com.reserv.payment.exception.ResourceNotFoundException;
import com.reserv.payment.feignClient.BookingClient;
import com.reserv.payment.repository.InvoiceRepository;
import com.reserv.payment.repository.PaymentRepository;
import com.reserv.payment.repository.RefundRepository;
import com.reserv.payment.security.AuthenticatedUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Year;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private RefundRepository refundRepository;
    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private BookingClient bookingClient;
    @Mock
    private PaymentEventPublisher eventPublisher;

    @InjectMocks
    private PaymentServiceImpl service;

    private static final AuthenticatedUser CLIENT = new AuthenticatedUser(7L, "CLIENT", "Bearer client-7");

    // ---------- outils ----------

    private PaymentRequest request(String amount, String idempotencyKey) {
        return new PaymentRequest(101L, 7L, 12L, new BigDecimal(amount), "TND",
                PaymentMethod.CARD, idempotencyKey);
    }

    private Payment payment(Long id, PaymentStatus status, String amount) {
        return Payment.builder()
                .id(id)
                .bookingId(101L)
                .clientId(7L)
                .providerId(12L)
                .amount(new BigDecimal(amount))
                .currency("TND")
                .method(PaymentMethod.CARD)
                .status(status)
                .idempotencyKey("key-1")
                .build();
    }

    private BookingDto pendingBooking(Long id) {
        return new BookingDto(id, 7L, 12L, 3L, new BigDecimal("25.000"), "PENDING");
    }

    // ---------- createPayment ----------

    @Test
    @DisplayName("Créer un paiement valide -> SUCCEEDED + événement PaymentSucceeded")
    void createPayment_success() {
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L)).thenReturn(pendingBooking(101L));
        when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse result = service.createPayment(request("25.000", "key-1"), CLIENT);

        assertEquals(PaymentStatus.SUCCEEDED, result.status());
        assertEquals(new BigDecimal("25.000"), result.amount());
        verify(paymentRepository, times(2)).save(any(Payment.class));
        verify(eventPublisher).publishPaymentSucceeded(any(Payment.class));
    }

    @Test
    @DisplayName("Même idempotencyKey -> renvoie le paiement existant, sans appeler booking-service")
    void createPayment_sameKey_returnsExisting() {
        Payment existing = payment(1L, PaymentStatus.SUCCEEDED, "25.000");
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        PaymentResponse result = service.createPayment(request("25.000", "key-1"), CLIENT);

        assertEquals(1L, result.id());
        verify(paymentRepository, never()).save(any(Payment.class));
        verifyNoInteractions(bookingClient, eventPublisher);
    }

    @Test
    @DisplayName("Même idempotencyKey pour une autre réservation -> 409")
    void createPayment_sameKeyOtherBooking_conflict() {
        Payment existing = payment(1L, PaymentStatus.SUCCEEDED, "25.000");
        existing.setBookingId(999L);
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));

        assertThrows(ConflictException.class,
                () -> service.createPayment(request("25.000", "key-1"), CLIENT));
    }

    @Test
    @DisplayName("Réservation introuvable dans booking-service -> 404")
    void createPayment_bookingNotFound_throws404() {
        when(paymentRepository.findByIdempotencyKey("key-nf")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L))
                .thenThrow(new RemoteResourceNotFoundException("Not found", null));

        assertThrows(ResourceNotFoundException.class,
                () -> service.createPayment(request("25.000", "key-nf"), CLIENT));
        verify(paymentRepository, never()).save(any(Payment.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("booking-service en mode dégradé (fallback Resilience4j) -> 503")
    void createPayment_bookingFallback_throws503() {
        when(paymentRepository.findByIdempotencyKey("key-fb")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L))
                .thenReturn(new BookingDto(101L, null, null, null, null, null));

        assertThrows(RemoteServiceUnavailableException.class,
                () -> service.createPayment(request("25.000", "key-fb"), CLIENT));
        verify(paymentRepository, never()).save(any(Payment.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Réservation annulée -> 409")
    void createPayment_bookingCancelled_throws409() {
        when(paymentRepository.findByIdempotencyKey("key-can")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L))
                .thenReturn(new BookingDto(101L, 7L, 12L, 3L, new BigDecimal("25.000"), "CANCELLED"));

        assertThrows(ConflictException.class,
                () -> service.createPayment(request("25.000", "key-can"), CLIENT));
        verify(paymentRepository, never()).save(any(Payment.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Paiement déjà réussi pour la réservation -> 409")
    void createPayment_bookingAlreadyPaid_conflict() {
        when(paymentRepository.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L)).thenReturn(pendingBooking(101L));
        when(paymentRepository.findByBookingId(101L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.SUCCEEDED, "25.000")));

        assertThrows(ConflictException.class,
                () -> service.createPayment(request("25.000", "key-2"), CLIENT));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @DisplayName("Montant au-dessus du plafond -> 402, statut FAILED + événement PaymentFailed")
    void createPayment_amountTooHigh_declined() {
        when(paymentRepository.findByIdempotencyKey("key-3")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L)).thenReturn(
                new BookingDto(101L, 7L, 12L, 3L, new BigDecimal("20000.000"), "PENDING"));
        when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(PaymentDeclinedException.class,
                () -> service.createPayment(request("20000.000", "key-3"), CLIENT));

        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository, times(2)).save(captor.capture());
        assertEquals(PaymentStatus.FAILED, captor.getValue().getStatus());
        verify(eventPublisher).publishPaymentFailed(any(Payment.class), anyString());
    }

    @Test
    @DisplayName("Paiement FAILED existant -> il est relancé et réussit")
    void createPayment_retryFailedPayment() {
        Payment failed = payment(5L, PaymentStatus.FAILED, "20000.000");
        when(paymentRepository.findByIdempotencyKey("key-4")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L)).thenReturn(pendingBooking(101L));
        when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.of(failed));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse result = service.createPayment(request("25.000", "key-4"), CLIENT);

        assertEquals(5L, result.id());
        assertEquals(PaymentStatus.SUCCEEDED, result.status());
        verify(eventPublisher).publishPaymentSucceeded(any(Payment.class));
    }

    @Test
    @DisplayName("Montant différent du prix de la réservation -> 400, rien n'est payé")
    void createPayment_amountDiffersFromBookingPrice() {
        when(paymentRepository.findByIdempotencyKey("key-5")).thenReturn(Optional.empty());
        when(bookingClient.findById(CLIENT.authorization(), 101L)).thenReturn(pendingBooking(101L));

        assertThrows(InvalidPaymentException.class,
                () -> service.createPayment(request("1.000", "key-5"), CLIENT));
        verify(paymentRepository, never()).save(any(Payment.class));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Réservation ou idempotencyKey d'un autre client -> 403")
    void createPayment_otherClient_forbidden() {
        AuthenticatedUser other = new AuthenticatedUser(8L, "CLIENT", "Bearer client-8");
        when(paymentRepository.findByIdempotencyKey("key-6")).thenReturn(Optional.empty());
        when(bookingClient.findById(other.authorization(), 101L)).thenReturn(pendingBooking(101L));
        when(paymentRepository.findByIdempotencyKey("key-1"))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.SUCCEEDED, "25.000")));

        assertThrows(AccessDeniedException.class, () -> service.createPayment(request("25.000", "key-6"), other));
        assertThrows(AccessDeniedException.class, () -> service.createPayment(request("25.000", "key-1"), other));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    // ---------- lecture ----------

    @Test
    @DisplayName("Paiement introuvable -> 404")
    void getPaymentById_notFound() {
        when(paymentRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getPaymentById(99L));
    }

    @Test
    @DisplayName("Lister tous les paiements")
    void getAllPayments() {
        when(paymentRepository.findAll()).thenReturn(List.of(
                payment(1L, PaymentStatus.SUCCEEDED, "25.000"),
                payment(2L, PaymentStatus.FAILED, "20000.000")));

        assertEquals(2, service.getAllPayments().size());
    }

    // ---------- modification / suppression ----------

    @Test
    @DisplayName("Modifier un paiement FAILED -> autorisé")
    void updatePayment_failed_ok() {
        when(paymentRepository.findById(2L))
                .thenReturn(Optional.of(payment(2L, PaymentStatus.FAILED, "20000.000")));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse result = service.updatePayment(2L,
                new PaymentUpdateRequest(new BigDecimal("30.000"), PaymentMethod.BANK_TRANSFER));

        assertEquals(new BigDecimal("30.000"), result.amount());
        assertEquals(PaymentMethod.BANK_TRANSFER, result.method());
    }

    @Test
    @DisplayName("Modifier un paiement réussi -> 409")
    void updatePayment_succeeded_conflict() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.SUCCEEDED, "25.000")));

        assertThrows(ConflictException.class, () -> service.updatePayment(1L,
                new PaymentUpdateRequest(new BigDecimal("30.000"), PaymentMethod.CARD)));
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @DisplayName("Supprimer un paiement PENDING -> autorisé")
    void deletePayment_pending_ok() {
        Payment pending = payment(3L, PaymentStatus.PENDING, "25.000");
        when(paymentRepository.findById(3L)).thenReturn(Optional.of(pending));

        service.deletePayment(3L);

        verify(paymentRepository).delete(pending);
    }

    @Test
    @DisplayName("Supprimer un paiement réussi -> 409")
    void deletePayment_succeeded_conflict() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.SUCCEEDED, "25.000")));

        assertThrows(ConflictException.class, () -> service.deletePayment(1L));
        verify(paymentRepository, never()).delete(any(Payment.class));
    }

    // ---------- remboursement ----------

    @Test
    @DisplayName("Remboursement total (sans corps) -> paiement REFUNDED + événement PaymentRefunded")
    void refundPayment_total() {
        Payment succeeded = payment(1L, PaymentStatus.SUCCEEDED, "25.000");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(succeeded));
        when(refundRepository.findByPaymentId(1L)).thenReturn(List.of());
        when(refundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        RefundResponse result = service.refundPayment(1L, null);

        assertEquals(new BigDecimal("25.000"), result.amount());
        assertEquals(PaymentStatus.REFUNDED, succeeded.getStatus());
        verify(eventPublisher).publishPaymentRefunded(any(Payment.class), any(Refund.class));
    }

    @Test
    @DisplayName("Remboursement partiel -> le paiement reste SUCCEEDED")
    void refundPayment_partial() {
        Payment succeeded = payment(1L, PaymentStatus.SUCCEEDED, "25.000");
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(succeeded));
        when(refundRepository.findByPaymentId(1L)).thenReturn(List.of());
        when(refundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RefundResponse result = service.refundPayment(1L,
                new RefundRequest(new BigDecimal("10.000"), "Geste commercial"));

        assertEquals(new BigDecimal("10.000"), result.amount());
        assertEquals(PaymentStatus.SUCCEEDED, succeeded.getStatus());
        verify(paymentRepository, never()).save(any(Payment.class));
        verify(eventPublisher).publishPaymentRefunded(any(Payment.class), any(Refund.class));
    }

    @Test
    @DisplayName("refundByBookingId sur paiement SUCCEEDED -> rembourse et publie PaymentRefunded")
    void refundByBookingId_succeeded() {
        Payment succeeded = payment(1L, PaymentStatus.SUCCEEDED, "25.000");
        when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.of(succeeded));
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(succeeded));
        when(refundRepository.findByPaymentId(1L)).thenReturn(List.of());
        when(refundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        service.refundByBookingId(101L, "Annulation client");

        assertEquals(PaymentStatus.REFUNDED, succeeded.getStatus());
        verify(eventPublisher).publishPaymentRefunded(any(Payment.class), any(Refund.class));
    }

    @Test
    @DisplayName("refundByBookingId sur paiement non SUCCEEDED -> ignoré (idempotent)")
    void refundByBookingId_notSucceeded_ignored() {
        when(paymentRepository.findByBookingId(101L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.REFUNDED, "25.000")));

        service.refundByBookingId(101L, "Annulation client");

        verify(refundRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @DisplayName("Remboursement supérieur au montant payé -> 400")
    void refundPayment_tooHigh() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.SUCCEEDED, "25.000")));
        when(refundRepository.findByPaymentId(1L)).thenReturn(List.of());

        assertThrows(InvalidPaymentException.class, () -> service.refundPayment(1L,
                new RefundRequest(new BigDecimal("30.000"), null)));
        verify(refundRepository, never()).save(any());
    }

    @Test
    @DisplayName("Paiement déjà remboursé -> 409")
    void refundPayment_alreadyRefunded() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.REFUNDED, "25.000")));

        assertThrows(ConflictException.class, () -> service.refundPayment(1L, null));
    }

    @Test
    @DisplayName("Rembourser un paiement non réussi -> 400")
    void refundPayment_notSucceeded() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.PENDING, "25.000")));

        assertThrows(InvalidPaymentException.class, () -> service.refundPayment(1L, null));
    }

    // ---------- facture ----------

    @Test
    @DisplayName("Facture générée à la première demande")
    void getInvoice_createsInvoice() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.SUCCEEDED, "25.000")));
        when(invoiceRepository.findByPaymentId(1L)).thenReturn(Optional.empty());
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponse result = service.getInvoice(1L);

        assertEquals(String.format("INV-%d-%06d", Year.now().getValue(), 1L), result.number());
        assertEquals(new BigDecimal("25.000"), result.amount());
    }

    @Test
    @DisplayName("Facture d'un paiement non réussi -> 400")
    void getInvoice_notSucceeded() {
        when(paymentRepository.findById(1L))
                .thenReturn(Optional.of(payment(1L, PaymentStatus.PENDING, "25.000")));

        assertThrows(InvalidPaymentException.class, () -> service.getInvoice(1L));
    }
}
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
import com.reserv.payment.service.PaymentService;
import feign.FeignException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Year;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PaymentServiceImpl implements PaymentService {

    /** Simulation : au-dessus de ce montant, le paiement est refusé. */
    static final BigDecimal MAX_AMOUNT = new BigDecimal("10000.000");

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final InvoiceRepository invoiceRepository;
    private final BookingClient bookingClient;
    private final PaymentEventPublisher eventPublisher;

    // noRollbackFor : on garde le statut FAILED en base même si on renvoie une erreur 402
    @Override
    @Transactional(noRollbackFor = PaymentDeclinedException.class)
    public PaymentResponse createPayment(PaymentRequest request, AuthenticatedUser user) {
        // 1. Idempotence : même clé => on renvoie le paiement déjà créé
        Optional<Payment> sameKey = paymentRepository.findByIdempotencyKey(request.idempotencyKey());
        if (sameKey.isPresent()) {
            Payment existing = sameKey.get();
            if (!existing.getBookingId().equals(request.bookingId())) {
                throw new ConflictException(
                        "Cette idempotencyKey est déjà utilisée pour une autre réservation");
            }
            checkClient(existing.getClientId(), user);
            return PaymentResponse.from(existing);
        }

        // 2. Vérification synchrone via OpenFeign + Resilience4j (booking-service)
        BookingDto booking = validateBooking(request.bookingId(), user);
        checkClient(booking.clientId(), user);
        if (booking.totalPrice() == null || booking.totalPrice().compareTo(request.amount()) != 0) {
            throw new InvalidPaymentException("Le montant doit être égal au prix de la réservation ("
                    + booking.totalPrice() + ")");
        }

        // 3. Un paiement existe-t-il déjà pour cette réservation ?
        Payment payment = paymentRepository.findByBookingId(request.bookingId()).orElse(null);
        if (payment != null) {
            if (payment.getStatus() != PaymentStatus.FAILED) {
                throw new ConflictException("Un paiement existe déjà pour la réservation "
                        + request.bookingId() + " (statut : " + payment.getStatus() + ")");
            }
            // Relance d'un paiement échoué
            payment.setClientId(booking.clientId());
            payment.setProviderId(booking.providerId());
            payment.setAmount(booking.totalPrice());
            payment.setCurrency(request.currency());
            payment.setMethod(request.method());
            payment.setIdempotencyKey(request.idempotencyKey());
            payment.setStatus(PaymentStatus.PENDING);
        } else {
            payment = Payment.builder()
                    .bookingId(request.bookingId())
                    .clientId(booking.clientId())
                    .providerId(booking.providerId())
                    .amount(booking.totalPrice())
                    .currency(request.currency())
                    .method(request.method())
                    .idempotencyKey(request.idempotencyKey())
                    .status(PaymentStatus.PENDING)
                    .build();
        }
        payment = paymentRepository.save(payment);

        // 4. Traitement (simulé) + publication asynchrone dans RabbitMQ
        return process(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments() {
        return paymentRepository.findAll().stream().map(PaymentResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long id) {
        return PaymentResponse.from(findOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByBookingId(Long bookingId) {
        return paymentRepository.findByBookingId(bookingId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun paiement pour la réservation " + bookingId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsByClientId(Long clientId) {
        return paymentRepository.findByClientId(clientId).stream().map(PaymentResponse::from).toList();
    }

    @Override
    public PaymentResponse updatePayment(Long id, PaymentUpdateRequest request) {
        Payment payment = findOrThrow(id);
        checkEditable(payment, "modifié");
        payment.setAmount(request.amount());
        payment.setMethod(request.method());
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    @Override
    public void deletePayment(Long id) {
        Payment payment = findOrThrow(id);
        checkEditable(payment, "supprimé");
        paymentRepository.delete(payment);
    }

    @Override
    public RefundResponse refundPayment(Long id, RefundRequest request) {
        Payment payment = findOrThrow(id);

        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new ConflictException("Le paiement " + id + " est déjà remboursé");
        }
        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            throw new InvalidPaymentException("Seul un paiement réussi peut être remboursé (statut : "
                    + payment.getStatus() + ")");
        }

        BigDecimal alreadyRefunded = refundRepository.findByPaymentId(id).stream()
                .map(Refund::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = payment.getAmount().subtract(alreadyRefunded);

        BigDecimal amount = (request != null && request.amount() != null) ? request.amount() : remaining;
        if (amount.compareTo(remaining) > 0) {
            throw new InvalidPaymentException(
                    "Le montant dépasse le reste remboursable (" + remaining + ")");
        }

        Refund refund = refundRepository.save(Refund.builder()
                .paymentId(id)
                .amount(amount)
                .reason(request != null ? request.reason() : null)
                .build());

        // Tout est remboursé => le paiement passe à REFUNDED
        if (amount.compareTo(remaining) == 0) {
            payment.setStatus(PaymentStatus.REFUNDED);
            payment = paymentRepository.save(payment);
        }
        eventPublisher.publishPaymentRefunded(payment, refund);
        return RefundResponse.from(refund);
    }

    @Override
    public void refundByBookingId(Long bookingId, String reason) {
        Optional<Payment> opt = paymentRepository.findByBookingId(bookingId);
        if (opt.isEmpty()) {
            log.info("BookingCancelled ignoré : aucun paiement trouvé pour bookingId={}", bookingId);
            return;
        }
        Payment payment = opt.get();
        if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
            log.info("BookingCancelled ignoré : paiement {} en statut {}", payment.getId(), payment.getStatus());
            return;
        }
        refundPayment(payment.getId(), new RefundRequest(null, reason));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundResponse> getRefunds(Long paymentId) {
        findOrThrow(paymentId);
        return refundRepository.findByPaymentId(paymentId).stream().map(RefundResponse::from).toList();
    }

    @Override
    public InvoiceResponse getInvoice(Long paymentId) {
        Payment payment = findOrThrow(paymentId);
        if (payment.getStatus() != PaymentStatus.SUCCEEDED && payment.getStatus() != PaymentStatus.REFUNDED) {
            throw new InvalidPaymentException(
                    "Aucune facture : le paiement n'est pas réussi (statut : " + payment.getStatus() + ")");
        }
        Invoice invoice = invoiceRepository.findByPaymentId(paymentId)
                .orElseGet(() -> invoiceRepository.save(Invoice.builder()
                        .paymentId(paymentId)
                        .number(String.format("INV-%d-%06d", Year.now().getValue(), paymentId))
                        .build()));
        return InvoiceResponse.from(invoice, payment);
    }

    // ---------- méthodes privées ----------

    private void checkClient(Long clientId, AuthenticatedUser user) {
        if (!user.isAdmin() && !user.id().equals(clientId)) {
            throw new AccessDeniedException("Cette réservation appartient à un autre client");
        }
    }

    private BookingDto validateBooking(Long bookingId, AuthenticatedUser user) {
        BookingDto booking;
        try {
            booking = bookingClient.findById(user.authorization(), bookingId);
        } catch (RuntimeException ex) {
            for (Throwable t = ex; t != null; t = t.getCause()) {
                if (t instanceof RemoteResourceNotFoundException || t instanceof FeignException.NotFound) {
                    throw new ResourceNotFoundException("Réservation introuvable : " + bookingId);
                }
                if (t instanceof FeignException.Forbidden) {
                    throw new AccessDeniedException("Cette réservation appartient à un autre client");
                }
                if (t instanceof FeignException.Unauthorized) {
                    throw new InsufficientAuthenticationException("Jeton refusé par booking-service");
                }
                if (t instanceof DecodeException de) {
                    throw de;
                }
            }
            throw new RemoteServiceUnavailableException("Service booking-service indisponible", ex);
        }

        // Mode dégradé (fallback Resilience4j déclenché)
        if (booking == null || booking.status() == null) {
            throw new RemoteServiceUnavailableException("Service booking-service indisponible");
        }
        if ("CANCELLED".equalsIgnoreCase(booking.status())) {
            throw new ConflictException("Impossible de payer une réservation annulée : " + bookingId);
        }
        return booking;
    }

    private Payment findOrThrow(Long id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable : " + id));
    }

    private void checkEditable(Payment payment, String action) {
        if (payment.getStatus() != PaymentStatus.PENDING && payment.getStatus() != PaymentStatus.FAILED) {
            throw new ConflictException("Le paiement " + payment.getId() + " ne peut pas être " + action
                    + " (statut : " + payment.getStatus() + ")");
        }
    }

    /** Simulation d'un paiement : refusé si le montant dépasse le plafond. */
    private PaymentResponse process(Payment payment) {
        if (payment.getAmount().compareTo(MAX_AMOUNT) > 0) {
            String reason = "Paiement refusé : le montant dépasse le plafond autorisé (" + MAX_AMOUNT + ")";
            payment.setStatus(PaymentStatus.FAILED);
            payment = paymentRepository.save(payment);
            eventPublisher.publishPaymentFailed(payment, reason);
            throw new PaymentDeclinedException(reason);
        }
        payment.setStatus(PaymentStatus.SUCCEEDED);
        payment = paymentRepository.save(payment);
        eventPublisher.publishPaymentSucceeded(payment);
        return PaymentResponse.from(payment);
    }
}
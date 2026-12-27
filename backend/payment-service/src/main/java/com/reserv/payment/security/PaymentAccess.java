package com.reserv.payment.security;

import com.reserv.payment.dto.BookingDto;
import com.reserv.payment.entity.Payment;
import com.reserv.payment.exception.RemoteResourceNotFoundException;
import com.reserv.payment.exception.RemoteServiceUnavailableException;
import com.reserv.payment.feignClient.BookingClient;
import com.reserv.payment.repository.PaymentRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Règles d'accès aux paiements, utilisées par les expressions {@code @PreAuthorize} du contrôleur.
 * Un paiement introuvable est laissé passer pour que le service réponde 404.
 */
@Component
@RequiredArgsConstructor
public class PaymentAccess {

    private final PaymentRepository paymentRepository;
    private final BookingClient bookingClient;

    public boolean isClient(Long clientId, AuthenticatedUser user) {
        return user.isAdmin() || user.id().equals(clientId);
    }

    /** Payer, modifier, supprimer ou demander un remboursement : le client du paiement ou un administrateur. */
    public boolean canManage(Long paymentId, AuthenticatedUser user) {
        return paymentRepository.findById(paymentId)
                .map(payment -> isClient(payment.getClientId(), user))
                .orElse(true);
    }

    /** Consulter : le client du paiement, le prestataire de la réservation ou un administrateur. */
    public boolean canRead(Long paymentId, AuthenticatedUser user) {
        return paymentRepository.findById(paymentId)
                .map(payment -> canRead(payment, user))
                .orElse(true);
    }

    public boolean canReadByBooking(Long bookingId, AuthenticatedUser user) {
        return paymentRepository.findByBookingId(bookingId)
                .map(payment -> canRead(payment, user))
                .orElse(true);
    }

    private boolean canRead(Payment payment, AuthenticatedUser user) {
        return isClient(payment.getClientId(), user) || user.isProvider() && isProviderOf(payment, user);
    }

    /** booking-service ne montre une réservation qu'à son propre prestataire : on lui pose la question avec le jeton. */
    private boolean isProviderOf(Payment payment, AuthenticatedUser user) {
        BookingDto booking;
        try {
            booking = bookingClient.findById(user.authorization(), payment.getBookingId());
        } catch (RuntimeException ex) {
            for (Throwable t = ex; t != null; t = t.getCause()) {
                if (t instanceof FeignException.Forbidden || t instanceof FeignException.Unauthorized
                        || t instanceof RemoteResourceNotFoundException) {
                    return false;
                }
            }
            throw new RemoteServiceUnavailableException("Service booking-service indisponible", ex);
        }
        // Mode dégradé (fallback Resilience4j) : le droit d'accès ne peut pas être vérifié
        if (booking == null || booking.status() == null) {
            throw new RemoteServiceUnavailableException("Service booking-service indisponible");
        }
        return true;
    }
}

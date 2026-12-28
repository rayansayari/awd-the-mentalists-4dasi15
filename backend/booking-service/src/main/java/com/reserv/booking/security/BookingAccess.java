package com.reserv.booking.security;

import com.reserv.booking.client.ProviderClient;
import com.reserv.booking.entity.Booking;
import com.reserv.booking.entity.BookingStatus;
import com.reserv.booking.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Règles d'accès aux réservations, utilisées par les expressions {@code @PreAuthorize} du contrôleur.
 * Une réservation introuvable est laissée passer pour que le service réponde 404.
 */
@Component
@RequiredArgsConstructor
public class BookingAccess {

    private final BookingRepository bookingRepository;
    private final ProviderClient providerClient;

    public boolean isClient(Long clientId, AuthenticatedUser user) {
        return user.isAdmin() || user.id().equals(clientId);
    }

    /**
     * {@code providerId} est l'identifiant de la fiche prestataire, pas celui du compte :
     * le Provider Service indique à quel compte elle appartient.
     */
    public boolean isProvider(Long providerId, AuthenticatedUser user) {
        return user.isAdmin() || user.isProvider() && providerClient.findBookingInfo(providerId)
                .map(provider -> user.id().equals(provider.getUserId()))
                .orElse(false);
    }

    /** Le client de la réservation, son prestataire ou un administrateur. */
    public boolean canAccess(Long bookingId, AuthenticatedUser user) {
        return bookingRepository.findById(bookingId)
                .map(booking -> isClient(booking.getClientId(), user) || isProvider(booking.getProviderId(), user))
                .orElse(true);
    }

    /**
     * Le client peut déplacer ou annuler sa réservation. La confirmer sans paiement ou la terminer
     * est réservé au prestataire et à l'administrateur.
     */
    public boolean canUpdate(Long bookingId, BookingStatus requestedStatus, AuthenticatedUser user) {
        return bookingRepository.findById(bookingId)
                .map(booking -> isProvider(booking.getProviderId(), user)
                        || isClient(booking.getClientId(), user) && isClientStatus(booking, requestedStatus))
                .orElse(true);
    }

    public boolean canComplete(Long bookingId, AuthenticatedUser user) {
        return bookingRepository.findById(bookingId)
                .map(booking -> isProvider(booking.getProviderId(), user))
                .orElse(true);
    }

    private boolean isClientStatus(Booking booking, BookingStatus requestedStatus) {
        return requestedStatus == null
                || requestedStatus == BookingStatus.CANCELLED
                || requestedStatus == booking.getStatus();
    }
}

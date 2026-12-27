package com.reserv.booking.service;

import java.util.Optional;
import java.util.function.Supplier;
import com.reserv.booking.client.dto.ProviderPublicProfile;
import lombok.extern.slf4j.Slf4j;
import com.reserv.booking.client.CatalogueClient;
import com.reserv.booking.client.ProviderClient;
import com.reserv.booking.client.UserClient;
import com.reserv.booking.client.dto.CatalogServiceInfo;
import com.reserv.booking.client.dto.ProviderAvailabilityInfo;
import com.reserv.booking.client.dto.ProviderBookingInfo;
import com.reserv.booking.client.dto.UserInfo;
import com.reserv.booking.dto.BookingCreateRequest;
import com.reserv.booking.dto.BookingUpdateRequest;
import com.reserv.booking.entity.Booking;
import com.reserv.booking.entity.BookingStatus;
import com.reserv.booking.exception.BookingConflictException;
import com.reserv.booking.exception.InvalidBookingException;
import com.reserv.booking.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Orchestrateur des vérifications synchrones REST auprès du User Service,
 * du Service Catalogue et du Provider Service.
 */
@Slf4j
@Service
public class BookingExternalValidator {

    private final UserClient userClient;
    private final CatalogueClient catalogueClient;
    private final ProviderClient providerClient;
    private final boolean validationEnabled;

    public BookingExternalValidator(
            UserClient userClient,
            CatalogueClient catalogueClient,
            ProviderClient providerClient,
            @Value("${booking.sync.validation-enabled:true}") boolean validationEnabled
    ) {
        this.userClient = userClient;
        this.catalogueClient = catalogueClient;
        this.providerClient = providerClient;
        this.validationEnabled = validationEnabled;
    }

    /**
     * Le prix vient toujours du Service Catalogue : celui envoyé par l'appelant est ignoré.
     */
    public BigDecimal validateAndResolvePriceForCreate(BookingCreateRequest request) {
        if (!validationEnabled) {
            return requirePrice(validateService(request.getServiceId()));
        }

        validateClient(request.getClientId());
        CatalogServiceInfo service = validateService(request.getServiceId());
        validateProviderAvailability(
                request.getProviderId(),
                request.getBookingDate(),
                request.getStartTime(),
                request.getEndTime()
        );

        return requirePrice(service);
    }

    /**
     * Le prix convenu à la réservation est conservé ; il n'est relu dans le catalogue que si la prestation change.
     */
    public BigDecimal validateAndResolvePriceForUpdate(Booking existingBooking, BookingUpdateRequest request) {
        Long targetServiceId = request.getServiceId() != null
                ? request.getServiceId()
                : existingBooking.getServiceId();
        boolean sameService = targetServiceId.equals(existingBooking.getServiceId());

        if (!validationEnabled) {
            return sameService ? existingBooking.getTotalPrice() : requirePrice(validateService(targetServiceId));
        }

        CatalogServiceInfo service = validateService(targetServiceId);

        if (request.getStatus() != BookingStatus.CANCELLED) {
            validateProviderAvailability(
                    existingBooking.getProviderId(),
                    request.getBookingDate(),
                    request.getStartTime(),
                    request.getEndTime()
            );
        }

        return sameService ? existingBooking.getTotalPrice() : requirePrice(service);
    }

    private void validateClient(Long clientId) {
        UserInfo user = userClient.findById(clientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Client introuvable dans le User Service avec l'id : " + clientId));
        if (!user.isClient()) {
            throw new InvalidBookingException(
                    "L'utilisateur " + clientId + " n'a pas le rôle CLIENT");
        }
    }

    private CatalogServiceInfo validateService(Long serviceId) {
        CatalogServiceInfo service = catalogueClient.findServiceById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Prestation introuvable dans le Service Catalogue avec l'id : " + serviceId));
        if (!service.isAvailable()) {
            throw new BookingConflictException(
                    "La prestation " + serviceId + " est actuellement indisponible");
        }
        return service;
    }

    private void validateProviderAvailability(
            Long providerId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        ProviderBookingInfo provider = providerClient.findBookingInfo(providerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Prestataire introuvable dans le Provider Service avec l'id : " + providerId));
        if (!provider.isProviderActive()) {
            throw new BookingConflictException(
                    "Le prestataire " + providerId + " n'est pas actif (statut : " + provider.getStatus() + ")");
        }

        List<ProviderAvailabilityInfo> availabilities = provider.getAvailabilities();
        if (availabilities != null && !availabilities.isEmpty()) {
            DayOfWeek requestedDay = bookingDate.getDayOfWeek();
            boolean slotCovered = availabilities.stream()
                    .anyMatch(slot -> Boolean.TRUE.equals(slot.getIsAvailable())
                            && slot.getDayOfWeek() == requestedDay
                            && slot.getStartTime() != null
                            && slot.getEndTime() != null
                            && !slot.getStartTime().isAfter(startTime)
                            && !slot.getEndTime().isBefore(endTime));
            if (!slotCovered) {
                throw new BookingConflictException(
                        "Le prestataire " + providerId + " n'est pas disponible sur ce créneau horaire");
            }
        }
    }

    private BigDecimal requirePrice(CatalogServiceInfo service) {
        if (service.getPrice() == null) {
            throw new InvalidBookingException("La prestation " + service.getId() + " n'a pas de prix dans le catalogue");
        }
        return service.getPrice();
    }

    /**
     * Nom affichable du prestataire. Une panne ne bloque pas la réservation : le nom reste alors vide.
     */
    public Optional<String> findProviderName(Long providerId) {
        return findNameQuietly("prestataire", providerId,
                () -> providerClient.findPublicProfile(providerId).map(ProviderPublicProfile::professionalName));
    }

    /**
     * Nom affichable de la prestation. Une panne ne bloque pas la réservation : le nom reste alors vide.
     */
    public Optional<String> findServiceName(Long serviceId) {
        return findNameQuietly("prestation", serviceId,
                () -> catalogueClient.findServiceById(serviceId).map(CatalogServiceInfo::getName));
    }

    private Optional<String> findNameQuietly(String label, Long id, Supplier<Optional<String>> lookup) {
        if (!validationEnabled) {
            return Optional.empty();
        }
        try {
            return lookup.get();
        } catch (RuntimeException ex) {
            log.warn("Nom introuvable pour {} {} : {}", label, id, ex.getMessage());
            return Optional.empty();
        }
    }
}

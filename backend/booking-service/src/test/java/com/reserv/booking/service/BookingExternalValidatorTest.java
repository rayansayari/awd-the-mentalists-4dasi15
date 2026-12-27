package com.reserv.booking.service;

import com.reserv.booking.client.dto.ProviderPublicProfile;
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
import com.reserv.booking.exception.BookingConflictException;
import com.reserv.booking.exception.InvalidBookingException;
import com.reserv.booking.exception.ResourceNotFoundException;
import com.reserv.booking.exception.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingExternalValidatorTest {

    @Mock
    private UserClient userClient;

    @Mock
    private CatalogueClient catalogueClient;

    @Mock
    private ProviderClient providerClient;

    private BookingExternalValidator validator;

    private LocalDate futureDate;

    @BeforeEach
    void setUp() {
        validator = new BookingExternalValidator(userClient, catalogueClient, providerClient, true);
        futureDate = LocalDate.now().plusDays(3);
    }

    @Test
    @DisplayName("Résout automatiquement le prix depuis le Service Catalogue si totalPrice est omis")
    void resolvesCatalogPriceWhenMissing() {
        BookingCreateRequest request = baseRequest(null);

        when(userClient.findById(7L)).thenReturn(Optional.of(
                UserInfo.builder().id(7L).role("CLIENT").build()));
        when(catalogueClient.findServiceById(3L)).thenReturn(Optional.of(
                CatalogServiceInfo.builder().id(3L).price(new BigDecimal("45.000")).status("AVAILABLE").build()));
        when(providerClient.findBookingInfo(15L)).thenReturn(Optional.of(
                ProviderBookingInfo.builder()
                        .id(15L)
                        .status("ACTIVE")
                        .active(true)
                        .availabilities(List.of(ProviderAvailabilityInfo.builder()
                                .dayOfWeek(futureDate.getDayOfWeek())
                                .startTime(LocalTime.of(8, 0))
                                .endTime(LocalTime.of(18, 0))
                                .isAvailable(true)
                                .build()))
                        .build()));

        BigDecimal price = validator.validateAndResolvePriceForCreate(request);

        assertEquals(new BigDecimal("45.000"), price);
    }

    @Test
    @DisplayName("Retourne 404 si le client n'existe pas dans User Service")
    void throwsNotFoundWhenClientMissing() {
        BookingCreateRequest request = baseRequest(new BigDecimal("25.000"));
        when(userClient.findById(7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> validator.validateAndResolvePriceForCreate(request));
    }

    @Test
    @DisplayName("Retourne 400 si l'utilisateur n'a pas le rôle CLIENT")
    void throwsInvalidWhenUserNotClient() {
        BookingCreateRequest request = baseRequest(new BigDecimal("25.000"));
        when(userClient.findById(7L)).thenReturn(Optional.of(
                UserInfo.builder().id(7L).role("PROVIDER").build()));

        assertThrows(InvalidBookingException.class, () -> validator.validateAndResolvePriceForCreate(request));
    }

    @Test
    @DisplayName("Retourne 409 si le créneau demandé est hors disponibilités du prestataire")
    void throwsConflictWhenProviderUnavailableForSlot() {
        BookingCreateRequest request = baseRequest(new BigDecimal("25.000"));

        when(userClient.findById(7L)).thenReturn(Optional.of(
                UserInfo.builder().id(7L).role("CLIENT").build()));
        when(catalogueClient.findServiceById(3L)).thenReturn(Optional.of(
                CatalogServiceInfo.builder().id(3L).price(new BigDecimal("25.000")).status("AVAILABLE").build()));
        when(providerClient.findBookingInfo(15L)).thenReturn(Optional.of(
                ProviderBookingInfo.builder()
                        .id(15L)
                        .status("ACTIVE")
                        .active(true)
                        .availabilities(List.of(ProviderAvailabilityInfo.builder()
                                .dayOfWeek(futureDate.getDayOfWeek())
                                .startTime(LocalTime.of(14, 0))
                                .endTime(LocalTime.of(18, 0))
                                .isAvailable(true)
                                .build()))
                        .build()));

        assertThrows(BookingConflictException.class, () -> validator.validateAndResolvePriceForCreate(request));
    }

    @Test
    @DisplayName("Propage 503 si un microservice distant est indisponible")
    void propagatesServiceUnavailable() {
        BookingCreateRequest request = baseRequest(new BigDecimal("25.000"));
        when(userClient.findById(7L)).thenThrow(new ServiceUnavailableException("User Service indisponible"));

        assertThrows(ServiceUnavailableException.class, () -> validator.validateAndResolvePriceForCreate(request));
    }

    @Test
    @DisplayName("Le prix envoyé par le client est ignoré : celui du catalogue s'applique")
    void ignoresPriceSentByClient() {
        when(userClient.findById(7L)).thenReturn(Optional.of(UserInfo.builder().id(7L).role("CLIENT").build()));
        when(catalogueClient.findServiceById(3L)).thenReturn(Optional.of(service(3L, "45.000")));
        when(providerClient.findBookingInfo(15L)).thenReturn(Optional.of(activeProvider()));

        assertEquals(new BigDecimal("45.000"),
                validator.validateAndResolvePriceForCreate(baseRequest(new BigDecimal("1.000"))));
    }

    @Test
    @DisplayName("Le prix vient du catalogue même quand les autres vérifications sont désactivées")
    void ignoresPriceSentByClientWhenValidationDisabled() {
        validator = new BookingExternalValidator(userClient, catalogueClient, providerClient, false);
        when(catalogueClient.findServiceById(3L)).thenReturn(Optional.of(service(3L, "45.000")));

        assertEquals(new BigDecimal("45.000"),
                validator.validateAndResolvePriceForCreate(baseRequest(new BigDecimal("1.000"))));
    }

    @Test
    @DisplayName("Modification : prix convenu conservé, relu dans le catalogue si la prestation change")
    void resolvesPriceForUpdate() {
        Booking booking = Booking.builder().serviceId(3L).providerId(15L).totalPrice(new BigDecimal("45.000")).build();
        when(catalogueClient.findServiceById(3L)).thenReturn(Optional.of(service(3L, "60.000")));
        when(catalogueClient.findServiceById(4L)).thenReturn(Optional.of(service(4L, "90.000")));
        when(providerClient.findBookingInfo(15L)).thenReturn(Optional.of(activeProvider()));

        assertEquals(new BigDecimal("45.000"), validator.validateAndResolvePriceForUpdate(booking, update(null)));
        assertEquals(new BigDecimal("90.000"), validator.validateAndResolvePriceForUpdate(booking, update(4L)));
    }

    private BookingUpdateRequest update(Long serviceId) {
        return BookingUpdateRequest.builder()
                .serviceId(serviceId)
                .bookingDate(futureDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(11, 0))
                .totalPrice(new BigDecimal("1.000"))
                .build();
    }

    private CatalogServiceInfo service(Long id, String price) {
        return CatalogServiceInfo.builder().id(id).price(new BigDecimal(price)).status("AVAILABLE").build();
    }

    private ProviderBookingInfo activeProvider() {
        return ProviderBookingInfo.builder().id(15L).active(true).availabilities(List.of()).build();
    }

    private BookingCreateRequest baseRequest(BigDecimal price) {
        return BookingCreateRequest.builder()
                .clientId(7L)
                .providerId(15L)
                .serviceId(3L)
                .bookingDate(futureDate)
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(11, 0))
                .totalPrice(price)
                .build();
    }

    @Test
    @DisplayName("Récupère le nom du prestataire, sans bloquer si le Provider Service est en panne")
    void findsProviderNameWithoutBlocking() {
        when(providerClient.findPublicProfile(15L)).thenReturn(Optional.of(new ProviderPublicProfile(15L, "Sami Trabelsi")));
        when(providerClient.findPublicProfile(16L)).thenThrow(new ServiceUnavailableException("Down"));

        assertEquals(Optional.of("Sami Trabelsi"), validator.findProviderName(15L));
        assertEquals(Optional.empty(), validator.findProviderName(16L));
    }
}

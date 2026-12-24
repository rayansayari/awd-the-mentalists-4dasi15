package com.reserv.booking.event;

import com.reserv.booking.entity.Booking;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fabrique centralisée des enveloppes d'événements {@link BookingEvent} conformes au contrat RE'SERV.
 */
final class BookingEventFactory {

    private BookingEventFactory() {
    }

    static BookingEvent bookingCreated(Booking booking) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", booking.getId());
        data.put("clientId", booking.getClientId());
        data.put("providerId", booking.getProviderId());
        data.put("serviceId", booking.getServiceId());
        data.put("bookingDate", booking.getBookingDate());
        data.put("startTime", booking.getStartTime());
        data.put("endTime", booking.getEndTime());
        data.put("totalPrice", booking.getTotalPrice());
        data.put("status", booking.getStatus());
        return wrap("BookingCreated", data);
    }

    static BookingEvent bookingConfirmed(Booking booking) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", booking.getId());
        data.put("clientId", booking.getClientId());
        data.put("providerId", booking.getProviderId());
        data.put("bookingDate", booking.getBookingDate());
        data.put("startTime", booking.getStartTime());
        data.put("endTime", booking.getEndTime());
        data.put("status", booking.getStatus());
        return wrap("BookingConfirmed", data);
    }

    static BookingEvent bookingCancelled(Booking booking, String reason) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", booking.getId());
        data.put("clientId", booking.getClientId());
        data.put("providerId", booking.getProviderId());
        data.put("totalPrice", booking.getTotalPrice());
        data.put("status", booking.getStatus());
        data.put("reason", reason != null && !reason.isBlank() ? reason : "Annulation de la réservation");
        return wrap("BookingCancelled", data);
    }

    static BookingEvent bookingCompleted(Booking booking) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bookingId", booking.getId());
        data.put("clientId", booking.getClientId());
        data.put("providerId", booking.getProviderId());
        data.put("serviceId", booking.getServiceId());
        data.put("status", booking.getStatus());
        return wrap("BookingCompleted", data);
    }

    private static BookingEvent wrap(String eventType, Map<String, Object> data) {
        return BookingEvent.builder()
                .eventId("evt-" + UUID.randomUUID())
                .eventType(eventType)
                .data(data)
                .build();
    }
}

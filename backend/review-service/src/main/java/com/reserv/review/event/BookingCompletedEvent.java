package com.reserv.review.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Événement booking.completed reçu du Booking Service (enveloppe RE'SERV {eventId, eventType, data}).
 * Seuls les champs utiles au Review Service sont lus, les autres (serviceId...) sont ignorés.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingCompletedEvent {

    public static final String EVENT_TYPE = "BookingCompleted";

    private String eventId;
    private String eventType;
    private Data data;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Data {

        private Long bookingId;
        private Long clientId;
        private Long providerId;
        private String status;
    }
}

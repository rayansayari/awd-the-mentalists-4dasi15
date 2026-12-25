package com.reserv.payment.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

/**
 * Enveloppe standard d'événement asynchrone RE'SERV ({eventId, eventType, data}),
 * compatible avec BookingEvent dans booking-service.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentEvent {

    private String eventId;
    private String eventType;
    private Map<String, Object> data;
}
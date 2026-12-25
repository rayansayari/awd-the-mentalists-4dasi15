package com.reserv.review.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Vue minimale d'une réservation renvoyée par le Booking Service (GET /api/bookings/{id}).
 * Seuls les champs utiles au Review Service sont lus, les autres sont ignorés.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class BookingInfo {

    private Long id;
    private Long clientId;
    private Long providerId;
    private String status;

    /**
     * Indique si la prestation est terminée (statut COMPLETED côté Booking Service).
     */
    public boolean isCompleted() {
        return "COMPLETED".equalsIgnoreCase(status);
    }
}

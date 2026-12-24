package com.reserv.booking.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * Vue consolidée d'un prestataire renvoyée par le Provider Service (GET /api/providers/{id}/booking-info).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProviderBookingInfo {

    private Long id;
    private Long userId;
    private String status;
    private boolean active;
    private List<ProviderAvailabilityInfo> availabilities;

    public boolean isProviderActive() {
        return active || "ACTIVE".equalsIgnoreCase(status);
    }
}

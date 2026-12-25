package com.reserv.review.event;

import com.reserv.review.entity.ProviderRatingSummary;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Événement review.rating-updated destiné au Provider Service (enveloppe RE'SERV {eventId, eventType, data}).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RatingUpdatedEvent {

    public static final String EVENT_TYPE = "ReviewRatingUpdated";

    private String eventId;
    private String eventType;
    private Data data;

    public static RatingUpdatedEvent of(ProviderRatingSummary summary) {
        return RatingUpdatedEvent.builder()
                .eventId("evt-" + UUID.randomUUID())
                .eventType(EVENT_TYPE)
                .data(Data.builder()
                        .providerId(summary.getProviderId())
                        .averageRating(summary.getAverageRating())
                        .ratingCount(summary.getRatingCount())
                        .build())
                .build();
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Data {

        private Long providerId;
        private BigDecimal averageRating;
        private Integer ratingCount;
    }
}

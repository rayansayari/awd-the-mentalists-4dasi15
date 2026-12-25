package com.reserv.review.service;

import com.reserv.review.client.BookingClient;
import com.reserv.review.client.BookingInfo;
import com.reserv.review.dto.ReviewCreateRequest;
import com.reserv.review.dto.ReviewResponse;
import com.reserv.review.entity.ProviderRatingSummary;
import com.reserv.review.entity.Review;
import com.reserv.review.entity.ReviewStatus;
import com.reserv.review.entity.ReviewableBooking;
import com.reserv.review.event.RatingUpdatedEvent;
import com.reserv.review.exception.ForbiddenException;
import com.reserv.review.exception.InvalidReviewException;
import com.reserv.review.exception.ReviewConflictException;
import com.reserv.review.exception.ServiceUnavailableException;
import com.reserv.review.exception.UnauthorizedException;
import com.reserv.review.repository.ProviderRatingSummaryRepository;
import com.reserv.review.repository.ReviewRepository;
import com.reserv.review.repository.ReviewableBookingRepository;
import com.reserv.review.service.impl.ReviewServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final Long CLIENT_ID = 7L;
    private static final Long PROVIDER_ID = 15L;
    private static final Long BOOKING_ID = 42L;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private ProviderRatingSummaryRepository summaryRepository;

    @Mock
    private ReviewableBookingRepository reviewableBookingRepository;

    @Mock
    private BookingClient bookingClient;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    private BookingInfo booking;
    private ReviewCreateRequest request;

    @BeforeEach
    void setUp() {
        booking = BookingInfo.builder()
                .id(BOOKING_ID)
                .clientId(CLIENT_ID)
                .providerId(PROVIDER_ID)
                .status("COMPLETED")
                .build();

        request = ReviewCreateRequest.builder()
                .bookingId(BOOKING_ID)
                .providerId(PROVIDER_ID)
                .rating(5)
                .comment("Prestation impeccable et ponctuelle.")
                .build();
    }

    @Test
    @DisplayName("Publier un avis sur une réservation terminée recalcule la moyenne")
    void createReview_success() {
        when(bookingClient.findById(BOOKING_ID)).thenReturn(Optional.of(booking));
        when(reviewRepository.existsByBookingId(BOOKING_ID)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> {
            Review review = invocation.getArgument(0);
            review.setId(11L);
            review.setCreatedAt(LocalDateTime.now());
            return review;
        });
        when(reviewRepository.countByProviderIdAndStatus(PROVIDER_ID, ReviewStatus.PUBLISHED)).thenReturn(1L);
        when(reviewRepository.averageRatingByProviderIdAndStatus(PROVIDER_ID, ReviewStatus.PUBLISHED)).thenReturn(5.0);
        when(summaryRepository.findByIdForUpdate(PROVIDER_ID)).thenReturn(Optional.empty());
        when(summaryRepository.save(any(ProviderRatingSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReviewResponse response = reviewService.createReview(CLIENT_ID, request);

        assertEquals(11L, response.getId());
        assertEquals(CLIENT_ID, response.getClientId());
        assertEquals(ReviewStatus.PUBLISHED, response.getStatus());
        verify(summaryRepository).save(any(ProviderRatingSummary.class));
        verify(eventPublisher).publishEvent(any(RatingUpdatedEvent.class));
    }

    @Test
    @DisplayName("Un avis est refusé (403) si la réservation n'est pas terminée")
    void createReview_bookingNotCompleted_forbidden() {
        booking.setStatus("CONFIRMED");
        when(bookingClient.findById(BOOKING_ID)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> reviewService.createReview(CLIENT_ID, request));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un avis est refusé (403) si la réservation est introuvable")
    void createReview_bookingNotFound_forbidden() {
        when(bookingClient.findById(BOOKING_ID)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> reviewService.createReview(CLIENT_ID, request));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un avis est refusé (403) si la réservation appartient à un autre client")
    void createReview_notOwner_forbidden() {
        when(bookingClient.findById(BOOKING_ID)).thenReturn(Optional.of(booking));

        assertThrows(ForbiddenException.class, () -> reviewService.createReview(99L, request));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un avis est refusé (400) si le prestataire ne correspond pas à la réservation")
    void createReview_providerMismatch_badRequest() {
        request.setProviderId(999L);
        when(bookingClient.findById(BOOKING_ID)).thenReturn(Optional.of(booking));

        assertThrows(InvalidReviewException.class, () -> reviewService.createReview(CLIENT_ID, request));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un second avis pour la même réservation est refusé (409)")
    void createReview_alreadyReviewed_conflict() {
        when(bookingClient.findById(BOOKING_ID)).thenReturn(Optional.of(booking));
        when(reviewRepository.existsByBookingId(BOOKING_ID)).thenReturn(true);

        assertThrows(ReviewConflictException.class, () -> reviewService.createReview(CLIENT_ID, request));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Une note hors de 1..5 est refusée (400)")
    void createReview_invalidRating_badRequest() {
        request.setRating(6);

        assertThrows(InvalidReviewException.class, () -> reviewService.createReview(CLIENT_ID, request));
    }

    @Test
    @DisplayName("Sans utilisateur authentifié, la publication est refusée (401)")
    void createReview_unauthenticated() {
        assertThrows(UnauthorizedException.class, () -> reviewService.createReview(null, request));
    }

    @Test
    @DisplayName("Si le Booking Service est indisponible, l'erreur 503 est propagée")
    void createReview_bookingServiceDown() {
        when(bookingClient.findById(BOOKING_ID)).thenThrow(new ServiceUnavailableException("indisponible"));

        assertThrows(ServiceUnavailableException.class, () -> reviewService.createReview(CLIENT_ID, request));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    @DisplayName("Seul un administrateur peut masquer un avis (403 sinon)")
    void hideReview_nonAdmin_forbidden() {
        assertThrows(ForbiddenException.class, () -> reviewService.hideReview(11L, "CLIENT"));
    }

    @Test
    @DisplayName("Supprimer le dernier avis remet la moyenne à 0")
    void deleteReview_recomputesToZero() {
        Review review = Review.builder()
                .id(11L).bookingId(BOOKING_ID).clientId(CLIENT_ID).providerId(PROVIDER_ID)
                .rating(5).status(ReviewStatus.PUBLISHED).createdAt(LocalDateTime.now())
                .build();
        when(reviewRepository.findById(11L)).thenReturn(Optional.of(review));
        when(reviewRepository.countByProviderIdAndStatus(PROVIDER_ID, ReviewStatus.PUBLISHED)).thenReturn(0L);
        when(reviewRepository.averageRatingByProviderIdAndStatus(PROVIDER_ID, ReviewStatus.PUBLISHED)).thenReturn(null);
        ProviderRatingSummary existing = ProviderRatingSummary.builder()
                .providerId(PROVIDER_ID).averageRating(new BigDecimal("5.00")).ratingCount(1).build();
        when(summaryRepository.findByIdForUpdate(PROVIDER_ID)).thenReturn(Optional.of(existing));
        when(summaryRepository.save(any(ProviderRatingSummary.class))).thenAnswer(invocation -> invocation.getArgument(0));

        reviewService.deleteReview(11L, CLIENT_ID, "CLIENT");

        assertEquals(ReviewStatus.DELETED, review.getStatus());
        assertEquals(0, existing.getRatingCount());
        assertEquals(0, existing.getAverageRating().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Une réservation connue par booking.completed n'appelle pas le Booking Service")
    void checkEligibility_usesReceivedEvent() {
        when(reviewableBookingRepository.findById(BOOKING_ID)).thenReturn(Optional.of(ReviewableBooking.builder()
                .bookingId(BOOKING_ID).clientId(CLIENT_ID).providerId(PROVIDER_ID)
                .completedAt(LocalDateTime.now()).reviewed(false).build()));

        assertTrue(reviewService.checkEligibility(BOOKING_ID, CLIENT_ID).isEligible());
        verifyNoInteractions(bookingClient);
    }
}

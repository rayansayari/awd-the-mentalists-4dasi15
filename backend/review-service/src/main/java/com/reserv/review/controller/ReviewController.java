package com.reserv.review.controller;

import com.reserv.review.dto.EligibilityResponse;
import com.reserv.review.dto.RatingSummaryResponse;
import com.reserv.review.dto.ReviewCreateRequest;
import com.reserv.review.dto.ReviewResponse;
import com.reserv.review.dto.ReviewUpdateRequest;
import com.reserv.review.security.AuthenticatedUser;
import com.reserv.review.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API REST du Review Service.
 * L'identité de l'utilisateur authentifié est extraite du jeton JWT Keycloak vérifié.
 */
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ReviewCreateRequest request
    ) {
        ReviewResponse created = reviewService.createReview(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReviewResponse> getReviewById(@PathVariable Long id) {
        return ResponseEntity.ok(reviewService.getReviewById(id));
    }

    @GetMapping("/provider/{providerId}")
    public ResponseEntity<List<ReviewResponse>> getReviewsByProvider(@PathVariable Long providerId) {
        return ResponseEntity.ok(reviewService.getReviewsByProvider(providerId));
    }

    @GetMapping("/provider/{providerId}/summary")
    public ResponseEntity<RatingSummaryResponse> getProviderSummary(@PathVariable Long providerId) {
        return ResponseEntity.ok(reviewService.getProviderSummary(providerId));
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<ReviewResponse>> getReviewsByClient(
            @PathVariable Long clientId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(reviewService.getReviewsByClient(clientId, user.id(), user.role()));
    }

    @GetMapping("/booking/{bookingId}/eligibility")
    public ResponseEntity<EligibilityResponse> checkEligibility(
            @PathVariable Long bookingId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(reviewService.checkEligibility(bookingId, user.id()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReviewResponse> updateReview(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ReviewUpdateRequest request
    ) {
        return ResponseEntity.ok(reviewService.updateReview(id, user.id(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteReview(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        reviewService.deleteReview(id, user.id(), user.role());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/hide")
    public ResponseEntity<ReviewResponse> hideReview(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(reviewService.hideReview(id, user.role()));
    }
}

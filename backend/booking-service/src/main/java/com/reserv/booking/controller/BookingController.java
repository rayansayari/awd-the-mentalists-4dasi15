package com.reserv.booking.controller;

import com.reserv.booking.dto.BookingCreateRequest;
import com.reserv.booking.dto.BookingResponse;
import com.reserv.booking.dto.BookingUpdateRequest;
import com.reserv.booking.dto.CancelBookingRequest;
import com.reserv.booking.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @PreAuthorize("@bookingAccess.isClient(#request.clientId, principal)")
    public ResponseEntity<BookingResponse> createBooking(@Valid @RequestBody BookingCreateRequest request) {
        BookingResponse created = bookingService.createBooking(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<BookingResponse>> getAllBookings() {
        return ResponseEntity.ok(bookingService.getAllBookings());
    }

    @GetMapping("/{id}")
    @PreAuthorize("@bookingAccess.canAccess(#id, principal)")
    public ResponseEntity<BookingResponse> getBookingById(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.getBookingById(id));
    }

    @GetMapping("/client/{clientId}")
    @PreAuthorize("@bookingAccess.isClient(#clientId, principal)")
    public ResponseEntity<List<BookingResponse>> getBookingsByClientId(@PathVariable Long clientId) {
        return ResponseEntity.ok(bookingService.getBookingsByClientId(clientId));
    }

    @GetMapping("/provider/{providerId}")
    @PreAuthorize("@bookingAccess.isProvider(#providerId, principal)")
    public ResponseEntity<List<BookingResponse>> getBookingsByProviderId(@PathVariable Long providerId) {
        return ResponseEntity.ok(bookingService.getBookingsByProviderId(providerId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@bookingAccess.canUpdate(#id, #request.status, principal)")
    public ResponseEntity<BookingResponse> updateBooking(
            @PathVariable Long id,
            @Valid @RequestBody BookingUpdateRequest request
    ) {
        return ResponseEntity.ok(bookingService.updateBooking(id, request));
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("@bookingAccess.canAccess(#id, principal)")
    public ResponseEntity<BookingResponse> cancelBooking(
            @PathVariable Long id,
            @RequestBody(required = false) CancelBookingRequest request
    ) {
        String reason = (request != null) ? request.getReason() : null;
        return ResponseEntity.ok(bookingService.cancelBooking(id, reason));
    }

    @PatchMapping("/{id}/complete")
    @PreAuthorize("@bookingAccess.canComplete(#id, principal)")
    public ResponseEntity<BookingResponse> completeBooking(@PathVariable Long id) {
        return ResponseEntity.ok(bookingService.completeBooking(id));
    }

    @GetMapping("/provider/{providerId}/planning")
    @PreAuthorize("@bookingAccess.isProvider(#providerId, principal)")
    public ResponseEntity<List<BookingResponse>> getProviderPlanning(
            @PathVariable Long providerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(bookingService.getProviderPlanning(providerId, date));
    }

    @GetMapping("/client/{clientId}/planning")
    @PreAuthorize("@bookingAccess.isClient(#clientId, principal)")
    public ResponseEntity<List<BookingResponse>> getClientPlanning(
            @PathVariable Long clientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(bookingService.getClientPlanning(clientId, date));
    }
}

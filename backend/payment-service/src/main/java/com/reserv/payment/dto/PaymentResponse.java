package com.reserv.payment.dto;

import com.reserv.payment.entity.Payment;
import com.reserv.payment.entity.PaymentMethod;
import com.reserv.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long bookingId,
        Long clientId,
        Long providerId,
        BigDecimal amount,
        String currency,
        PaymentMethod method,
        PaymentStatus status,
        String idempotencyKey,
        LocalDateTime createdAt
) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(
                p.getId(),
                p.getBookingId(),
                p.getClientId(),
                p.getProviderId(),
                p.getAmount(),
                p.getCurrency(),
                p.getMethod(),
                p.getStatus(),
                p.getIdempotencyKey(),
                p.getCreatedAt()
        );
    }
}
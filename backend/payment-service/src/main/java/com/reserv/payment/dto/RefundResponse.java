package com.reserv.payment.dto;

import com.reserv.payment.entity.Refund;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundResponse(
        Long id,
        Long paymentId,
        BigDecimal amount,
        String reason,
        LocalDateTime createdAt
) {

    public static RefundResponse from(Refund r) {
        return new RefundResponse(
                r.getId(),
                r.getPaymentId(),
                r.getAmount(),
                r.getReason(),
                r.getCreatedAt()
        );
    }
}
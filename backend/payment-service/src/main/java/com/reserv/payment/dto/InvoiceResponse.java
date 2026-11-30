package com.reserv.payment.dto;

import com.reserv.payment.entity.Invoice;
import com.reserv.payment.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record InvoiceResponse(
        Long id,
        String number,
        LocalDateTime issuedAt,
        Long paymentId,
        Long bookingId,
        Long clientId,
        BigDecimal amount,
        String currency
) {

    public static InvoiceResponse from(Invoice invoice, Payment payment) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getNumber(),
                invoice.getIssuedAt(),
                payment.getId(),
                payment.getBookingId(),
                payment.getClientId(),
                payment.getAmount(),
                payment.getCurrency()
        );
    }
}
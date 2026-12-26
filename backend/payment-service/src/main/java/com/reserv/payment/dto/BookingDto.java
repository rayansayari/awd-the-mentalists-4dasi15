package com.reserv.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BookingDto(
        Long id,
        Long clientId,
        Long providerId,
        Long serviceId,
        BigDecimal totalPrice,
        String status
) {
}
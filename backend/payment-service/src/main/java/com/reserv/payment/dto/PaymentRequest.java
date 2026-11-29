package com.reserv.payment.dto;

import com.reserv.payment.entity.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentRequest(

        @NotNull(message = "bookingId est obligatoire")
        Long bookingId,

        @NotNull(message = "clientId est obligatoire")
        Long clientId,

        @NotNull(message = "providerId est obligatoire")
        Long providerId,

        @NotNull(message = "amount est obligatoire")
        @Positive(message = "Le montant doit être strictement positif")
        @Digits(integer = 9, fraction = 3, message = "Montant invalide (9 chiffres max, 3 décimales max)")
        BigDecimal amount,

        @NotBlank(message = "currency est obligatoire")
        @Pattern(regexp = "[A-Z]{3}", message = "La devise doit comporter 3 lettres majuscules (ex : TND)")
        String currency,

        @NotNull(message = "method est obligatoire (CARD ou BANK_TRANSFER)")
        PaymentMethod method,

        @NotBlank(message = "idempotencyKey est obligatoire")
        @Size(max = 255, message = "idempotencyKey : 255 caractères max")
        String idempotencyKey
) {
}
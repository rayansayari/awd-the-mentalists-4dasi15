package com.reserv.payment.dto;

import com.reserv.payment.entity.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record PaymentUpdateRequest(

        @NotNull(message = "amount est obligatoire")
        @Positive(message = "Le montant doit être strictement positif")
        @Digits(integer = 9, fraction = 3, message = "Montant invalide (9 chiffres max, 3 décimales max)")
        BigDecimal amount,

        @NotNull(message = "method est obligatoire (CARD ou BANK_TRANSFER)")
        PaymentMethod method
) {
}
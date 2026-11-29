package com.reserv.payment.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundRequest(

        // Optionnel : si absent, on rembourse la totalité du paiement
        @Positive(message = "Le montant du remboursement doit être strictement positif")
        @Digits(integer = 9, fraction = 3, message = "Montant invalide (9 chiffres max, 3 décimales max)")
        BigDecimal amount,

        @Size(max = 255, message = "reason : 255 caractères max")
        String reason
) {
}
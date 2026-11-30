package com.reserv.payment.dto;

import com.reserv.payment.entity.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Demande de paiement pour une réservation")
public record PaymentRequest(

        @Schema(description = "Identifiant de la réservation", example = "101")
        @NotNull(message = "bookingId est obligatoire")
        Long bookingId,

        @Schema(description = "Identifiant du client", example = "7")
        @NotNull(message = "clientId est obligatoire")
        Long clientId,

        @Schema(description = "Identifiant du professionnel", example = "12")
        @NotNull(message = "providerId est obligatoire")
        Long providerId,

        @Schema(description = "Montant à payer", example = "25.000")
        @NotNull(message = "amount est obligatoire")
        @Positive(message = "Le montant doit être strictement positif")
        @Digits(integer = 9, fraction = 3, message = "Montant invalide (9 chiffres max, 3 décimales max)")
        BigDecimal amount,

        @Schema(description = "Devise sur 3 lettres majuscules", example = "TND")
        @NotBlank(message = "currency est obligatoire")
        @Pattern(regexp = "[A-Z]{3}", message = "La devise doit comporter 3 lettres majuscules (ex : TND)")
        String currency,

        @Schema(description = "Moyen de paiement", example = "CARD")
        @NotNull(message = "method est obligatoire (CARD ou BANK_TRANSFER)")
        PaymentMethod method,

        @Schema(description = "Clé unique qui évite les doublons si la requête est rejouée",
                example = "pay-101-001")
        @NotBlank(message = "idempotencyKey est obligatoire")
        @Size(max = 255, message = "idempotencyKey : 255 caractères max")
        String idempotencyKey
) {
}
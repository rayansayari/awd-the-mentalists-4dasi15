package com.reserv.payment.controller;

import com.reserv.payment.dto.InvoiceResponse;
import com.reserv.payment.dto.PaymentRequest;
import com.reserv.payment.dto.PaymentResponse;
import com.reserv.payment.dto.PaymentUpdateRequest;
import com.reserv.payment.dto.RefundRequest;
import com.reserv.payment.dto.RefundResponse;
import com.reserv.payment.security.AuthenticatedUser;
import com.reserv.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Paiements", description = "Paiements, remboursements et factures")
public class PaymentController {

    private final PaymentService paymentService;

    // ---------- CREATE ----------

    @Operation(summary = "Initier ou relancer un paiement",
            description = "Vérifie la réservation en synchrone (OpenFeign + Resilience4j), crée ou relance le paiement, "
                    + "puis publie PaymentSucceeded ou PaymentFailed sur RabbitMQ (awd.events). Le paiement est simulé.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Paiement traité (SUCCEEDED)"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou montant différent du prix de la réservation"),
            @ApiResponse(responseCode = "403", description = "Réservation d'un autre client"),
            @ApiResponse(responseCode = "402", description = "Paiement refusé (montant au-dessus du plafond)"),
            @ApiResponse(responseCode = "404", description = "Réservation introuvable dans booking-service"),
            @ApiResponse(responseCode = "409", description = "Paiement déjà existant ou réservation annulée"),
            @ApiResponse(responseCode = "502", description = "Réponse illisible de booking-service"),
            @ApiResponse(responseCode = "503", description = "Service booking-service indisponible (fallback Resilience4j)")
    })
    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody PaymentRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        PaymentResponse created = paymentService.createPayment(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // ---------- READ ----------

    @Operation(summary = "Lister tous les paiements")
    @ApiResponse(responseCode = "200", description = "Liste des paiements")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<PaymentResponse>> getAllPayments() {
        return ResponseEntity.ok(paymentService.getAllPayments());
    }

    @Operation(summary = "Consulter un paiement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paiement trouvé"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    @GetMapping("/{id}")
    @PreAuthorize("@paymentAccess.canRead(#id, principal)")
    public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id));
    }

    @Operation(summary = "Consulter le paiement d'une réservation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paiement trouvé"),
            @ApiResponse(responseCode = "404", description = "Aucun paiement pour cette réservation")
    })
    @GetMapping("/booking/{bookingId}")
    @PreAuthorize("@paymentAccess.canReadByBooking(#bookingId, principal)")
    public ResponseEntity<PaymentResponse> getPaymentByBookingId(@PathVariable Long bookingId) {
        return ResponseEntity.ok(paymentService.getPaymentByBookingId(bookingId));
    }

    @Operation(summary = "Historique des paiements d'un client")
    @ApiResponse(responseCode = "200", description = "Liste des paiements du client")
    @GetMapping("/client/{clientId}")
    @PreAuthorize("@paymentAccess.isClient(#clientId, principal)")
    public ResponseEntity<List<PaymentResponse>> getPaymentsByClientId(@PathVariable Long clientId) {
        return ResponseEntity.ok(paymentService.getPaymentsByClientId(clientId));
    }

    // ---------- UPDATE ----------

    @Operation(summary = "Modifier un paiement",
            description = "Possible seulement tant que le paiement n'est pas réussi (PENDING ou FAILED).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paiement modifié"),
            @ApiResponse(responseCode = "400", description = "Données invalides"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable"),
            @ApiResponse(responseCode = "409", description = "Paiement déjà réussi ou remboursé")
    })
    @PutMapping("/{id}")
    @PreAuthorize("@paymentAccess.canManage(#id, principal)")
    public ResponseEntity<PaymentResponse> updatePayment(@PathVariable Long id,
                                                         @Valid @RequestBody PaymentUpdateRequest request) {
        return ResponseEntity.ok(paymentService.updatePayment(id, request));
    }

    // ---------- DELETE ----------

    @Operation(summary = "Supprimer un paiement",
            description = "Possible seulement tant que le paiement n'est pas réussi (PENDING ou FAILED).")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Paiement supprimé"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable"),
            @ApiResponse(responseCode = "409", description = "Paiement déjà réussi ou remboursé")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("@paymentAccess.canManage(#id, principal)")
    public ResponseEntity<Void> deletePayment(@PathVariable Long id) {
        paymentService.deletePayment(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- REFUNDS ----------

    @Operation(summary = "Rembourser un paiement",
            description = "Le corps est optionnel : sans montant, la totalité du reste est remboursée. "
                    + "Publie PaymentRefunded sur RabbitMQ (awd.events).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Remboursement effectué"),
            @ApiResponse(responseCode = "400", description = "Paiement non réussi ou montant trop élevé"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable"),
            @ApiResponse(responseCode = "409", description = "Paiement déjà remboursé")
    })
    @PostMapping("/{id}/refund")
    @PreAuthorize("@paymentAccess.canManage(#id, principal)")
    public ResponseEntity<RefundResponse> refundPayment(@PathVariable Long id,
                                                        @Valid @RequestBody(required = false) RefundRequest request) {
        RefundResponse refund = paymentService.refundPayment(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(refund);
    }

    @Operation(summary = "Remboursements d'un paiement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des remboursements"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    @GetMapping("/{id}/refunds")
    @PreAuthorize("@paymentAccess.canRead(#id, principal)")
    public ResponseEntity<List<RefundResponse>> getRefunds(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getRefunds(id));
    }

    // ---------- INVOICE ----------

    @Operation(summary = "Obtenir la facture d'un paiement",
            description = "La facture est générée à la première demande, puis réutilisée.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Facture"),
            @ApiResponse(responseCode = "400", description = "Le paiement n'est pas réussi"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    @GetMapping("/{id}/invoice")
    @PreAuthorize("@paymentAccess.canRead(#id, principal)")
    public ResponseEntity<InvoiceResponse> getInvoice(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getInvoice(id));
    }
}
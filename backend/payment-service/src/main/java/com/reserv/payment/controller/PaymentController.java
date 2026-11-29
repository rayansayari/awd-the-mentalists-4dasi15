package com.reserv.payment.controller;

import com.reserv.payment.dto.InvoiceResponse;
import com.reserv.payment.dto.PaymentRequest;
import com.reserv.payment.dto.PaymentResponse;
import com.reserv.payment.dto.PaymentUpdateRequest;
import com.reserv.payment.dto.RefundRequest;
import com.reserv.payment.dto.RefundResponse;
import com.reserv.payment.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
public class PaymentController {

    private final PaymentService paymentService;

    // ---------- CREATE ----------

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(@Valid @RequestBody PaymentRequest request) {
        PaymentResponse created = paymentService.createPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // ---------- READ ----------

    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getAllPayments() {
        return ResponseEntity.ok(paymentService.getAllPayments());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getPaymentById(id));
    }

    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<PaymentResponse> getPaymentByBookingId(@PathVariable Long bookingId) {
        return ResponseEntity.ok(paymentService.getPaymentByBookingId(bookingId));
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<PaymentResponse>> getPaymentsByClientId(@PathVariable Long clientId) {
        return ResponseEntity.ok(paymentService.getPaymentsByClientId(clientId));
    }

    // ---------- UPDATE ----------

    @PutMapping("/{id}")
    public ResponseEntity<PaymentResponse> updatePayment(@PathVariable Long id,
                                                         @Valid @RequestBody PaymentUpdateRequest request) {
        return ResponseEntity.ok(paymentService.updatePayment(id, request));
    }

    // ---------- DELETE ----------

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePayment(@PathVariable Long id) {
        paymentService.deletePayment(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- REFUNDS ----------

    @PostMapping("/{id}/refund")
    public ResponseEntity<RefundResponse> refundPayment(@PathVariable Long id,
                                                        @Valid @RequestBody(required = false) RefundRequest request) {
        RefundResponse refund = paymentService.refundPayment(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(refund);
    }

    @GetMapping("/{id}/refunds")
    public ResponseEntity<List<RefundResponse>> getRefunds(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getRefunds(id));
    }

    // ---------- INVOICE ----------

    @GetMapping("/{id}/invoice")
    public ResponseEntity<InvoiceResponse> getInvoice(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.getInvoice(id));
    }
}
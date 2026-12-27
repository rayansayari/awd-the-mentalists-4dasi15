package com.reserv.payment.service;

import com.reserv.payment.dto.InvoiceResponse;
import com.reserv.payment.dto.PaymentRequest;
import com.reserv.payment.dto.PaymentResponse;
import com.reserv.payment.dto.PaymentUpdateRequest;
import com.reserv.payment.dto.RefundRequest;
import com.reserv.payment.dto.RefundResponse;
import com.reserv.payment.security.AuthenticatedUser;

import java.util.List;

public interface PaymentService {

    PaymentResponse createPayment(PaymentRequest request, AuthenticatedUser user);

    List<PaymentResponse> getAllPayments();

    PaymentResponse getPaymentById(Long id);

    PaymentResponse getPaymentByBookingId(Long bookingId);

    List<PaymentResponse> getPaymentsByClientId(Long clientId);

    PaymentResponse updatePayment(Long id, PaymentUpdateRequest request);

    void deletePayment(Long id);

    RefundResponse refundPayment(Long id, RefundRequest request);

    void refundByBookingId(Long bookingId, String reason);

    List<RefundResponse> getRefunds(Long paymentId);

    InvoiceResponse getInvoice(Long paymentId);
}
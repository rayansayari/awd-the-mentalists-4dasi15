package com.reserv.payment.repository;

import com.reserv.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByBookingId(Long bookingId);

    List<Payment> findByClientId(Long clientId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
}
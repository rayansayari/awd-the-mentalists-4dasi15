package com.reserv.payment.event;

import com.reserv.payment.entity.Payment;
import com.reserv.payment.entity.PaymentMethod;
import com.reserv.payment.entity.PaymentStatus;
import com.reserv.payment.entity.Refund;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private PaymentEventPublisher publisher;
    private Payment payment;

    @BeforeEach
    void setUp() {
        publisher = new PaymentEventPublisher(
                rabbitTemplate,
                "awd.events",
                "payment.succeeded",
                "payment.failed",
                "payment.refunded"
        );
        payment = Payment.builder()
                .id(1L)
                .bookingId(42L)
                .clientId(7L)
                .providerId(12L)
                .amount(new BigDecimal("25.000"))
                .currency("TND")
                .method(PaymentMethod.CARD)
                .status(PaymentStatus.SUCCEEDED)
                .idempotencyKey("pay-42-001")
                .build();
    }

    @Test
    void publishesPaymentSucceeded() {
        publisher.publishPaymentSucceeded(payment);

        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("payment.succeeded"), captor.capture());

        PaymentEvent event = captor.getValue();
        assertThat(event.getEventId()).isNotBlank();
        assertThat(event.getEventType()).isEqualTo("PaymentSucceeded");
        assertThat(event.getData())
                .containsEntry("paymentId", 1L)
                .containsEntry("bookingId", 42L)
                .containsEntry("currency", "TND");
    }

    @Test
    void publishesPaymentFailedWithReason() {
        publisher.publishPaymentFailed(payment, "Plafond dépassé");

        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("payment.failed"), captor.capture());

        PaymentEvent event = captor.getValue();
        assertThat(event.getEventType()).isEqualTo("PaymentFailed");
        assertThat(event.getData())
                .containsEntry("bookingId", 42L)
                .containsEntry("reason", "Plafond dépassé");
    }

    @Test
    void publishesPaymentRefunded() {
        Refund refund = Refund.builder()
                .id(10L)
                .paymentId(1L)
                .amount(new BigDecimal("25.000"))
                .reason("Annulation")
                .build();

        publisher.publishPaymentRefunded(payment, refund);

        ArgumentCaptor<PaymentEvent> captor = ArgumentCaptor.forClass(PaymentEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("payment.refunded"), captor.capture());

        PaymentEvent event = captor.getValue();
        assertThat(event.getEventType()).isEqualTo("PaymentRefunded");
        assertThat(event.getData())
                .containsEntry("refundId", 10L)
                .containsEntry("reason", "Annulation");
    }

    @Test
    void doesNotThrowWhenRabbitMqIsUnavailable() {
        doThrow(new AmqpConnectException(new RuntimeException("broker down")))
                .when(rabbitTemplate).convertAndSend(eq("awd.events"), eq("payment.succeeded"), any(PaymentEvent.class));

        assertThatCode(() -> publisher.publishPaymentSucceeded(payment))
                .doesNotThrowAnyException();
    }
}
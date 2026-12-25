package com.reserv.payment.event;

import com.reserv.payment.entity.Payment;
import com.reserv.payment.entity.Refund;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class PaymentEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String paymentSucceededKey;
    private final String paymentFailedKey;
    private final String paymentRefundedKey;

    public PaymentEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange:awd.events}") String exchangeName,
            @Value("${app.rabbitmq.routing-keys.payment-succeeded:payment.succeeded}") String paymentSucceededKey,
            @Value("${app.rabbitmq.routing-keys.payment-failed:payment.failed}") String paymentFailedKey,
            @Value("${app.rabbitmq.routing-keys.payment-refunded:payment.refunded}") String paymentRefundedKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.paymentSucceededKey = paymentSucceededKey;
        this.paymentFailedKey = paymentFailedKey;
        this.paymentRefundedKey = paymentRefundedKey;
    }

    public void publishPaymentSucceeded(Payment payment) {
        Map<String, Object> data = baseData(payment);
        PaymentEvent event = PaymentEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("PaymentSucceeded")
                .data(data)
                .build();
        publishAfterCommitOrNow(paymentSucceededKey, event);
    }

    public void publishPaymentFailed(Payment payment, String reason) {
        Map<String, Object> data = baseData(payment);
        data.put("reason", reason);
        PaymentEvent event = PaymentEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("PaymentFailed")
                .data(data)
                .build();
        publishAfterCommitOrNow(paymentFailedKey, event);
    }

    public void publishPaymentRefunded(Payment payment, Refund refund) {
        Map<String, Object> data = baseData(payment);
        data.put("refundId", refund.getId());
        data.put("refundAmount", refund.getAmount());
        data.put("reason", refund.getReason());
        PaymentEvent event = PaymentEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType("PaymentRefunded")
                .data(data)
                .build();
        publishAfterCommitOrNow(paymentRefundedKey, event);
    }

    private Map<String, Object> baseData(Payment payment) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentId", payment.getId());
        data.put("bookingId", payment.getBookingId());
        data.put("clientId", payment.getClientId());
        data.put("providerId", payment.getProviderId());
        data.put("amount", payment.getAmount());
        data.put("currency", payment.getCurrency());
        return data;
    }

    private void publishAfterCommitOrNow(String routingKey, PaymentEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendToBroker(routingKey, event);
                }
            });
            return;
        }
        sendToBroker(routingKey, event);
    }

    private void sendToBroker(String routingKey, PaymentEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchangeName, routingKey, event);
            log.info("Événement RabbitMQ publié : exchange={}, routingKey={}, eventType={}, eventId={}",
                    exchangeName, routingKey, event.getEventType(), event.getEventId());
        } catch (AmqpException ex) {
            log.error("Échec de publication RabbitMQ (la base locale reste cohérente) : exchange={}, routingKey={}, eventType={}, erreur={}",
                    exchangeName, routingKey, event.getEventType(), ex.getMessage());
        }
    }
}
package com.payflow.payment;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final DailyLimitService limits;
    private final GatewayClient gateway;

    public PaymentService(PaymentRepository payments, DailyLimitService limits, GatewayClient gateway) {
        this.payments = payments;
        this.limits = limits;
        this.gateway = gateway;
    }

    @Transactional
    public Payment create(String merchantId, String idempotencyKey, PaymentController.CreateRequest request) {
        List<Payment> existing = payments.findByKey(merchantId, idempotencyKey);
        if (!existing.isEmpty()) {
            return existing.getFirst();
        }

        limits.reserve(merchantId, request.userId(), request.amountPaise());

        Payment payment = new Payment(UUID.randomUUID(), merchantId, request.userId(), idempotencyKey,
                request.amountPaise(), request.method(), Payment.Status.PROCESSING, null, OffsetDateTime.now());

        try {
            payments.insert(payment);
        } catch (DataIntegrityViolationException e) {
            log.error("Key {} already exists", payment.idempotencyKey());
            existing = payments.findByKey(merchantId, idempotencyKey);
            if (!existing.isEmpty()) {
                return existing.getFirst();
            }
        }

        GatewayClient.Result result = gateway.charge(payment.id(), payment.amountPaise());
        payments.complete(payment.id(), result.status(), result.reference());
        if (result.status() == Payment.Status.FAILED) {
            limits.release(merchantId, payment.userId(), payment.amountPaise());
        }

        log.info("Payment finished: payment={} status={}", payment.id(), result.status());
        return payments.find(merchantId, payment.id()).orElseThrow();
    }
}

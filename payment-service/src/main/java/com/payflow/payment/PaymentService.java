package com.payflow.payment;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    public GatewayClient.Result chargeBank(Payment payment) {
        return gateway.charge(payment.id(), payment.amountPaise());
    }

    @Transactional
    public Payment updatePayment(String merchantId, Payment payment, GatewayClient.Result result) {
        int modified = payments.complete(payment.id(), result.status(), result.reference());
        if (result.status() == Payment.Status.FAILED && modified == 1) {
            limits.release(merchantId, payment.userId(), payment.amountPaise(), payment.createdAt());
        }

        log.info("Payment finished: payment={} status={}", payment.id(), result.status());
        return payments.find(merchantId, payment.id()).orElseThrow();
    }

    @Transactional
    public SaveResult savePayment(String merchantId, String idempotencyKey, PaymentController.CreateRequest request) {
        List<Payment> existing = payments.findByKey(merchantId, idempotencyKey);
        if (!existing.isEmpty()) {
            return new SaveResult(existing.getFirst(), Boolean.FALSE);
        }

        Payment payment = new Payment(UUID.randomUUID(), merchantId, request.userId(), idempotencyKey,
                request.amountPaise(), request.method(), Payment.Status.PROCESSING, null, OffsetDateTime.now());

        if (payments.insert(payment) == 0) {
            return payments.findByKey(merchantId, idempotencyKey)
                    .stream().findFirst().map(p -> new SaveResult(p, Boolean.FALSE))
                    .orElseThrow(() -> new IllegalStateException("Payment key exists but no payment was found:" + idempotencyKey));
        }

        limits.reserve(merchantId, request.userId(), request.amountPaise(), payment.createdAt());
        return new SaveResult(payment, Boolean.TRUE);
    }

    static record SaveResult(Payment payment, boolean created) {}
}

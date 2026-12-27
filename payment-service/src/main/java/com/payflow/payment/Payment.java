package com.payflow.payment;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Payment(
        UUID id,
        String merchantId,
        String userId,
        String idempotencyKey,
        long amountPaise,
        Method method,
        Status status,
        String gatewayReference,
        OffsetDateTime createdAt) {

    public enum Method { UPI, IMPS, NEFT }

    public enum Status { PROCESSING, SUCCESS, FAILED }
}

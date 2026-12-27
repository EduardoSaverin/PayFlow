package com.payflow.payment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {

    private static final String SELECT = """
            SELECT id, merchant_id, user_id, idempotency_key, amount_paise, method, status,
                   gateway_reference, created_at
            FROM payment
            """;
    private static final Logger log = LoggerFactory.getLogger(PaymentRepository.class);

    private final JdbcClient jdbc;

    public PaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Payment p) {
        try {
            jdbc.sql("""
                            INSERT INTO payment (id, merchant_id, user_id, idempotency_key, amount_paise, method, status)
                            VALUES (:id, :merchantId, :userId, :key, :amount, :method, :status)
                            """)
                    .param("id", p.id())
                    .param("merchantId", p.merchantId())
                    .param("userId", p.userId())
                    .param("key", p.idempotencyKey())
                    .param("amount", p.amountPaise())
                    .param("method", p.method().name())
                    .param("status", p.status().name())
                    .update();
        } catch (DuplicateKeyException e) {
            log.error("Key {} already exists", p.idempotencyKey());
        }
    }

    public void complete(UUID id, Payment.Status status, String gatewayReference) {
        jdbc.sql("""
                UPDATE payment SET status = :status, gateway_reference = :reference, updated_at = now()
                WHERE id = :id
                """)
                .param("status", status.name())
                .param("reference", gatewayReference)
                .param("id", id)
                .update();
    }

    public Optional<Payment> find(String merchantId, UUID id) {
        return jdbc.sql(SELECT + "WHERE merchant_id = :merchantId AND id = :id")
                .param("merchantId", merchantId)
                .param("id", id)
                .query(Payment.class)
                .optional();
    }

    public List<Payment> findByKey(String merchantId, String idempotencyKey) {
        return jdbc.sql(SELECT + "WHERE merchant_id = :merchantId AND idempotency_key = :key ORDER BY created_at")
                .param("merchantId", merchantId)
                .param("key", idempotencyKey)
                .query(Payment.class)
                .list();
    }
}

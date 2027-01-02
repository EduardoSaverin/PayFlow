package com.payflow.payment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Keeps each user's total for the day within the limit.
 */
@Service
public class DailyLimitService {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final JdbcClient jdbc;
    private final PayflowProperties properties;

    public DailyLimitService(JdbcClient jdbc, PayflowProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    public void reserve(String merchantId, String userId, long amountPaise, OffsetDateTime day) {
        if (amountPaise > properties.dailyLimitPaise()) {
            throw new LimitExceededException();
        }
        save(merchantId, userId, amountPaise, properties.dailyLimitPaise(), day);
    }

    public void release(String merchantId, String userId, long amountPaise, OffsetDateTime day) {
        jdbc.sql("""
                     UPDATE daily_usage
                     SET used_paise = used_paise - :amount
                     WHERE merchant_id = :merchantId AND user_id = :userId AND day = :day
                     """)
                .param("merchantId", merchantId)
                .param("userId", userId)
                .param("day", day.atZoneSameInstant(INDIA).toLocalDate())
                .param("amount", amountPaise)
                .update();
    }

    public long used(String merchantId, String userId, OffsetDateTime day) {
        return jdbc.sql("""
                        SELECT used_paise FROM daily_usage
                        WHERE merchant_id = :merchantId AND user_id = :userId AND day = :day
                        """)
                .param("merchantId", merchantId)
                .param("userId", userId)
                .param("day", day.atZoneSameInstant(INDIA).toLocalDate())
                .query(Long.class)
                .optional()
                .orElse(0L);
    }

    private void save(String merchantId, String userId, long amountPaise, long limit, OffsetDateTime day) {
        if (jdbc.sql("""
                                INSERT INTO daily_usage (merchant_id, user_id, day, used_paise)
                                VALUES (:merchantId, :userId, :day, :amount)
                                ON CONFLICT (merchant_id, user_id, day) DO UPDATE
                                SET used_paise = daily_usage.used_paise + EXCLUDED.used_paise
                                WHERE daily_usage.used_paise + EXCLUDED.used_paise <= :limit
                        """)
                .param("merchantId", merchantId)
                .param("userId", userId)
                .param("amount", amountPaise)
                .param("limit", limit)
                .param("day", day.atZoneSameInstant(INDIA).toLocalDate())
                .update() == 0) {
            throw new LimitExceededException();
        }
    }

    public static class LimitExceededException extends RuntimeException {
        public LimitExceededException() {
            super("Daily limit exceeded");
        }
    }
}

package com.payflow.payment;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Keeps each user's total for the day within the limit.
 */
@Service
public class DailyLimitService {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final Logger log = LoggerFactory.getLogger(DailyLimitService.class);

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
        int modified = save(merchantId, userId, amountPaise, properties.dailyLimitPaise(), day);
        if (modified == 0) {
            long used = used_for_update(merchantId, userId, day);
            long newTotal = used + amountPaise;
            if (newTotal > properties.dailyLimitPaise()) {
                throw new LimitExceededException();
            }
            if (jdbc.sql("""
                    UPDATE daily_usage
                     SET used_paise = :amount
                     WHERE merchant_id = :merchantId AND user_id = :userId AND day = :day
                    """)
                    .param("merchantId", merchantId)
                    .param("userId", userId)
                    .param("day", day.atZoneSameInstant(INDIA).toLocalDate())
                    .param("amount", newTotal)
                    .update() != 0) {
                log.info("Limit updated for merchant {}, by userId {} at {}", merchantId, userId, day);
            }
        }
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

    public long used_for_update(String merchantId, String userId, OffsetDateTime day) {
        return jdbc.sql("""
                        SELECT used_paise FROM daily_usage
                        WHERE merchant_id = :merchantId AND user_id = :userId AND day = :day
                        FOR UPDATE
                        """)
                .param("merchantId", merchantId)
                .param("userId", userId)
                .param("day", day.atZoneSameInstant(INDIA).toLocalDate())
                .query(Long.class)
                .single();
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

    private int save(String merchantId, String userId, long amountPaise, long limit, OffsetDateTime day) {
        return jdbc.sql("""
                                INSERT INTO daily_usage (merchant_id, user_id, day, used_paise)
                                VALUES (:merchantId, :userId, :day, :amount)
                                ON CONFLICT (merchant_id, user_id, day) DO NOTHING
                        """)
                .param("merchantId", merchantId)
                .param("userId", userId)
                .param("amount", amountPaise)
                .param("limit", limit)
                .param("day", day.atZoneSameInstant(INDIA).toLocalDate())
                .update();
    }

    public static class LimitExceededException extends RuntimeException {
        public LimitExceededException() {
            super("Daily limit exceeded");
        }
    }
}

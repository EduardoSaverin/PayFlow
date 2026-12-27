package com.payflow.payment;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("payflow")
public record PayflowProperties(long dailyLimitPaise, Gateway gateway) {

    public record Gateway(String url, Duration connectTimeout, Duration readTimeout, int maxAttempts) {}
}

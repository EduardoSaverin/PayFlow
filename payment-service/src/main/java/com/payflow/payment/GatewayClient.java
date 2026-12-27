package com.payflow.payment;

import java.net.http.HttpClient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Talks to the bank. */
@Component
public class GatewayClient {

    private static final Logger log = LoggerFactory.getLogger(GatewayClient.class);

    public record Result(Payment.Status status, String reference) {}

    private record ChargeRequest(String reference, String paymentId, long amountPaise) {}

    private record ChargeResponse(String reference, String status) {}

    private final RestClient http;
    private final int maxAttempts;

    public GatewayClient(RestClient.Builder builder, PayflowProperties properties) {
        PayflowProperties.Gateway gateway = properties.gateway();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(gateway.connectTimeout()).build());
        factory.setReadTimeout(gateway.readTimeout());
        this.http = builder.baseUrl(gateway.url()).requestFactory(factory).build();
        this.maxAttempts = gateway.maxAttempts();
    }

    public Result charge(UUID paymentId, long amountPaise) {
        String reference = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            reference = UUID.randomUUID().toString();
            try {
                ChargeResponse response = http.post()
                        .uri("/charges")
                        .body(new ChargeRequest(reference, paymentId.toString(), amountPaise))
                        .retrieve()
                        .body(ChargeResponse.class);
                boolean paid = response != null && "SUCCESS".equals(response.status());
                return new Result(paid ? Payment.Status.SUCCESS : Payment.Status.FAILED, reference);
            } catch (RestClientException e) {
                log.warn("Bank call failed: payment={} attempt={}/{} reason={}",
                        paymentId, attempt, maxAttempts, e.getMessage());
            }
        }
        return new Result(Payment.Status.FAILED, reference);
    }
}

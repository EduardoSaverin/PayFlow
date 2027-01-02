package com.payflow.payment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class PaymentController {

    public record CreateRequest(
            @NotBlank String userId,
            @Positive long amountPaise,
            @NotNull Payment.Method method) {}

    private final PaymentService service;
    private final PaymentRepository payments;
    private final DailyLimitService limits;
    private final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    public PaymentController(PaymentService service, PaymentRepository payments, DailyLimitService limits) {
        this.service = service;
        this.payments = payments;
        this.limits = limits;
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public Payment create(@AuthenticationPrincipal Jwt merchant,
                          @RequestHeader("Idempotency-Key") String idempotencyKey,
                          @Valid @RequestBody CreateRequest request) {
        PaymentService.SaveResult savePayment = service.savePayment(merchant.getSubject(), idempotencyKey, request);
        if (!savePayment.created()) {
            return savePayment.payment();
        }
        GatewayClient.Result result = service.chargeBank(savePayment.payment());

        return service.updatePayment(merchant.getSubject(), savePayment.payment(), result);
    }

    @GetMapping("/payments/{id}")
    public Payment get(@AuthenticationPrincipal Jwt merchant, @PathVariable UUID id) {
        return payments.find(merchant.getSubject(), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/payments")
    public List<Payment> byKey(@AuthenticationPrincipal Jwt merchant, @RequestParam String idempotencyKey) {
        return payments.findByKey(merchant.getSubject(), idempotencyKey);
    }

    @GetMapping("/limits/{userId}")
    public Map<String, Long> limit(@AuthenticationPrincipal Jwt merchant, @PathVariable String userId) {
        return Map.of("usedPaise", limits.used(merchant.getSubject(), userId, OffsetDateTime.now()));
    }

    @ExceptionHandler(DailyLimitService.LimitExceededException.class)
    ProblemDetail limitExceeded(DailyLimitService.LimitExceededException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }
}

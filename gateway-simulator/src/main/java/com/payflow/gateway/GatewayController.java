package com.payflow.gateway;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * A pretend bank. Treat it as an outside company: you can read its contract, but not change it.
 *
 * <p>Contract:
 * <ul>
 *   <li>POST /charges takes money. Repeating a reference never charges it again.
 *   <li>GET /charges/{reference} says what happened to a reference, or 404 if it was never received.
 * </ul>
 */
@RestController
public class GatewayController {

    public record ChargeRequest(String reference, String paymentId, long amountPaise) {}

    public record Charge(String reference, String paymentId, long amountPaise, String status,
                         boolean slowReply, Instant chargedAt) {}

    /**
     * @param latencyMs normal reply time
     * @param slowReplyPercent share of charges whose money moves but whose reply is very late
     */
    public record Faults(long latencyMs, int slowReplyPercent) {}

    private static final Faults HEALTHY = new Faults(50, 0);
    private static final long SLOW_REPLY_MS = 5_000;
    private static final long SLOW_REPLY_PERIOD_MS = 8_000;

    private final Map<String, Charge> charges = new ConcurrentHashMap<>();
    private volatile Faults faults = HEALTHY;

    @PostMapping("/charges")
    public Charge charge(@RequestBody ChargeRequest request) throws InterruptedException {
        Faults active = faults;
        Charge charge = charges.computeIfAbsent(request.reference(), ref -> new Charge(
                ref, request.paymentId(), request.amountPaise(), "SUCCESS",
                ThreadLocalRandom.current().nextInt(100) < active.slowReplyPercent(), Instant.now()));

        boolean stillSlow = charge.slowReply()
                && Instant.now().isBefore(charge.chargedAt().plusMillis(SLOW_REPLY_PERIOD_MS));
        Thread.sleep(stillSlow ? SLOW_REPLY_MS : active.latencyMs());
        return charge;
    }

    @GetMapping("/charges/{reference}")
    public Charge status(@PathVariable String reference) {
        Charge charge = charges.get(reference);
        if (charge == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown reference");
        }
        return charge;
    }

    // ---- Used only by the labs, to break the bank and to check what it really did ----

    @PostMapping("/lab/faults")
    public Faults setFaults(@RequestBody Faults requested) {
        this.faults = requested;
        return requested;
    }

    @PostMapping("/lab/reset")
    public void reset() {
        faults = HEALTHY;
        charges.clear();
    }

    @GetMapping("/lab/charges")
    public List<Charge> chargesFor(@RequestParam String paymentId) {
        return charges.values().stream().filter(c -> c.paymentId().equals(paymentId)).toList();
    }
}

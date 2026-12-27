package com.payflow.auth;

import com.nimbusds.jose.JOSEException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
public class AuthController {

    public record TokenRequest(String merchantId, String secret) {}

    public record TokenResponse(String accessToken, long expiresInSeconds) {}

    private final JdbcClient jdbc;
    private final TokenService tokens;

    public AuthController(JdbcClient jdbc, TokenService tokens) {
        this.jdbc = jdbc;
        this.tokens = tokens;
    }

    @PostMapping("/token")
    public TokenResponse token(@RequestBody TokenRequest request) throws JOSEException {
        if (request.merchantId() == null || request.secret() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "merchantId and secret are required");
        }
        String expected = jdbc.sql("SELECT secret_hash FROM merchant WHERE id = :id AND active")
                .param("id", request.merchantId())
                .query(String.class)
                .optional()
                .orElse("");
        boolean matches = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sha256(request.secret()).getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        return new TokenResponse(tokens.issue(request.merchantId()), TokenService.LIFETIME.toSeconds());
    }

    @GetMapping("/jwks")
    public Map<String, Object> jwks() {
        return tokens.publicKeys();
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}

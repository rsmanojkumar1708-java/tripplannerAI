package com.wallet.demo.security;

import com.wallet.demo.exception.WalletException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

@Service
public class TokenService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String HEADER_B64 = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] secretBytes;
    private final long expirationMs;

    public TokenService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalArgumentException("JWT signing secret must be at least 32 bytes");
        }
        this.expirationMs = expirationMs;
    }

    public String generateToken(Long userId, String email) {
        long exp = System.currentTimeMillis() + expirationMs;
        String payloadB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(
                OBJECT_MAPPER.createObjectNode()
                        .put("sub", userId.toString())
                        .put("email", email)
                        .put("exp", exp)
                        .toString()
                        .getBytes(StandardCharsets.UTF_8));
        String signature = sign(HEADER_B64 + "." + payloadB64);
        return HEADER_B64 + "." + payloadB64 + "." + signature;
    }

    public Long extractUserId(String authHeader) {
        if (authHeader == null || !authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }
        return extractUserIdFromToken(authHeader.substring(7).trim());
    }

    public Long extractUserIdFromToken(String token) {
        if (token == null || token.isBlank()) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Malformed JWT token");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Malformed JWT token");
        }

        if (!HEADER_B64.equals(parts[0])) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Malformed JWT token");
        }
        String expectedSig = sign(parts[0] + "." + parts[1]);
        if (!MessageDigest.isEqual(expectedSig.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Invalid JWT signature");
        }

        try {
            JsonNode payload = OBJECT_MAPPER.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if (payload == null || !payload.isObject()
                    || !payload.hasNonNull("sub")
                    || !payload.hasNonNull("exp")
                    || !payload.get("exp").canConvertToLong()) {
                throw new WalletException(HttpStatus.UNAUTHORIZED, "Invalid token payload");
            }
            long userId = Long.parseLong(payload.get("sub").asText());
            if (userId <= 0) {
                throw new WalletException(HttpStatus.UNAUTHORIZED, "Invalid token payload");
            }
            if (System.currentTimeMillis() >= payload.get("exp").asLong()) {
                throw new WalletException(HttpStatus.UNAUTHORIZED, "Session expired. Please log in again.");
            }
            return userId;
        } catch (IllegalArgumentException | IOException ex) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Invalid token payload");
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA256"));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to sign JWT", ex);
        }
    }
}

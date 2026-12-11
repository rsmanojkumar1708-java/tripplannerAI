package com.wallet.demo.security;

import com.wallet.demo.exception.WalletException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TokenServiceTest {

    private static final String TEST_SECRET = "unit-test-jwt-signing-secret-at-least-32-bytes";

    @Test
    void generateAndExtractUserIdRoundTrip() {
        TokenService tokenService = new TokenService(TEST_SECRET, 60_000L);

        String token = tokenService.generateToken(17L, "arjun@demo.com");
        Long userId = tokenService.extractUserId("Bearer " + token);

        assertEquals(17L, userId);
        assertEquals(17L, tokenService.extractUserIdFromToken(token));
    }

    @Test
    void rejectsTokensWithoutAPositiveUserId() {
        TokenService tokenService = new TokenService(TEST_SECRET, 60_000L);
        String token = tokenService.generateToken(0L, "arjun@demo.com");

        WalletException ex = assertThrows(WalletException.class, () -> tokenService.extractUserIdFromToken(token));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Invalid token payload", ex.getMessage());
    }

    @Test
    void rejectsMissingOrNonBearerAuthorizationHeader() {
        TokenService tokenService = new TokenService(TEST_SECRET, 60_000L);

        WalletException nullHeader = assertThrows(WalletException.class, () -> tokenService.extractUserId(null));
        WalletException basicHeader = assertThrows(WalletException.class, () -> tokenService.extractUserId("Basic abc123"));

        assertEquals(HttpStatus.UNAUTHORIZED, nullHeader.getStatus());
        assertEquals("Missing or invalid Authorization header", nullHeader.getMessage());
        assertEquals(HttpStatus.UNAUTHORIZED, basicHeader.getStatus());
    }

    @Test
    void rejectsMalformedToken() {
        TokenService tokenService = new TokenService(TEST_SECRET, 60_000L);

        WalletException ex = assertThrows(WalletException.class, () -> tokenService.extractUserId("Bearer not.a.valid.jwt"));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Malformed JWT token", ex.getMessage());
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        TokenService issuer = new TokenService(TEST_SECRET, 60_000L);
        TokenService verifier = new TokenService("another-completely-different-secret-key", 60_000L);

        String token = issuer.generateToken(1L, "arjun@demo.com");

        WalletException ex = assertThrows(WalletException.class, () -> verifier.extractUserId("Bearer " + token));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Invalid JWT signature", ex.getMessage());
    }

    @Test
    void rejectsTamperedPayload() {
        TokenService tokenService = new TokenService(TEST_SECRET, 60_000L);

        String token = tokenService.generateToken(1L, "arjun@demo.com");
        String[] parts = token.split("\\.");
        String tampered = parts[0] + "." + parts[1].substring(0, parts[1].length() - 1) + "A." + parts[2];

        WalletException ex = assertThrows(WalletException.class, () -> tokenService.extractUserId("Bearer " + tampered));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Invalid JWT signature", ex.getMessage());
    }

    @Test
    void rejectsExpiredToken() {
        TokenService tokenService = new TokenService(TEST_SECRET, -5_000L);

        String expiredToken = tokenService.generateToken(1L, "arjun@demo.com");

        WalletException ex = assertThrows(WalletException.class, () -> tokenService.extractUserId("Bearer " + expiredToken));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Session expired. Please log in again.", ex.getMessage());
    }
}

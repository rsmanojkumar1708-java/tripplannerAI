package com.wallet.demo.controller;

import com.wallet.demo.dto.AuthRequest;
import com.wallet.demo.dto.RegisterRequest;
import com.wallet.demo.service.TripAccountService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String AUTH_COOKIE = "kerala_auth";

    private final TripAccountService accountService;
    private final long tokenExpirationMs;
    private final boolean secureCookie;

    public AuthController(TripAccountService accountService,
                          @Value("${app.jwt.expiration-ms}") long tokenExpirationMs,
                          @Value("${app.auth.cookie-secure:false}") boolean secureCookie) {
        this.accountService = accountService;
        this.tokenExpirationMs = tokenExpirationMs;
        this.secureCookie = secureCookie;
    }

    @PostMapping("/register")
    public ResponseEntity<TripAccountService.TripUserResponse> register(
            @Valid @RequestBody RegisterRequest request) {
        return issueSession(accountService.register(request), HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<TripAccountService.TripUserResponse> login(
            @Valid @RequestBody AuthRequest request) {
        return issueSession(accountService.login(request), HttpStatus.OK);
    }

    @GetMapping("/me")
    public TripAccountService.TripUserResponse me(
            @RequestAttribute("authenticatedUserId") Long userId) {
        return accountService.getUser(userId);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<TripAccountService.TripUserResponse> issueSession(
            TripAccountService.AuthenticatedSession session, HttpStatus status) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, authCookie(session.token(), Duration.ofMillis(tokenExpirationMs)).toString())
                .body(session.user());
    }

    private ResponseCookie authCookie(String value, Duration maxAge) {
        return ResponseCookie.from(AUTH_COOKIE, value)
                .httpOnly(true)
                .secure(secureCookie)
                .path("/")
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
    }
}

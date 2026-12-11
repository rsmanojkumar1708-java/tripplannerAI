package com.wallet.demo.service;

import com.wallet.demo.dto.AuthRequest;
import com.wallet.demo.dto.RegisterRequest;
import com.wallet.demo.exception.WalletException;
import com.wallet.demo.model.User;
import com.wallet.demo.repository.UserRepository;
import com.wallet.demo.security.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripAccountServiceTest {

    private static final String SECRET = "trip-account-test-secret-is-at-least-32-bytes";

    @Test
    void registrationNormalizesEmailAndCreatesOnlyAnAccount() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        TripAccountService service = new TripAccountService(
                users, encoder, new TokenService(SECRET, 60_000L));
        when(users.existsByEmailIgnoreCase("friend@example.com")).thenReturn(false);
        when(encoder.encode("a-strong-password")).thenReturn("password-hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 21L);
            return saved;
        });

        TripAccountService.AuthenticatedSession session = service.register(
                new RegisterRequest("  Friend  ", " FRIEND@Example.com ", "a-strong-password"));

        assertEquals(21L, session.user().id());
        assertEquals("Friend", session.user().fullName());
        assertEquals("friend@example.com", session.user().email());
        assertEquals(21L, new TokenService(SECRET, 60_000L).extractUserIdFromToken(session.token()));
        verify(users).save(any(User.class));
    }

    @Test
    void registrationRejectsDuplicateEmail() {
        UserRepository users = mock(UserRepository.class);
        TripAccountService service = new TripAccountService(
                users, mock(PasswordEncoder.class), new TokenService(SECRET, 60_000L));
        when(users.existsByEmailIgnoreCase("friend@example.com")).thenReturn(true);

        WalletException error = assertThrows(WalletException.class, () -> service.register(
                new RegisterRequest("Friend", "friend@example.com", "a-strong-password")));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verify(users, never()).save(any(User.class));
    }

    @Test
    void registrationRejectsPasswordsBeyondBcryptByteLimit() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        TripAccountService service = new TripAccountService(
                users, encoder, new TokenService(SECRET, 60_000L));
        when(users.existsByEmailIgnoreCase("friend@example.com")).thenReturn(false);

        WalletException error = assertThrows(WalletException.class, () -> service.register(
                new RegisterRequest("Friend", "friend@example.com", "🙂".repeat(19))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(encoder, never()).encode(any());
        verify(users, never()).save(any(User.class));
    }

    @Test
    void loginUsesCaseInsensitiveEmailAndRejectsBadPassword() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        TripAccountService service = new TripAccountService(
                users, encoder, new TokenService(SECRET, 60_000L));
        User user = new User("Friend", "friend@example.com", "password-hash");
        when(users.findByEmailIgnoreCase("friend@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("wrong-password", "password-hash")).thenReturn(false);

        WalletException error = assertThrows(WalletException.class, () -> service.login(
                new AuthRequest("FRIEND@example.com", "wrong-password")));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
    }
}

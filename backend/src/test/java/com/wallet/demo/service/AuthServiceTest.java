package com.wallet.demo.service;

import com.wallet.demo.dto.AuthRequest;
import com.wallet.demo.dto.AuthResponse;
import com.wallet.demo.dto.RegisterRequest;
import com.wallet.demo.exception.WalletException;
import com.wallet.demo.model.Transaction;
import com.wallet.demo.model.TransactionType;
import com.wallet.demo.model.User;
import com.wallet.demo.model.Wallet;
import com.wallet.demo.repository.TransactionRepository;
import com.wallet.demo.repository.UserRepository;
import com.wallet.demo.repository.WalletRepository;
import com.wallet.demo.security.TokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerCreatesUserWalletWelcomeBonusAndToken() {
        RegisterRequest request = new RegisterRequest("  Meena Sundaram  ", "  MEENA@Demo.COM ", "secret123");

        when(userRepository.existsByEmailIgnoreCase("  MEENA@Demo.COM ")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 42L);
            return saved;
        });
        when(walletRepository.save(any(Wallet.class))).thenAnswer(invocation -> {
            Wallet saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });
        when(tokenService.generateToken(42L, "meena@demo.com")).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        assertEquals("jwt-token", response.token());
        assertEquals(42L, response.userId());
        assertEquals("Meena Sundaram", response.fullName());
        assertEquals("meena@demo.com", response.email());
        assertEquals("WLT-1042", response.walletNumber());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals("Meena Sundaram", userCaptor.getValue().getFullName());
        assertEquals("meena@demo.com", userCaptor.getValue().getEmail());
        assertEquals("encoded-hash", userCaptor.getValue().getPasswordHash());

        ArgumentCaptor<Wallet> walletCaptor = ArgumentCaptor.forClass(Wallet.class);
        verify(walletRepository).save(walletCaptor.capture());
        assertEquals("WLT-1042", walletCaptor.getValue().getWalletNumber());
        assertEquals(new BigDecimal("1000.00"), walletCaptor.getValue().getBalance());

        ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        Transaction bonusTx = txCaptor.getValue();
        assertTrue(bonusTx.getReferenceId().startsWith("BONUS-"));
        assertEquals(TransactionType.TOP_UP, bonusTx.getType());
        assertEquals(new BigDecimal("1000.00"), bonusTx.getAmount());
        assertEquals(new BigDecimal("1000.00"), bonusTx.getBalanceAfter());
        assertEquals("Demo welcome bonus credit", bonusTx.getDescription());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("Arjun", "arjun@demo.com", "demo123");
        when(userRepository.existsByEmailIgnoreCase("arjun@demo.com")).thenReturn(true);

        WalletException ex = assertThrows(WalletException.class, () -> authService.register(request));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("An account with this email already exists", ex.getMessage());
        verify(userRepository, never()).save(any());
        verify(walletRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void loginAuthenticatesValidCredentialsAndReturnsWalletDetails() {
        User user = new User("Arjun Kumar", "arjun@demo.com", "hashed-pw");
        ReflectionTestUtils.setField(user, "id", 1L);
        Wallet wallet = new Wallet(user, "WLT-1001", new BigDecimal("24500.00"));

        when(userRepository.findByEmailIgnoreCase("arjun@demo.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("demo123", "hashed-pw")).thenReturn(true);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));
        when(tokenService.generateToken(1L, "arjun@demo.com")).thenReturn("jwt-123");

        AuthResponse response = authService.login(new AuthRequest("  arjun@demo.com  ", "demo123"));

        assertEquals("jwt-123", response.token());
        assertEquals(1L, response.userId());
        assertEquals("Arjun Kumar", response.fullName());
        assertEquals("arjun@demo.com", response.email());
        assertEquals("WLT-1001", response.walletNumber());
    }

    @Test
    void loginRejectsUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("missing@demo.com")).thenReturn(Optional.empty());

        WalletException ex = assertThrows(
                WalletException.class,
                () -> authService.login(new AuthRequest("missing@demo.com", "demo123"))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = new User("Arjun Kumar", "arjun@demo.com", "hashed-pw");
        ReflectionTestUtils.setField(user, "id", 1L);

        when(userRepository.findByEmailIgnoreCase("arjun@demo.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpass", "hashed-pw")).thenReturn(false);

        WalletException ex = assertThrows(
                WalletException.class,
                () -> authService.login(new AuthRequest("arjun@demo.com", "wrongpass"))
        );

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        assertEquals("Invalid email or password", ex.getMessage());
        verify(walletRepository, never()).findByUserId(any());
    }

    @Test
    void loginThrowsNotFoundWhenWalletMissing() {
        User user = new User("Orphan User", "orphan@demo.com", "hashed-pw");
        ReflectionTestUtils.setField(user, "id", 99L);

        when(userRepository.findByEmailIgnoreCase("orphan@demo.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("demo123", "hashed-pw")).thenReturn(true);
        when(walletRepository.findByUserId(99L)).thenReturn(Optional.empty());

        WalletException ex = assertThrows(
                WalletException.class,
                () -> authService.login(new AuthRequest("orphan@demo.com", "demo123"))
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("Wallet not found for user", ex.getMessage());
    }
}

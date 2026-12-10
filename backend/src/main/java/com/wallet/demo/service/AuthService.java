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
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository,
                       WalletRepository walletRepository,
                       TransactionRepository transactionRepository,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new WalletException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        User user = userRepository.save(new User(
                request.fullName().trim(),
                request.email().trim().toLowerCase(),
                passwordEncoder.encode(request.password())
        ));

        String walletNumber = "WLT-" + (1000 + user.getId());
        BigDecimal welcomeBonus = new BigDecimal("1000.00");
        Wallet wallet = walletRepository.save(new Wallet(user, walletNumber, welcomeBonus));

        transactionRepository.save(new Transaction(
                "BONUS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                wallet,
                null,
                TransactionType.TOP_UP,
                welcomeBonus,
                welcomeBonus,
                "Demo welcome bonus credit"
        ));

        String token = tokenService.generateToken(user.getId(), user.getEmail());
        return new AuthResponse(token, user.getId(), user.getFullName(), user.getEmail(), wallet.getWalletNumber());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(AuthRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new WalletException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new WalletException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        Wallet wallet = walletRepository.findByUserId(user.getId())
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found for user"));

        String token = tokenService.generateToken(user.getId(), user.getEmail());
        return new AuthResponse(token, user.getId(), user.getFullName(), user.getEmail(), wallet.getWalletNumber());
    }
}

package com.wallet.demo.config;

import com.wallet.demo.model.Transaction;
import com.wallet.demo.model.TransactionType;
import com.wallet.demo.model.User;
import com.wallet.demo.model.Wallet;
import com.wallet.demo.repository.TransactionRepository;
import com.wallet.demo.repository.UserRepository;
import com.wallet.demo.repository.WalletRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
@Profile("legacy-wallet")
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository,
                      WalletRepository walletRepository,
                      TransactionRepository transactionRepository,
                      PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        String defaultHash = passwordEncoder.encode("demo123");

        User arjun = userRepository.save(new User("Arjun Kumar", "arjun@demo.com", defaultHash));
        User priya = userRepository.save(new User("Priya Nair", "priya@demo.com", defaultHash));
        User karthik = userRepository.save(new User("Karthik Raj", "karthik@demo.com", defaultHash));

        Wallet wArjun = walletRepository.save(new Wallet(arjun, "WLT-1001", new BigDecimal("24500.00")));
        Wallet wPriya = walletRepository.save(new Wallet(priya, "WLT-1002", new BigDecimal("18250.00")));
        Wallet wKarthik = walletRepository.save(new Wallet(karthik, "WLT-1003", new BigDecimal("9600.00")));

        transactionRepository.save(new Transaction(
                "SEED-TOPUP-1001", wArjun, null, TransactionType.TOP_UP,
                new BigDecimal("25000.00"), new BigDecimal("25000.00"), "Initial UPI deposit"
        ));
        transactionRepository.save(new Transaction(
                "SEED-TRF-1001-DR", wArjun, wPriya, TransactionType.TRANSFER_OUT,
                new BigDecimal("500.00"), new BigDecimal("24500.00"), "Team lunch split"
        ));
        transactionRepository.save(new Transaction(
                "SEED-TOPUP-1002", wPriya, null, TransactionType.TOP_UP,
                new BigDecimal("17750.00"), new BigDecimal("17750.00"), "Bank transfer top-up"
        ));
        transactionRepository.save(new Transaction(
                "SEED-TRF-1001-CR", wPriya, wArjun, TransactionType.TRANSFER_IN,
                new BigDecimal("500.00"), new BigDecimal("18250.00"), "Team lunch split"
        ));
        transactionRepository.save(new Transaction(
                "SEED-TOPUP-1003", wKarthik, null, TransactionType.TOP_UP,
                new BigDecimal("9600.00"), new BigDecimal("9600.00"), "Demo opening balance"
        ));
    }
}

package com.wallet.demo.service;

import com.wallet.demo.dto.BeneficiaryRequest;
import com.wallet.demo.dto.BeneficiaryResponse;
import com.wallet.demo.exception.WalletException;
import com.wallet.demo.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(properties = "app.jwt.secret=test-only-beneficiary-service-signing-key")
@ActiveProfiles("legacy-wallet")
@Transactional
class BeneficiaryServiceTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    private Long ownerUserId;

    @BeforeEach
    void setUp() {
        ownerUserId = walletRepository.findByWalletNumberIgnoreCase("WLT-1001")
                .orElseThrow()
                .getUser()
                .getId();
    }

    @Test
    void addsBeneficiaryAndListsItForOwner() {
        BeneficiaryResponse saved = walletService.addBeneficiary(
                ownerUserId,
                new BeneficiaryRequest("  Priya  ", " WLT-1002 ")
        );

        assertEquals("Priya", saved.name());
        assertEquals("WLT-1002", saved.walletNumber());
        assertEquals("Priya Nair", saved.recipientName());
        assertEquals(1, walletService.listBeneficiaries(ownerUserId).size());
    }

    @Test
    void rejectsAddingOwnWallet() {
        WalletException error = assertThrows(
                WalletException.class,
                () -> walletService.addBeneficiary(
                        ownerUserId,
                        new BeneficiaryRequest("My wallet", "WLT-1001")
                )
        );

        assertEquals("Cannot add your own wallet as a beneficiary", error.getMessage());
    }

    @Test
    void rejectsDuplicateBeneficiaryWallet() {
        BeneficiaryRequest request = new BeneficiaryRequest("Priya", "WLT-1002");
        walletService.addBeneficiary(ownerUserId, request);

        WalletException error = assertThrows(
                WalletException.class,
                () -> walletService.addBeneficiary(ownerUserId, request)
        );

        assertEquals("This wallet is already a beneficiary", error.getMessage());
    }

    @Test
    void rejectsUnknownWallet() {
        WalletException error = assertThrows(
                WalletException.class,
                () -> walletService.addBeneficiary(
                        ownerUserId,
                        new BeneficiaryRequest("Unknown", "WLT-9999")
                )
        );

        assertEquals("Recipient wallet not found", error.getMessage());
    }
}

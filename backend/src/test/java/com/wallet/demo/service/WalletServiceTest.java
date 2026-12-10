package com.wallet.demo.service;

import com.wallet.demo.dto.AmountRequest;
import com.wallet.demo.dto.RecipientSummary;
import com.wallet.demo.dto.TransactionResponse;
import com.wallet.demo.dto.TransferRequest;
import com.wallet.demo.dto.WalletResponse;
import com.wallet.demo.exception.WalletException;
import com.wallet.demo.model.Transaction;
import com.wallet.demo.model.TransactionType;
import com.wallet.demo.model.User;
import com.wallet.demo.model.Wallet;
import com.wallet.demo.repository.BeneficiaryRepository;
import com.wallet.demo.repository.TransactionRepository;
import com.wallet.demo.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private BeneficiaryRepository beneficiaryRepository;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private WalletService walletService;

    private User arjun;
    private User priya;
    private Wallet arjunWallet;
    private Wallet priyaWallet;

    @BeforeEach
    void setUp() {
        arjun = new User("Arjun Kumar", "arjun@demo.com", "hash");
        ReflectionTestUtils.setField(arjun, "id", 1L);

        priya = new User("Priya Nair", "priya@demo.com", "hash");
        ReflectionTestUtils.setField(priya, "id", 2L);

        arjunWallet = new Wallet(arjun, "WLT-1001", new BigDecimal("5000.00"));
        ReflectionTestUtils.setField(arjunWallet, "id", 10L);

        priyaWallet = new Wallet(priya, "WLT-1002", new BigDecimal("2000.00"));
        ReflectionTestUtils.setField(priyaWallet, "id", 20L);
    }

    @Test
    void getWalletForUserReturnsMappedResponse() {
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));

        WalletResponse response = walletService.getWalletForUser(1L);

        assertEquals(10L, response.walletId());
        assertEquals("WLT-1001", response.walletNumber());
        assertEquals("Arjun Kumar", response.ownerName());
        assertEquals("arjun@demo.com", response.ownerEmail());
        assertEquals(new BigDecimal("5000.00"), response.balance());
        assertEquals("INR", response.currency());
        assertEquals("ACTIVE", response.status());
    }

    @Test
    void getWalletForUserThrowsNotFoundWhenMissing() {
        when(walletRepository.findByUserId(99L)).thenReturn(Optional.empty());

        WalletException ex = assertThrows(WalletException.class, () -> walletService.getWalletForUser(99L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertEquals("Wallet not found", ex.getMessage());
    }

    @Test
    void getTransactionsForUserMapsCounterpartyAndStandaloneEntries() {
        Transaction topUp = new Transaction(
                "TOPUP-1", arjunWallet, null, TransactionType.TOP_UP,
                new BigDecimal("1000.00"), new BigDecimal("5000.00"), "UPI deposit"
        );
        ReflectionTestUtils.setField(topUp, "id", 101L);

        Transaction transferOut = new Transaction(
                "TRF-1-DR", arjunWallet, priyaWallet, TransactionType.TRANSFER_OUT,
                new BigDecimal("250.00"), new BigDecimal("4750.00"), "Lunch"
        );
        ReflectionTestUtils.setField(transferOut, "id", 102L);

        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(transactionRepository.findRecentByWalletId(10L)).thenReturn(List.of(transferOut, topUp));

        List<TransactionResponse> results = walletService.getTransactionsForUser(1L);

        assertEquals(2, results.size());
        assertEquals("WLT-1002", results.get(0).counterpartyWalletNumber());
        assertEquals("Priya Nair", results.get(0).counterpartyName());
        assertNull(results.get(1).counterpartyWalletNumber());
        assertNull(results.get(1).counterpartyName());
    }

    @Test
    void listOtherRecipientsExcludesCurrentUser() {
        when(walletRepository.findAllWithUsers()).thenReturn(List.of(arjunWallet, priyaWallet));

        List<RecipientSummary> recipients = walletService.listOtherRecipients(1L);

        assertEquals(1, recipients.size());
        assertEquals("WLT-1002", recipients.get(0).walletNumber());
        assertEquals("Priya Nair", recipients.get(0).fullName());
        assertEquals("priya@demo.com", recipients.get(0).email());
    }

    @Test
    void topUpCreditsWalletNormalizesScaleSavesTransactionAndEmails() {
        when(transactionRepository.findByReferenceId("TOPUP-KEY1")).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(arjunWallet));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", 200L);
            return tx;
        });

        TransactionResponse response = walletService.topUp(
                1L,
                new AmountRequest(new BigDecimal("100.125"), "   ", " KEY1 ")
        );

        assertEquals(200L, response.id());
        assertEquals("TOPUP-KEY1", response.referenceId());
        assertEquals(TransactionType.TOP_UP, response.type());
        assertEquals(new BigDecimal("100.13"), response.amount());
        assertEquals(new BigDecimal("5100.13"), response.balanceAfter());
        assertEquals("Added funds to wallet", response.description());
        assertEquals(new BigDecimal("5100.13"), arjunWallet.getBalance());

        verify(walletRepository).save(arjunWallet);
        verify(emailService).sendTransactionNotification(
                eq("arjun@demo.com"),
                eq("Wallet top-up successful"),
                anyString()
        );
    }

    @Test
    void topUpReturnsExistingTransactionForDuplicateIdempotencyKey() {
        Transaction existing = new Transaction(
                "TOPUP-KEY1", arjunWallet, null, TransactionType.TOP_UP,
                new BigDecimal("500.00"), new BigDecimal("5500.00"), "UPI deposit"
        );
        ReflectionTestUtils.setField(existing, "id", 301L);

        when(transactionRepository.findByReferenceId("TOPUP-KEY1")).thenReturn(Optional.of(existing));

        TransactionResponse response = walletService.topUp(
                1L,
                new AmountRequest(new BigDecimal("500.00"), "UPI deposit", "KEY1")
        );

        assertEquals(301L, response.id());
        assertEquals("TOPUP-KEY1", response.referenceId());
        verify(walletRepository, never()).findByIdForUpdate(any());
        verify(walletRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
        verify(emailService, never()).sendTransactionNotification(any(), any(), any());
    }

    @Test
    void topUpRejectsNonPositiveAmount() {
        when(transactionRepository.findByReferenceId(anyString())).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(arjunWallet));

        WalletException ex = assertThrows(
                WalletException.class,
                () -> walletService.topUp(1L, new AmountRequest(BigDecimal.ZERO, "Invalid", "K0"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Amount must be greater than zero", ex.getMessage());
        verify(walletRepository, never()).save(any());
    }

    @Test
    void withdrawDebitsWalletSavesTransactionAndEmails() {
        when(transactionRepository.findByReferenceId("WDR-W1")).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(arjunWallet));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", 205L);
            return tx;
        });

        TransactionResponse response = walletService.withdraw(
                1L,
                new AmountRequest(new BigDecimal("1250.00"), "  Rent payout ", "W1")
        );

        assertEquals("WDR-W1", response.referenceId());
        assertEquals(TransactionType.WITHDRAWAL, response.type());
        assertEquals(new BigDecimal("1250.00"), response.amount());
        assertEquals(new BigDecimal("3750.00"), response.balanceAfter());
        assertEquals("Rent payout", response.description());
        assertEquals(new BigDecimal("3750.00"), arjunWallet.getBalance());

        verify(walletRepository).save(arjunWallet);
        verify(emailService).sendTransactionNotification(
                eq("arjun@demo.com"),
                eq("Wallet withdrawal successful"),
                anyString()
        );
    }

    @Test
    void withdrawRejectsInsufficientBalance() {
        when(transactionRepository.findByReferenceId("WDR-W2")).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(arjunWallet));

        WalletException ex = assertThrows(
                WalletException.class,
                () -> walletService.withdraw(1L, new AmountRequest(new BigDecimal("6000.00"), "Too much", "W2"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Insufficient wallet balance", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), arjunWallet.getBalance());
        verify(walletRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
        verify(emailService, never()).sendTransactionNotification(any(), any(), any());
    }

    @Test
    void withdrawReturnsExistingTransactionForDuplicateIdempotencyKey() {
        Transaction existing = new Transaction(
                "WDR-W3", arjunWallet, null, TransactionType.WITHDRAWAL,
                new BigDecimal("500.00"), new BigDecimal("4500.00"), "Bank"
        );
        ReflectionTestUtils.setField(existing, "id", 302L);
        when(transactionRepository.findByReferenceId("WDR-W3")).thenReturn(Optional.of(existing));

        TransactionResponse response = walletService.withdraw(
                1L,
                new AmountRequest(new BigDecimal("500.00"), "Bank", "W3")
        );

        assertEquals(302L, response.id());
        verify(walletRepository, never()).findByUserId(any());
        verify(emailService, never()).sendTransactionNotification(any(), any(), any());
    }

    @Test
    void transferDebitsSenderCreditsReceiverLocksInAscendingIdOrderAndEmailsBoth() {
        // Reverse IDs so sender wallet id (20) > receiver wallet id (10)
        when(transactionRepository.findByReferenceId("TRF-T1-DR")).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(2L)).thenReturn(Optional.of(priyaWallet));
        when(walletRepository.findByWalletNumberIgnoreCase("WLT-1001")).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(priyaWallet));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction tx = invocation.getArgument(0);
            ReflectionTestUtils.setField(tx, "id", tx.getReferenceId().endsWith("-DR") ? 401L : 402L);
            return tx;
        });

        TransactionResponse response = walletService.transfer(
                2L,
                new TransferRequest(" WLT-1001 ", new BigDecimal("750.00"), null, "T1")
        );

        // Verify deterministic ascending lock order: 10L before 20L
        InOrder lockOrder = inOrder(walletRepository);
        lockOrder.verify(walletRepository).findByIdForUpdate(10L);
        lockOrder.verify(walletRepository).findByIdForUpdate(20L);

        assertEquals(401L, response.id());
        assertEquals("TRF-T1-DR", response.referenceId());
        assertEquals(TransactionType.TRANSFER_OUT, response.type());
        assertEquals(new BigDecimal("750.00"), response.amount());
        assertEquals(new BigDecimal("1250.00"), response.balanceAfter());
        assertEquals("WLT-1001", response.counterpartyWalletNumber());
        assertEquals("Arjun Kumar", response.counterpartyName());
        assertEquals("Wallet transfer", response.description());

        assertEquals(new BigDecimal("1250.00"), priyaWallet.getBalance());
        assertEquals(new BigDecimal("5750.00"), arjunWallet.getBalance());

        verify(transactionRepository, times(2)).save(any(Transaction.class));
        verify(emailService).sendTransactionNotification(
                eq("priya@demo.com"),
                eq("Wallet transfer sent"),
                anyString()
        );
        verify(emailService).sendTransactionNotification(
                eq("arjun@demo.com"),
                eq("Wallet transfer received"),
                anyString()
        );
    }

    @Test
    void transferRejectsSelfTransfer() {
        when(transactionRepository.findByReferenceId(anyString())).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByWalletNumberIgnoreCase("WLT-1001")).thenReturn(Optional.of(arjunWallet));

        WalletException ex = assertThrows(
                WalletException.class,
                () -> walletService.transfer(1L, new TransferRequest("WLT-1001", new BigDecimal("100.00"), "Self", null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Cannot transfer to your own wallet", ex.getMessage());
        verify(walletRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void transferRejectsInsufficientBalance() {
        when(transactionRepository.findByReferenceId("TRF-T2-DR")).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByWalletNumberIgnoreCase("WLT-1002")).thenReturn(Optional.of(priyaWallet));
        when(walletRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(priyaWallet));

        WalletException ex = assertThrows(
                WalletException.class,
                () -> walletService.transfer(1L, new TransferRequest("WLT-1002", new BigDecimal("9000.00"), "Too high", "T2"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("Insufficient balance for transfer", ex.getMessage());
        assertEquals(new BigDecimal("5000.00"), arjunWallet.getBalance());
        assertEquals(new BigDecimal("2000.00"), priyaWallet.getBalance());
        verify(transactionRepository, never()).save(any());
        verify(emailService, never()).sendTransactionNotification(any(), any(), any());
    }

    @Test
    void transferRejectsUnknownRecipientWallet() {
        when(transactionRepository.findByReferenceId("TRF-T3-DR")).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(arjunWallet));
        when(walletRepository.findByWalletNumberIgnoreCase("WLT-9999")).thenReturn(Optional.empty());

        WalletException ex = assertThrows(
                WalletException.class,
                () -> walletService.transfer(1L, new TransferRequest("WLT-9999", new BigDecimal("100.00"), "Missing", "T3"))
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
        assertTrue(ex.getMessage().contains("WLT-9999"));
    }

    @Test
    void transferReturnsExistingDebitTransactionForDuplicateIdempotencyKey() {
        Transaction existing = new Transaction(
                "TRF-T4-DR", arjunWallet, priyaWallet, TransactionType.TRANSFER_OUT,
                new BigDecimal("300.00"), new BigDecimal("4700.00"), "Dinner"
        );
        ReflectionTestUtils.setField(existing, "id", 500L);
        when(transactionRepository.findByReferenceId("TRF-T4-DR")).thenReturn(Optional.of(existing));

        TransactionResponse response = walletService.transfer(
                1L,
                new TransferRequest("WLT-1002", new BigDecimal("300.00"), "Dinner", "T4")
        );

        assertEquals(500L, response.id());
        assertEquals("TRF-T4-DR", response.referenceId());
        verify(walletRepository, never()).findByUserId(any());
        verify(walletRepository, never()).findByIdForUpdate(any());
        verify(emailService, never()).sendTransactionNotification(any(), any(), any());
    }
}

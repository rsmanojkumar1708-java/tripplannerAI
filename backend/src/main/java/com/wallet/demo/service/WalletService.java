package com.wallet.demo.service;

import com.wallet.demo.dto.*;
import com.wallet.demo.exception.WalletException;
import com.wallet.demo.model.Beneficiary;
import com.wallet.demo.model.Transaction;
import com.wallet.demo.model.TransactionType;
import com.wallet.demo.model.Wallet;
import com.wallet.demo.repository.BeneficiaryRepository;
import com.wallet.demo.repository.TransactionRepository;
import com.wallet.demo.repository.WalletRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final EmailService emailService;

    public WalletService(WalletRepository walletRepository,
                         TransactionRepository transactionRepository,
                         BeneficiaryRepository beneficiaryRepository,
                         EmailService emailService) {
        this.walletRepository = walletRepository;
        this.transactionRepository = transactionRepository;
        this.beneficiaryRepository = beneficiaryRepository;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletForUser(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
        return toWalletResponse(wallet);
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactionsForUser(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
        return transactionRepository.findRecentByWalletId(wallet.getId()).stream()
                .map(this::toTransactionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RecipientSummary> listOtherRecipients(Long currentUserId) {
        return walletRepository.findAllWithUsers().stream()
                .filter(w -> !w.getUser().getId().equals(currentUserId))
                .map(w -> new RecipientSummary(
                        w.getWalletNumber(),
                        w.getUser().getFullName(),
                        w.getUser().getEmail()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> listBeneficiaries(Long userId) {
        return beneficiaryRepository.findByOwnerIdOrderByIdAsc(userId).stream()
                .map(this::toBeneficiaryResponse)
                .toList();
    }

    @Transactional
    public BeneficiaryResponse addBeneficiary(Long userId, BeneficiaryRequest request) {
        Wallet ownerWallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
        Wallet recipientWallet = walletRepository.findByWalletNumberIgnoreCase(request.walletNumber().trim())
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Recipient wallet not found"));

        if (ownerWallet.getId().equals(recipientWallet.getId())) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Cannot add your own wallet as a beneficiary");
        }
        if (beneficiaryRepository.existsByOwnerIdAndWalletId(userId, recipientWallet.getId())) {
            throw new WalletException(HttpStatus.CONFLICT, "This wallet is already a beneficiary");
        }

        Beneficiary beneficiary = beneficiaryRepository.save(new Beneficiary(
                ownerWallet.getUser(),
                recipientWallet,
                request.name().trim()
        ));
        return toBeneficiaryResponse(beneficiary);
    }

    @Transactional
    public TransactionResponse topUp(Long userId, AmountRequest request) {
        String refId = resolveReference("TOPUP", request.idempotencyKey());
        Optional<Transaction> existing = transactionRepository.findByReferenceId(refId);
        if (existing.isPresent()) {
            return toTransactionResponse(existing.get());
        }

        Wallet lookup = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
        Wallet wallet = walletRepository.findByIdForUpdate(lookup.getId())
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));

        BigDecimal amount = normalizeAmount(request.amount());
        BigDecimal newBalance = wallet.getBalance().add(amount);
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        String desc = (request.description() == null || request.description().isBlank())
                ? "Added funds to wallet"
                : request.description().trim();

        Transaction tx = transactionRepository.save(new Transaction(
                refId, wallet, null, TransactionType.TOP_UP, amount, newBalance, desc
        ));
        emailService.sendTransactionNotification(
                wallet.getUser().getEmail(),
                "Wallet top-up successful",
                "Your wallet was credited with " + wallet.getCurrency() + " " + amount
                        + ". New balance: " + wallet.getCurrency() + " " + newBalance + "."
        );
        return toTransactionResponse(tx);
    }

    @Transactional
    public TransactionResponse withdraw(Long userId, AmountRequest request) {
        String refId = resolveReference("WDR", request.idempotencyKey());
        Optional<Transaction> existing = transactionRepository.findByReferenceId(refId);
        if (existing.isPresent()) {
            return toTransactionResponse(existing.get());
        }

        Wallet lookup = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));
        Wallet wallet = walletRepository.findByIdForUpdate(lookup.getId())
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Wallet not found"));

        BigDecimal amount = normalizeAmount(request.amount());
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Insufficient wallet balance");
        }

        BigDecimal newBalance = wallet.getBalance().subtract(amount);
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        String desc = (request.description() == null || request.description().isBlank())
                ? "Withdrew funds to bank"
                : request.description().trim();

        Transaction tx = transactionRepository.save(new Transaction(
                refId, wallet, null, TransactionType.WITHDRAWAL, amount, newBalance, desc
        ));
        emailService.sendTransactionNotification(
                wallet.getUser().getEmail(),
                "Wallet withdrawal successful",
                "Your wallet was debited by " + wallet.getCurrency() + " " + amount
                        + ". New balance: " + wallet.getCurrency() + " " + newBalance + "."
        );
        return toTransactionResponse(tx);
    }

    @Transactional
    public TransactionResponse transfer(Long senderUserId, TransferRequest request) {
        String baseRef = resolveReference("TRF", request.idempotencyKey());
        String debitRef = baseRef + "-DR";
        String creditRef = baseRef + "-CR";

        Optional<Transaction> existing = transactionRepository.findByReferenceId(debitRef);
        if (existing.isPresent()) {
            return toTransactionResponse(existing.get());
        }

        Wallet senderLookup = walletRepository.findByUserId(senderUserId)
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Sender wallet not found"));
        Wallet receiverLookup = walletRepository.findByWalletNumberIgnoreCase(request.recipientWalletNumber().trim())
                .orElseThrow(() -> new WalletException(HttpStatus.NOT_FOUND, "Recipient wallet not found: " + request.recipientWalletNumber()));

        if (senderLookup.getId().equals(receiverLookup.getId())) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Cannot transfer to your own wallet");
        }

        // Lock both wallets in deterministic ascending ID order to prevent deadlocks
        Long firstId = Math.min(senderLookup.getId(), receiverLookup.getId());
        Long secondId = Math.max(senderLookup.getId(), receiverLookup.getId());
        Wallet firstLocked = walletRepository.findByIdForUpdate(firstId).orElseThrow();
        Wallet secondLocked = walletRepository.findByIdForUpdate(secondId).orElseThrow();

        Wallet sender = senderLookup.getId().equals(firstId) ? firstLocked : secondLocked;
        Wallet receiver = receiverLookup.getId().equals(firstId) ? firstLocked : secondLocked;

        BigDecimal amount = normalizeAmount(request.amount());
        if (sender.getBalance().compareTo(amount) < 0) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Insufficient balance for transfer");
        }

        BigDecimal senderNewBalance = sender.getBalance().subtract(amount);
        BigDecimal receiverNewBalance = receiver.getBalance().add(amount);
        sender.setBalance(senderNewBalance);
        receiver.setBalance(receiverNewBalance);

        walletRepository.save(sender);
        walletRepository.save(receiver);

        String note = (request.note() == null || request.note().isBlank())
                ? "Wallet transfer"
                : request.note().trim();

        Transaction debitTx = transactionRepository.save(new Transaction(
                debitRef, sender, receiver, TransactionType.TRANSFER_OUT, amount, senderNewBalance, note
        ));
        transactionRepository.save(new Transaction(
                creditRef, receiver, sender, TransactionType.TRANSFER_IN, amount, receiverNewBalance, note
        ));

        emailService.sendTransactionNotification(
                sender.getUser().getEmail(),
                "Wallet transfer sent",
                "You sent " + sender.getCurrency() + " " + amount + " to "
                        + receiver.getUser().getFullName() + " (" + receiver.getWalletNumber() + "). "
                        + "New balance: " + sender.getCurrency() + " " + senderNewBalance + "."
        );
        emailService.sendTransactionNotification(
                receiver.getUser().getEmail(),
                "Wallet transfer received",
                "You received " + receiver.getCurrency() + " " + amount + " from "
                        + sender.getUser().getFullName() + " (" + sender.getWalletNumber() + "). "
                        + "New balance: " + receiver.getCurrency() + " " + receiverNewBalance + "."
        );

        return toTransactionResponse(debitTx);
    }

    private BigDecimal normalizeAmount(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) <= 0) {
            throw new WalletException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    private String resolveReference(String prefix, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            return prefix + "-" + idempotencyKey.trim();
        }
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    private WalletResponse toWalletResponse(Wallet w) {
        return new WalletResponse(
                w.getId(),
                w.getWalletNumber(),
                w.getUser().getFullName(),
                w.getUser().getEmail(),
                w.getBalance(),
                w.getCurrency(),
                w.getStatus(),
                w.getUpdatedAt()
        );
    }

    private BeneficiaryResponse toBeneficiaryResponse(Beneficiary beneficiary) {
        Wallet wallet = beneficiary.getWallet();
        return new BeneficiaryResponse(
                beneficiary.getId(),
                beneficiary.getDisplayName(),
                wallet.getWalletNumber(),
                wallet.getUser().getFullName()
        );
    }

    private TransactionResponse toTransactionResponse(Transaction t) {
        Wallet cp = t.getCounterpartyWallet();
        return new TransactionResponse(
                t.getId(),
                t.getReferenceId(),
                t.getType(),
                t.getAmount(),
                t.getBalanceAfter(),
                t.getStatus(),
                cp != null ? cp.getWalletNumber() : null,
                cp != null ? cp.getUser().getFullName() : null,
                t.getDescription(),
                t.getCreatedAt()
        );
    }
}

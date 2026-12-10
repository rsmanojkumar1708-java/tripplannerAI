package com.wallet.demo.controller;

import com.wallet.demo.dto.*;
import com.wallet.demo.security.TokenService;
import com.wallet.demo.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wallet")
@Profile("legacy-wallet")
public class WalletController {

    private final WalletService walletService;
    private final TokenService tokenService;

    public WalletController(WalletService walletService, TokenService tokenService) {
        this.walletService = walletService;
        this.tokenService = tokenService;
    }

    @GetMapping("/me")
    public ResponseEntity<WalletResponse> getMyWallet(@RequestHeader("Authorization") String authHeader) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.getWalletForUser(userId));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionResponse>> getTransactions(@RequestHeader("Authorization") String authHeader) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.getTransactionsForUser(userId));
    }

    @GetMapping("/recipients")
    public ResponseEntity<List<RecipientSummary>> getRecipients(@RequestHeader("Authorization") String authHeader) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.listOtherRecipients(userId));
    }

    @GetMapping("/beneficiaries")
    public ResponseEntity<List<BeneficiaryResponse>> getBeneficiaries(
            @RequestHeader("Authorization") String authHeader) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.listBeneficiaries(userId));
    }

    @PostMapping("/beneficiaries")
    public ResponseEntity<BeneficiaryResponse> addBeneficiary(
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody BeneficiaryRequest request) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.status(HttpStatus.CREATED).body(walletService.addBeneficiary(userId, request));
    }

    @PostMapping("/topup")
    public ResponseEntity<TransactionResponse> topUp(
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody AmountRequest request) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.topUp(userId, request));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody AmountRequest request) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.withdraw(userId, request));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @RequestHeader("Authorization") String authHeader,
            @Valid @RequestBody TransferRequest request) {
        Long userId = tokenService.extractUserId(authHeader);
        return ResponseEntity.ok(walletService.transfer(userId, request));
    }

}

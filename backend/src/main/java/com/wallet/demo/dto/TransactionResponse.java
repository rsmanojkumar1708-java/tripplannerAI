package com.wallet.demo.dto;

import com.wallet.demo.model.TransactionStatus;
import com.wallet.demo.model.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
        Long id,
        String referenceId,
        TransactionType type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        TransactionStatus status,
        String counterpartyWalletNumber,
        String counterpartyName,
        String description,
        LocalDateTime createdAt
) {}

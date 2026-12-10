package com.wallet.demo.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WalletResponse(
        Long walletId,
        String walletNumber,
        String ownerName,
        String ownerEmail,
        BigDecimal balance,
        String currency,
        String status,
        LocalDateTime updatedAt
) {}

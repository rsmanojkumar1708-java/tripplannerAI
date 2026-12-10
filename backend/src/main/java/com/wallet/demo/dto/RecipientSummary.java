package com.wallet.demo.dto;

public record RecipientSummary(
        String walletNumber,
        String fullName,
        String email
) {}

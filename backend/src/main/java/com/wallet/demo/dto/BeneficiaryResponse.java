package com.wallet.demo.dto;

public record BeneficiaryResponse(
        Long id,
        String name,
        String walletNumber,
        String recipientName
) {}

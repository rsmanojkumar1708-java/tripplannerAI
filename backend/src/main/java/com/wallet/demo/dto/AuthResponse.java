package com.wallet.demo.dto;

public record AuthResponse(
        String token,
        Long userId,
        String fullName,
        String email,
        String walletNumber
) {}

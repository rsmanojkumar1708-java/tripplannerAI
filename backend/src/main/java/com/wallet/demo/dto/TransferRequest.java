package com.wallet.demo.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record TransferRequest(
        @NotBlank(message = "Recipient wallet number is required") String recipientWalletNumber,
        @NotNull @DecimalMin(value = "1.00", message = "Transfer amount must be at least 1.00") BigDecimal amount,
        String note,
        String idempotencyKey
) {}

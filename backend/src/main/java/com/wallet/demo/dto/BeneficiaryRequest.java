package com.wallet.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BeneficiaryRequest(
        @NotBlank @Size(min = 2, max = 120) String name,
        @NotBlank @Size(max = 32) String walletNumber
) {}

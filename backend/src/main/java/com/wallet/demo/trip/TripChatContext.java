package com.wallet.demo.trip;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TripChatContext(
        @NotBlank @Size(max = 120) String tripName,
        @NotBlank @Size(max = 120) String originCity,
        @Min(1) @Max(60) int days,
        @Min(1) @Max(20) int groupSize,
        @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal currentSpend
) {
}

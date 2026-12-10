package com.wallet.demo.trip;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TripExpenseRequest(
        @NotNull ExpenseCategory category,
        @NotBlank @Size(max = 160) String description,
        @NotBlank @Size(max = 80) String paidBy,
        @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount
) {
}

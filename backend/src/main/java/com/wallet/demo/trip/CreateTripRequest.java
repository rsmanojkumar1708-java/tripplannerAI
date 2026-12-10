package com.wallet.demo.trip;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateTripRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 120) String originCity,
        @NotNull LocalDate startDate,
        @Min(1) @Max(60) int days,
        @NotEmpty @Size(max = 20) List<@NotBlank @Size(max = 80) String> participants
) {
}

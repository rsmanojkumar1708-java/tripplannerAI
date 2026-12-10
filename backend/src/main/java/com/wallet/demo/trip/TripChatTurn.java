package com.wallet.demo.trip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TripChatTurn(
        @NotBlank @Pattern(regexp = "(?i)user|assistant") String role,
        @NotBlank String content
) {
}

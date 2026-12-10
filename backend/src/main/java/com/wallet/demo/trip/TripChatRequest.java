package com.wallet.demo.trip;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TripChatRequest(
        @NotEmpty @Size(max = 16) List<@Valid TripChatTurn> messages,
        @NotNull @Valid TripChatContext context
) {
}

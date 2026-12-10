package com.wallet.demo.trip;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TripChatRequestValidationTest {

    @Test
    void acceptsChatContentLongerThanFiftyThousandCharacters() {
        TripChatRequest request = new TripChatRequest(
                List.of(new TripChatTurn("user", "x".repeat(50_001))),
                new TripChatContext("Kerala with friends", "Bengaluru", 5, 3, BigDecimal.ZERO));

        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(validatorFactory.getValidator().validate(request).isEmpty());
        }
    }
}

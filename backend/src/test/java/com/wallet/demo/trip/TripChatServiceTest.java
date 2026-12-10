package com.wallet.demo.trip;

import com.wallet.demo.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TripChatServiceTest {

    @Test
    void chatExplainsWhenProviderKeysAreNotConfigured() {
        TripChatService service = new TripChatService("", "gemini-3.8-flash", "", "gpt-4o-mini");
        TripChatRequest request = new TripChatRequest(
                List.of(new TripChatTurn("user", "Suggest places in Kerala")),
                new TripChatContext("Kerala with friends", "Bengaluru", 5, 3, BigDecimal.ZERO));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> service.reply(request));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        var response = new GlobalExceptionHandler().handleResponseStatus(exception);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("Set GEMINI_API_KEY or OPENAI_API_KEY to enable the Kerala trip chatbot",
                response.getBody().message());
    }
}

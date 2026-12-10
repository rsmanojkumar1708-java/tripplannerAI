package com.wallet.demo.trip;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class TripChatController {

    private final TripChatService tripChatService;

    public TripChatController(TripChatService tripChatService) {
        this.tripChatService = tripChatService;
    }

    @PostMapping
    public TripChatResponse chat(@Valid @RequestBody TripChatRequest request) {
        return new TripChatResponse(tripChatService.reply(request));
    }
}

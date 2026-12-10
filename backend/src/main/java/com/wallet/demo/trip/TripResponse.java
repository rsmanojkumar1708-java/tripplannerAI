package com.wallet.demo.trip;

import java.time.LocalDate;
import java.util.List;

public record TripResponse(
        Long id,
        String name,
        String originCity,
        LocalDate startDate,
        int days,
        List<String> participants
) {
}

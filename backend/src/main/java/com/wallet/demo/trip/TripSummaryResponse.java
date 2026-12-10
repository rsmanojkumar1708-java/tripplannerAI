package com.wallet.demo.trip;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record TripSummaryResponse(
        Long tripId,
        BigDecimal totalSpent,
        BigDecimal averageShare,
        Map<String, BigDecimal> categoryTotals,
        List<ParticipantBalance> balances,
        List<Settlement> settlements
) {
    public record ParticipantBalance(String participant, BigDecimal paid, BigDecimal netBalance) {
    }

    public record Settlement(String from, String to, BigDecimal amount) {
    }
}

package com.wallet.demo.trip;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class TripPersistenceIntegrationTest {

    @Autowired
    private TripService tripService;

    @Test
    void createsTripPersistsExpensesAndReturnsSettleUpSummary() {
        TripResponse trip = tripService.createTrip(new CreateTripRequest(
                "Kerala weekend", "Kochi", LocalDate.of(2026, 12, 20), 3,
                List.of("Asha", "Rahul")));

        tripService.addExpense(trip.id(), new TripExpenseRequest(
                ExpenseCategory.FOOD, "Lunch", "Asha", new BigDecimal("900.00")));

        assertEquals(2, tripService.getTrip(trip.id()).participants().size());
        assertEquals(1, tripService.getExpenses(trip.id()).size());
        TripSummaryResponse summary = tripService.getSummary(trip.id());
        assertEquals(new BigDecimal("900.00"), summary.totalSpent());
        assertEquals(new BigDecimal("450.00"), summary.averageShare());
        assertEquals("Rahul", summary.settlements().get(0).from());
        assertEquals(new BigDecimal("450.00"), summary.settlements().get(0).amount());

        tripService.deleteExpense(trip.id(), tripService.getExpenses(trip.id()).get(0).id());
        assertEquals(BigDecimal.ZERO.setScale(2), tripService.getSummary(trip.id()).totalSpent());
    }
}

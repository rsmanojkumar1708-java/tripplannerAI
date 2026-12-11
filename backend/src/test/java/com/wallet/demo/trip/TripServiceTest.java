package com.wallet.demo.trip;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripServiceTest {

    @Test
    void listsSharedTripsNewestFirst() {
        TripRepository tripRepository = mock(TripRepository.class);
        TripPlan older = new TripPlan(
                "Older trip", "Kochi", LocalDate.of(2026, 12, 10), 3, List.of("Asha"));
        ReflectionTestUtils.setField(older, "id", 1L);
        TripPlan newest = new TripPlan(
                "Kerala trip", "Bengaluru", LocalDate.of(2026, 12, 20), 5, List.of("Asha"));
        ReflectionTestUtils.setField(newest, "id", 2L);
        when(tripRepository.findAllByOrderByIdDesc()).thenReturn(List.of(newest, older));
        TripService service = new TripService(tripRepository, mock(TripExpenseRepository.class));

        List<TripResponse> trips = service.getTrips();

        assertEquals(2L, trips.get(0).id());
        assertEquals("Kerala trip", trips.get(0).name());
    }

    @Test
    void summarySplitsRemainderCentsAndProducesBalancedSettlements() {
        TripRepository tripRepository = mock(TripRepository.class);
        TripExpenseRepository expenseRepository = mock(TripExpenseRepository.class);
        TripService service = new TripService(tripRepository, expenseRepository);
        TripPlan trip = new TripPlan(
                "Kerala trip", "Bengaluru", LocalDate.of(2026, 12, 20), 5,
                List.of("Asha", "Rahul", "Sam"));
        ReflectionTestUtils.setField(trip, "id", 1L);
        TripExpense expense = new TripExpense(
                trip, ExpenseCategory.FOOD, "Dinner", "Asha", new BigDecimal("10.01"));
        when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));
        when(expenseRepository.findByTripId(1L)).thenReturn(List.of(expense));

        TripSummaryResponse summary = service.getSummary(1L);

        assertEquals(new BigDecimal("10.01"), summary.totalSpent());
        assertEquals(new BigDecimal("3.34"), summary.averageShare());
        assertEquals(new BigDecimal("6.67"), summary.balances().get(0).netBalance());
        assertEquals(new BigDecimal("-3.34"), summary.balances().get(1).netBalance());
        assertEquals(new BigDecimal("-3.33"), summary.balances().get(2).netBalance());
        assertEquals("Rahul", summary.settlements().get(0).from());
        assertEquals("Asha", summary.settlements().get(0).to());
        assertEquals(new BigDecimal("3.34"), summary.settlements().get(0).amount());
        assertEquals(new BigDecimal("3.33"), summary.settlements().get(1).amount());
    }

    @Test
    void creatingTripRejectsDuplicateParticipantNamesIgnoringCase() {
        TripRepository tripRepository = mock(TripRepository.class);
        TripService service = new TripService(tripRepository, mock(TripExpenseRepository.class));
        CreateTripRequest request = new CreateTripRequest(
                "Kerala trip", "Bengaluru", LocalDate.of(2026, 12, 20), 5,
                List.of("Asha", " asha "));

        assertThrows(ResponseStatusException.class, () -> service.createTrip(request));
        verify(tripRepository, org.mockito.Mockito.never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void summaryAllocatesRoundingRemainderAcrossTripTotalInsteadOfPerExpense() {
        TripRepository tripRepository = mock(TripRepository.class);
        TripExpenseRepository expenseRepository = mock(TripExpenseRepository.class);
        TripService service = new TripService(tripRepository, expenseRepository);
        TripPlan trip = new TripPlan(
                "Kerala trip", "Bengaluru", LocalDate.of(2026, 12, 20), 5,
                List.of("Asha", "Rahul", "Sam"));
        ReflectionTestUtils.setField(trip, "id", 1L);
        when(tripRepository.findById(1L)).thenReturn(Optional.of(trip));
        when(expenseRepository.findByTripId(1L)).thenReturn(List.of(
                new TripExpense(trip, ExpenseCategory.FOOD, "Tea", "Asha", new BigDecimal("0.01")),
                new TripExpense(trip, ExpenseCategory.FOOD, "Snack", "Asha", new BigDecimal("0.01"))));

        TripSummaryResponse summary = service.getSummary(1L);

        assertEquals(new BigDecimal("0.01"), summary.balances().get(0).netBalance());
        assertEquals(new BigDecimal("-0.01"), summary.balances().get(1).netBalance());
        assertEquals(BigDecimal.ZERO.setScale(2), summary.balances().get(2).netBalance());
    }
}

package com.wallet.demo.trip;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse createTrip(@Valid @RequestBody CreateTripRequest request) {
        return tripService.createTrip(request);
    }

    @GetMapping
    public List<TripResponse> getTrips() {
        return tripService.getTrips();
    }

    @GetMapping("/{tripId}")
    public TripResponse getTrip(@PathVariable Long tripId) {
        return tripService.getTrip(tripId);
    }

    @PostMapping("/{tripId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    public TripExpenseResponse addExpense(@PathVariable Long tripId,
                                          @Valid @RequestBody TripExpenseRequest request) {
        return tripService.addExpense(tripId, request);
    }

    @GetMapping("/{tripId}/expenses")
    public List<TripExpenseResponse> getExpenses(@PathVariable Long tripId) {
        return tripService.getExpenses(tripId);
    }

    @DeleteMapping("/{tripId}/expenses/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteExpense(@PathVariable Long tripId, @PathVariable Long expenseId) {
        tripService.deleteExpense(tripId, expenseId);
    }

    @GetMapping("/{tripId}/summary")
    public TripSummaryResponse getSummary(@PathVariable Long tripId) {
        return tripService.getSummary(tripId);
    }
}

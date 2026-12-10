package com.wallet.demo.trip;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TripExpenseRepository extends JpaRepository<TripExpense, Long> {
    List<TripExpense> findByTripIdOrderByCreatedAtDesc(Long tripId);

    List<TripExpense> findByTripId(Long tripId);

    Optional<TripExpense> findByIdAndTripId(Long id, Long tripId);
}

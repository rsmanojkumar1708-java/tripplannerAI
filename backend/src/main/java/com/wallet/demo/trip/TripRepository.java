package com.wallet.demo.trip;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TripRepository extends JpaRepository<TripPlan, Long> {
    List<TripPlan> findAllByOrderByIdDesc();
}

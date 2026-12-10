package com.wallet.demo.trip;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TripRepository extends JpaRepository<TripPlan, Long> {
}

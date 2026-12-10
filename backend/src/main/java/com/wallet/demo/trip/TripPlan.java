package com.wallet.demo.trip;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trip_plans")
public class TripPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_name", nullable = false, length = 120)
    private String name;

    @Column(name = "origin_city", nullable = false, length = 120)
    private String originCity;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "trip_days", nullable = false)
    private int days;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "trip_participants", joinColumns = @JoinColumn(name = "trip_id"))
    @OrderColumn(name = "participant_order")
    @Column(name = "participant_name", nullable = false, length = 80)
    private List<String> participants = new ArrayList<>();

    protected TripPlan() {
    }

    public TripPlan(String name, String originCity, LocalDate startDate, int days, List<String> participants) {
        this.name = name;
        this.originCity = originCity;
        this.startDate = startDate;
        this.days = days;
        this.participants = new ArrayList<>(participants);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getOriginCity() {
        return originCity;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public int getDays() {
        return days;
    }

    public List<String> getParticipants() {
        return List.copyOf(participants);
    }
}

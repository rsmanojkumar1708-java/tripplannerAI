package com.wallet.demo.trip;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class TripService {

    private static final BigDecimal CENT = new BigDecimal("0.01");

    private final TripRepository tripRepository;
    private final TripExpenseRepository expenseRepository;

    public TripService(TripRepository tripRepository, TripExpenseRepository expenseRepository) {
        this.tripRepository = tripRepository;
        this.expenseRepository = expenseRepository;
    }

    @Transactional
    public TripResponse createTrip(CreateTripRequest request) {
        List<String> participants = request.participants().stream()
                .map(String::trim)
                .toList();
        long uniqueParticipants = participants.stream()
                .map(name -> name.toLowerCase(Locale.ROOT))
                .distinct()
                .count();
        if (uniqueParticipants != participants.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Participant names must be unique");
        }

        TripPlan trip = tripRepository.save(new TripPlan(
                request.name().trim(),
                request.originCity().trim(),
                request.startDate(),
                request.days(),
                participants
        ));
        return toTripResponse(trip);
    }

    @Transactional(readOnly = true)
    public TripResponse getTrip(Long tripId) {
        return toTripResponse(requireTrip(tripId));
    }

    @Transactional(readOnly = true)
    public List<TripResponse> getTrips() {
        return tripRepository.findAllByOrderByIdDesc().stream()
                .map(TripService::toTripResponse)
                .toList();
    }

    @Transactional
    public TripExpenseResponse addExpense(Long tripId, TripExpenseRequest request) {
        TripPlan trip = requireTrip(tripId);
        String paidBy = trip.getParticipants().stream()
                .filter(name -> name.equalsIgnoreCase(request.paidBy().trim()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Payer must be a trip participant"));

        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        TripExpense expense = expenseRepository.save(new TripExpense(
                trip,
                request.category(),
                request.description().trim(),
                paidBy,
                amount
        ));
        return toExpenseResponse(expense);
    }

    @Transactional(readOnly = true)
    public List<TripExpenseResponse> getExpenses(Long tripId) {
        requireTrip(tripId);
        return expenseRepository.findByTripIdOrderByCreatedAtDesc(tripId).stream()
                .map(TripService::toExpenseResponse)
                .toList();
    }

    @Transactional
    public void deleteExpense(Long tripId, Long expenseId) {
        TripExpense expense = expenseRepository.findByIdAndTripId(expenseId, tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
        expenseRepository.delete(expense);
    }

    @Transactional(readOnly = true)
    public TripSummaryResponse getSummary(Long tripId) {
        TripPlan trip = requireTrip(tripId);
        List<String> participants = trip.getParticipants();
        List<TripExpense> expenses = expenseRepository.findByTripId(tripId);

        Map<String, BigDecimal> paidByParticipant = new HashMap<>();
        Map<ExpenseCategory, BigDecimal> totalsByCategory = new EnumMap<>(ExpenseCategory.class);
        participants.forEach(name -> paidByParticipant.put(name, BigDecimal.ZERO.setScale(2)));
        BigDecimal totalSpent = BigDecimal.ZERO.setScale(2);
        for (TripExpense expense : expenses) {
            totalSpent = totalSpent.add(expense.getAmount());
            paidByParticipant.merge(expense.getPaidBy(), expense.getAmount(), BigDecimal::add);
            totalsByCategory.merge(expense.getCategory(), expense.getAmount(), BigDecimal::add);
        }

        Map<String, BigDecimal> netBalances = new HashMap<>();
        BigDecimal participantCount = BigDecimal.valueOf(participants.size());
        BigDecimal equalShare = totalSpent.divide(participantCount, 2, RoundingMode.DOWN);
        int remainingCents = totalSpent
                .subtract(equalShare.multiply(participantCount))
                .movePointRight(2)
                .intValueExact();
        for (int index = 0; index < participants.size(); index++) {
            String participant = participants.get(index);
            BigDecimal share = index < remainingCents ? equalShare.add(CENT) : equalShare;
            netBalances.put(participant, paidByParticipant.get(participant).subtract(share));
        }

        List<TripSummaryResponse.ParticipantBalance> balances = participants.stream()
                .map(name -> new TripSummaryResponse.ParticipantBalance(
                        name,
                        paidByParticipant.get(name),
                        netBalances.get(name).setScale(2, RoundingMode.HALF_UP)))
                .toList();
        Map<String, BigDecimal> categoryTotals = new HashMap<>();
        totalsByCategory.forEach((category, amount) -> categoryTotals.put(category.name(), amount));

        return new TripSummaryResponse(
                tripId,
                totalSpent,
                totalSpent.divide(participantCount, 2, RoundingMode.HALF_UP),
                categoryTotals,
                balances,
                calculateSettlements(participants, netBalances)
        );
    }

    private TripPlan requireTrip(Long tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
    }

    private static TripResponse toTripResponse(TripPlan trip) {
        return new TripResponse(
                trip.getId(),
                trip.getName(),
                trip.getOriginCity(),
                trip.getStartDate(),
                trip.getDays(),
                trip.getParticipants()
        );
    }

    private static TripExpenseResponse toExpenseResponse(TripExpense expense) {
        return new TripExpenseResponse(
                expense.getId(),
                expense.getCategory(),
                expense.getDescription(),
                expense.getPaidBy(),
                expense.getAmount(),
                expense.getCreatedAt()
        );
    }

    private static List<TripSummaryResponse.Settlement> calculateSettlements(
            List<String> participants, Map<String, BigDecimal> netBalances) {
        List<MutableBalance> debtors = new ArrayList<>();
        List<MutableBalance> creditors = new ArrayList<>();
        for (String participant : participants) {
            BigDecimal balance = netBalances.get(participant).setScale(2, RoundingMode.HALF_UP);
            if (balance.signum() < 0) {
                debtors.add(new MutableBalance(participant, balance.abs()));
            } else if (balance.signum() > 0) {
                creditors.add(new MutableBalance(participant, balance));
            }
        }

        List<TripSummaryResponse.Settlement> settlements = new ArrayList<>();
        int debtorIndex = 0;
        int creditorIndex = 0;
        while (debtorIndex < debtors.size() && creditorIndex < creditors.size()) {
            MutableBalance debtor = debtors.get(debtorIndex);
            MutableBalance creditor = creditors.get(creditorIndex);
            BigDecimal amount = debtor.amount.min(creditor.amount);
            settlements.add(new TripSummaryResponse.Settlement(debtor.name, creditor.name, amount));
            debtor.amount = debtor.amount.subtract(amount);
            creditor.amount = creditor.amount.subtract(amount);
            if (debtor.amount.signum() == 0) {
                debtorIndex++;
            }
            if (creditor.amount.signum() == 0) {
                creditorIndex++;
            }
        }
        return settlements;
    }

    private static final class MutableBalance {
        private final String name;
        private BigDecimal amount;

        private MutableBalance(String name, BigDecimal amount) {
            this.name = name;
            this.amount = amount;
        }
    }
}

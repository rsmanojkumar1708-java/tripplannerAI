package com.wallet.demo.repository;

import com.wallet.demo.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByReferenceId(String referenceId);

    @Query("SELECT t FROM Transaction t " +
           "LEFT JOIN FETCH t.counterpartyWallet cw " +
           "LEFT JOIN FETCH cw.user " +
           "WHERE t.wallet.id = :walletId " +
           "ORDER BY t.createdAt DESC, t.id DESC")
    List<Transaction> findRecentByWalletId(@Param("walletId") Long walletId);
}

package com.wallet.demo.repository;

import com.wallet.demo.model.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {

    List<Beneficiary> findByOwnerIdOrderByIdAsc(Long ownerId);

    boolean existsByOwnerIdAndWalletId(Long ownerId, Long walletId);
}

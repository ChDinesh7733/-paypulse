package com.paypulse.wallet.repository;

import com.paypulse.wallet.entity.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    @Query("SELECT le FROM LedgerEntry le WHERE le.wallet.id = :walletId ORDER BY le.createdAt DESC")
    List<LedgerEntry> findByWalletIdOrderByCreatedAtDesc(@Param("walletId") UUID walletId);

    List<LedgerEntry> findByTransactionId(UUID transactionId);
}

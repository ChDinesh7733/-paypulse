package com.paypulse.frontier.pqc.repository;

import com.paypulse.frontier.pqc.entity.SignedPaymentAuthorizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SignedPaymentAuthorizationRepository extends JpaRepository<SignedPaymentAuthorizationEntity, String> {
    Optional<SignedPaymentAuthorizationEntity> findByPaymentReference(String paymentReference);
}

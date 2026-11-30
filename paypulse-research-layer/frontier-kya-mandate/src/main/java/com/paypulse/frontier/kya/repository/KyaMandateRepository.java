package com.paypulse.frontier.kya.repository;

import com.paypulse.frontier.kya.entity.KyaMandateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KyaMandateRepository extends JpaRepository<KyaMandateEntity, String> {
    List<KyaMandateEntity> findByParentMandateId(String parentMandateId);
    List<KyaMandateEntity> findByIssuerId(String issuerId);
    List<KyaMandateEntity> findBySubjectAgentId(String subjectAgentId);
}

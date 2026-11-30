package com.paypulse.frontier.flowscore.service;

import com.paypulse.frontier.flowscore.engine.CashFlowFeatureExtractor;
import com.paypulse.frontier.flowscore.engine.FlowScoreScoringModel;
import com.paypulse.frontier.flowscore.engine.UnderwritingDecisionEngine;
import com.paypulse.frontier.flowscore.entity.CashFlowTransactionEntity;
import com.paypulse.frontier.flowscore.entity.FlowScoreProfileEntity;
import com.paypulse.frontier.flowscore.entity.UnderwritingAssessmentEntity;
import com.paypulse.frontier.flowscore.model.*;
import com.paypulse.frontier.flowscore.repository.CashFlowTransactionRepository;
import com.paypulse.frontier.flowscore.repository.FlowScoreProfileRepository;
import com.paypulse.frontier.flowscore.repository.UnderwritingAssessmentRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlowScoreService {

    private final FlowScoreProfileRepository profileRepository;
    private final CashFlowTransactionRepository transactionRepository;
    private final UnderwritingAssessmentRepository assessmentRepository;
    private final CashFlowFeatureExtractor featureExtractor;
    private final FlowScoreScoringModel scoringModel;
    private final UnderwritingDecisionEngine decisionEngine;

    @PostConstruct
    public void init() {
        seedCanonicalProfiles();
    }

    @Transactional
    public FlowScoreProfileEntity createProfile(String userId, String userName, String employmentType) {
        FlowScoreProfileEntity entity = FlowScoreProfileEntity.builder()
                .profileId("prof_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .userName(userName != null ? userName : userId)
                .employmentType(employmentType != null ? employmentType : "GIG_FREELANCER")
                .latestFlowScore(300)
                .latestCreditTier(CreditTier.POOR.name())
                .recommendedCreditLimit(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP))
                .lastAssessedAt(Instant.now())
                .createdAt(Instant.now())
                .build();

        return profileRepository.save(entity);
    }

    @Transactional
    public void ingestTransactions(String userId, List<CashFlowTransaction> txList) {
        if (txList == null || txList.isEmpty()) return;

        List<CashFlowTransactionEntity> entities = txList.stream().map(tx -> CashFlowTransactionEntity.builder()
                .transactionId(tx.getTransactionId() != null ? tx.getTransactionId() : "tx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .direction(tx.getDirection())
                .amount(tx.getAmount().setScale(4, RoundingMode.HALF_UP))
                .category(tx.getCategory() != null ? tx.getCategory() : "GENERAL")
                .postBalance(tx.getPostBalance() != null ? tx.getPostBalance().setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO)
                .transactionTime(tx.getTimestamp() != null ? tx.getTimestamp() : Instant.now())
                .build()).collect(Collectors.toList());

        transactionRepository.saveAll(entities);
        log.info("Ingested {} transactions for user [{}]", entities.size(), userId);
    }

    @Transactional
    public FlowScoreReport underwriteUser(String userId) {
        long start = System.nanoTime();

        FlowScoreProfileEntity profile = profileRepository.findByUserId(userId)
                .orElseGet(() -> createProfile(userId, userId, "GIG_FREELANCER"));

        List<CashFlowTransactionEntity> txEntities = transactionRepository.findByUserIdOrderByTransactionTimeAsc(userId);

        List<CashFlowTransaction> domainTxs = txEntities.stream().map(e -> CashFlowTransaction.builder()
                .transactionId(e.getTransactionId())
                .userId(e.getUserId())
                .direction(e.getDirection())
                .amount(e.getAmount())
                .category(e.getCategory())
                .postBalance(e.getPostBalance())
                .timestamp(e.getTransactionTime())
                .build()).collect(Collectors.toList());

        // 1. Feature Extraction
        CashFlowFeatures features = featureExtractor.extractFeatures(userId, domainTxs);

        // 2. Scoring Kernel
        FlowScoreScoringModel.ScoreResult scoreResult = scoringModel.calculateScore(features);

        // 3. Underwriting Decision & Limits
        UnderwritingDecisionEngine.DecisionOutcome decision = decisionEngine.evaluateDecision(scoreResult, features);

        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        // 4. Update Profile
        profile.setLatestFlowScore(scoreResult.score);
        profile.setLatestCreditTier(scoreResult.tier.name());
        profile.setRecommendedCreditLimit(decision.creditLimit.setScale(4, RoundingMode.HALF_UP));
        profile.setLastAssessedAt(Instant.now());
        profileRepository.save(profile);

        // 5. Persist Audit Record
        String explainability = scoreResult.factors.stream()
                .map(f -> f.getFactorName() + ": " + f.getScoreContributionPoints() + " pts (" + f.getImpact() + ")")
                .collect(Collectors.joining("; "));

        UnderwritingAssessmentEntity assessment = UnderwritingAssessmentEntity.builder()
                .assessmentId("ass_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .flowScore(scoreResult.score)
                .creditTier(scoreResult.tier.name())
                .decision(decision.decision)
                .maxCreditLimit(decision.creditLimit.setScale(4, RoundingMode.HALF_UP))
                .inflowRegularityScore(features.getInflowRegularityScore())
                .bufferDays(features.getBufferDays())
                .netSavings(features.getNetSavings())
                .nsfIncidentsCount(features.getNsfIncidentsCount())
                .explainabilitySummary(explainability)
                .evaluationLatencyMs(elapsedMs)
                .assessedAt(Instant.now())
                .build();
        assessmentRepository.save(assessment);

        log.info("Underwritten user [{}]: Score={}, Tier={}, Decision={}, Limit={}",
                userId, scoreResult.score, scoreResult.tier, decision.decision, decision.creditLimit);

        return FlowScoreReport.builder()
                .userId(userId)
                .flowScore(scoreResult.score)
                .creditTier(scoreResult.tier)
                .decision(decision.decision)
                .recommendedCreditLimit(decision.creditLimit)
                .features(features)
                .topAttributionFactors(scoreResult.factors)
                .adverseActionNotice(decision.adverseActionSummary)
                .evaluationLatencyMs(elapsedMs)
                .assessedAt(Instant.now())
                .build();
    }

    public FlowScoreProfileEntity getProfile(String userId) {
        return profileRepository.findByUserId(userId)
                .orElseThrow(() -> new NoSuchElementException("Profile not found: " + userId));
    }

    public List<FlowScoreProfileEntity> getAllProfiles() {
        return profileRepository.findAll();
    }

    public UnderwritingAssessmentEntity getLatestAssessment(String userId) {
        return assessmentRepository.findTopByUserIdOrderByAssessedAtDesc(userId)
                .orElseThrow(() -> new NoSuchElementException("No assessment history for user: " + userId));
    }

    private void seedCanonicalProfiles() {
        if (profileRepository.findByUserId("user_freelancer_raj").isPresent()) {
            return;
        }

        log.info("Seeding canonical FlowScore alternative underwriting profiles...");
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // --- Profile 1: user_freelancer_raj (Excellent steady freelancer) ---
        createProfile("user_freelancer_raj", "Rajesh Sharma", "TECH_FREELANCER");
        List<CashFlowTransaction> rajTxs = new ArrayList<>();
        BigDecimal bal = new BigDecimal("4000.00");
        for (int i = 60; i >= 0; i -= 14) {
            // Bi-weekly invoice payment $3,500
            bal = bal.add(new BigDecimal("3500.00"));
            rajTxs.add(CashFlowTransaction.builder()
                    .userId("user_freelancer_raj")
                    .direction("INFLOW")
                    .amount(new BigDecimal("3500.00"))
                    .category("CLIENT_PAYMENT")
                    .postBalance(bal)
                    .timestamp(now.minus(i, ChronoUnit.DAYS))
                    .build());

            // Bi-weekly living expenses $1,200
            bal = bal.subtract(new BigDecimal("1200.00"));
            rajTxs.add(CashFlowTransaction.builder()
                    .userId("user_freelancer_raj")
                    .direction("OUTFLOW")
                    .amount(new BigDecimal("1200.00"))
                    .category("RENT_UTILITIES")
                    .postBalance(bal)
                    .timestamp(now.minus(Math.max(0, i - 3), ChronoUnit.DAYS))
                    .build());
        }
        ingestTransactions("user_freelancer_raj", rajTxs);
        underwriteUser("user_freelancer_raj");

        // --- Profile 2: user_creator_priya (Fair / Volatile Content Creator) ---
        createProfile("user_creator_priya", "Priya Patel", "CREATOR_GIG");
        List<CashFlowTransaction> priyaTxs = new ArrayList<>();
        bal = new BigDecimal("800.00");
        // Sporadic inflows
        priyaTxs.add(CashFlowTransaction.builder().userId("user_creator_priya").direction("INFLOW").amount(new BigDecimal("1800.00")).category("SPONSORSHIP").postBalance(bal.add(new BigDecimal("1800.00"))).timestamp(now.minus(45, ChronoUnit.DAYS)).build());
        bal = bal.add(new BigDecimal("1800.00")).subtract(new BigDecimal("1400.00"));
        priyaTxs.add(CashFlowTransaction.builder().userId("user_creator_priya").direction("OUTFLOW").amount(new BigDecimal("1400.00")).category("DISCRETIONARY").postBalance(bal).timestamp(now.minus(30, ChronoUnit.DAYS)).build());
        priyaTxs.add(CashFlowTransaction.builder().userId("user_creator_priya").direction("INFLOW").amount(new BigDecimal("1200.00")).category("CREATOR_FUND").postBalance(bal.add(new BigDecimal("1200.00"))).timestamp(now.minus(12, ChronoUnit.DAYS)).build());
        bal = bal.add(new BigDecimal("1200.00")).subtract(new BigDecimal("900.00"));
        priyaTxs.add(CashFlowTransaction.builder().userId("user_creator_priya").direction("OUTFLOW").amount(new BigDecimal("900.00")).category("LIVING").postBalance(bal).timestamp(now.minus(2, ChronoUnit.DAYS)).build());
        ingestTransactions("user_creator_priya", priyaTxs);
        underwriteUser("user_creator_priya");

        // --- Profile 3: user_distressed_vikram (Poor / Multiple Overdrafts) ---
        createProfile("user_distressed_vikram", "Vikram Verma", "DELIVERY_GIG");
        List<CashFlowTransaction> vikramTxs = new ArrayList<>();
        bal = new BigDecimal("150.00");
        vikramTxs.add(CashFlowTransaction.builder().userId("user_distressed_vikram").direction("INFLOW").amount(new BigDecimal("600.00")).category("RIDE_SHARE").postBalance(new BigDecimal("750.00")).timestamp(now.minus(30, ChronoUnit.DAYS)).build());
        vikramTxs.add(CashFlowTransaction.builder().userId("user_distressed_vikram").direction("OUTFLOW").amount(new BigDecimal("800.00")).category("AUTO_LOAN").postBalance(new BigDecimal("-50.00")).timestamp(now.minus(20, ChronoUnit.DAYS)).build());
        vikramTxs.add(CashFlowTransaction.builder().userId("user_distressed_vikram").direction("OUTFLOW").amount(new BigDecimal("35.00")).category("OVERDRAFT_FEE").postBalance(new BigDecimal("-85.00")).timestamp(now.minus(19, ChronoUnit.DAYS)).build());
        vikramTxs.add(CashFlowTransaction.builder().userId("user_distressed_vikram").direction("OUTFLOW").amount(new BigDecimal("35.00")).category("OVERDRAFT_FEE").postBalance(new BigDecimal("-120.00")).timestamp(now.minus(10, ChronoUnit.DAYS)).build());
        vikramTxs.add(CashFlowTransaction.builder().userId("user_distressed_vikram").direction("INFLOW").amount(new BigDecimal("200.00")).category("DELIVERY").postBalance(new BigDecimal("80.00")).timestamp(now.minus(3, ChronoUnit.DAYS)).build());
        ingestTransactions("user_distressed_vikram", vikramTxs);
        underwriteUser("user_distressed_vikram");

        log.info("Canonical FlowScore underwriting profiles successfully seeded.");
    }
}

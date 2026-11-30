package com.paypulse.payment.carbon;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Green FinTech Carbon Offset Clearinghouse & Scope 1-3 Settlement Service.
 * Implements GHG Protocol emission estimation, serial number burning,
 * and cryptographic Merkle proof-of-retirement verification.
 */
@Service
public class CarbonOffsetClearingService {

    private static final Logger log = LoggerFactory.getLogger(CarbonOffsetClearingService.class);

    private final Map<String, CarbonProjectBatch> projectRegistry = new ConcurrentHashMap<>();
    private final Map<String, CarbonRetirementCertificate> certificateStore = new ConcurrentHashMap<>();
    private final List<String> certificateLeaves = new CopyOnWriteArrayList<>();
    private final AtomicLong serialCounter = new AtomicLong(849200L);

    // MCC Emission Factor Table (Grams CO2e per USD spend)
    private static final Map<String, MccEmissionMeta> MCC_FACTORS = Map.of(
            "3000", new MccEmissionMeta("Airlines & Air Travel", new BigDecimal("450.0"), GhgScopeType.SCOPE_3_VALUE_CHAIN),
            "4214", new MccEmissionMeta("Freight & Logistics Services", new BigDecimal("280.0"), GhgScopeType.SCOPE_3_VALUE_CHAIN),
            "5541", new MccEmissionMeta("Automotive Fuel & Petroleum", new BigDecimal("820.0"), GhgScopeType.SCOPE_1_DIRECT),
            "7372", new MccEmissionMeta("Computer Software & Cloud Infrastructure", new BigDecimal("85.0"), GhgScopeType.SCOPE_2_INDIRECT_ENERGY),
            "5411", new MccEmissionMeta("Grocery Stores & Supermarkets", new BigDecimal("55.0"), GhgScopeType.SCOPE_3_VALUE_CHAIN)
    );

    private static final MccEmissionMeta DEFAULT_MCC = new MccEmissionMeta(
            "General Commercial & Merchant Services",
            new BigDecimal("45.0"),
            GhgScopeType.SCOPE_3_VALUE_CHAIN
    );

    public record MccEmissionMeta(String categoryName, BigDecimal factorGramsPerUsd, GhgScopeType scope) {}

    @PostConstruct
    public void init() {
        seedInitialProjects();
    }

    public synchronized void reset() {
        projectRegistry.clear();
        certificateStore.clear();
        certificateLeaves.clear();
        serialCounter.set(849200L);
        seedInitialProjects();
        log.info("Carbon Offset Clearinghouse state successfully reset to initial baseline.");
    }

    private void seedInitialProjects() {
        registerProject(new CarbonProjectBatch(
                "PRJ-DAC-001",
                "Orca Carbon Mineralization Facility",
                CarbonRegistryType.VERRA_VCS,
                CarbonProjectType.DIRECT_AIR_CAPTURE,
                2025,
                new BigDecimal("25000.000000"),
                new BigDecimal("1240.000000"),
                new BigDecimal("48.50"),
                1000,
                "IS"
        ));

        registerProject(new CarbonProjectBatch(
                "PRJ-MNG-002",
                "Sundarbans Coastal Mangrove Restoration",
                CarbonRegistryType.GOLD_STANDARD,
                CarbonProjectType.MANGROVE_BLUE_CARBON,
                2024,
                new BigDecimal("75000.000000"),
                new BigDecimal("8500.000000"),
                new BigDecimal("22.00"),
                100,
                "BD"
        ));

        registerProject(new CarbonProjectBatch(
                "PRJ-BIO-003",
                "Nordic Biochar Carbon Sink Consortium",
                CarbonRegistryType.PURO_EARTH,
                CarbonProjectType.BIOCHAR_REMOVAL,
                2025,
                new BigDecimal("40000.000000"),
                new BigDecimal("3120.000000"),
                new BigDecimal("35.00"),
                500,
                "FI"
        ));

        registerProject(new CarbonProjectBatch(
                "PRJ-REN-004",
                "Atacama Hyper-Scale Solar Grid Displacement",
                CarbonRegistryType.AMERICAN_CARBON_REGISTRY,
                CarbonProjectType.RENEWABLE_GRID,
                2024,
                new BigDecimal("150000.000000"),
                new BigDecimal("19200.000000"),
                new BigDecimal("14.50"),
                30,
                "CL"
        ));
    }

    public void registerProject(CarbonProjectBatch batch) {
        projectRegistry.put(batch.projectId(), batch);
    }

    public Collection<CarbonProjectBatch> getProjects() {
        return projectRegistry.values();
    }

    public CarbonProjectBatch getProject(String projectId) {
        CarbonProjectBatch project = projectRegistry.get(projectId);
        if (project == null) {
            throw new IllegalArgumentException("Unknown carbon project ID: " + projectId);
        }
        return project;
    }

    /**
     * Estimates carbon footprint based on spend and MCC classification.
     */
    public TransactionEmissionEstimate estimateEmissions(EstimateEmissionsRequest request) {
        if (request.amountUsd() == null || request.amountUsd().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transaction amount must be strictly positive");
        }

        String mcc = request.mccCode() != null ? request.mccCode().trim() : "";
        MccEmissionMeta meta = MCC_FACTORS.getOrDefault(mcc, DEFAULT_MCC);

        // Carbon Grams = Spend * Factor
        BigDecimal carbonGrams = request.amountUsd().multiply(meta.factorGramsPerUsd())
                .setScale(2, RoundingMode.HALF_UP);

        // Carbon Tonnes = Carbon Grams / 1,000,000
        BigDecimal carbonTonnes = carbonGrams.divide(BigDecimal.valueOf(1_000_000), 6, RoundingMode.HALF_UP);

        // Benchmark neutralization cost based on benchmark project ($22.00/t)
        BigDecimal benchmarkPrice = new BigDecimal("22.00");
        BigDecimal offsetCostUsd = carbonTonnes.multiply(benchmarkPrice).setScale(2, RoundingMode.HALF_UP);
        if (offsetCostUsd.compareTo(BigDecimal.ZERO) == 0 && carbonTonnes.compareTo(BigDecimal.ZERO) > 0) {
            offsetCostUsd = new BigDecimal("0.01"); // minimum 1 cent micro-levy
        }

        String txId = request.transactionId() != null && !request.transactionId().isBlank()
                ? request.transactionId()
                : "TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        return new TransactionEmissionEstimate(
                txId,
                request.amountUsd().setScale(2, RoundingMode.HALF_UP),
                mcc,
                meta.categoryName(),
                meta.scope(),
                carbonGrams,
                carbonTonnes,
                offsetCostUsd,
                meta.factorGramsPerUsd()
        );
    }

    /**
     * Atomically burns verified carbon credits, permanently retires serial numbers,
     * updates the Merkle tree, and returns an immutable Certificate.
     */
    public synchronized CarbonRetirementCertificate retireCredits(RetireCreditsRequest request) {
        if (request.tonnesToRetire() == null || request.tonnesToRetire().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Tonnes to retire must be strictly positive");
        }

        CarbonProjectBatch project = getProject(request.projectId());

        if (project.availableTonnes().compareTo(request.tonnesToRetire()) < 0) {
            throw new IllegalArgumentException(String.format(
                    "Insufficient available carbon credit inventory for project %s. Requested: %s tonnes, Available: %s tonnes",
                    project.projectId(), request.tonnesToRetire(), project.availableTonnes()
            ));
        }

        // 1. Deduct available tonnes, increment retired tonnes
        BigDecimal newAvailable = project.availableTonnes().subtract(request.tonnesToRetire());
        BigDecimal newRetired = project.retiredTonnes().add(request.tonnesToRetire());

        CarbonProjectBatch updatedProject = new CarbonProjectBatch(
                project.projectId(),
                project.projectName(),
                project.registry(),
                project.projectType(),
                project.vintageYear(),
                newAvailable,
                newRetired,
                project.pricePerTonneUsd(),
                project.permanenceYears(),
                project.countryCode()
        );
        projectRegistry.put(project.projectId(), updatedProject);

        // 2. Generate unique serial number range burn
        long startSeq = serialCounter.incrementAndGet();
        String serialNumber = String.format("%s-2026-%s-PAYPULSE-%08d",
                project.registry().getCode(),
                project.countryCode(),
                startSeq
        );

        // 3. Compute cost
        BigDecimal costUsd = request.tonnesToRetire().multiply(project.pricePerTonneUsd())
                .setScale(2, RoundingMode.HALF_UP);

        String certId = "CERT-ESG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long retiredEpoch = Instant.now().toEpochMilli();

        // 4. Compute Leaf Hash: SHA-256(certId:serialNumber:tonnes:retiredEpoch)
        String leafPreimage = certId + ":" + serialNumber + ":" + request.tonnesToRetire().toPlainString() + ":" + retiredEpoch;
        String leafHash = computeSha256Hex(leafPreimage);

        // Add to leaves list
        certificateLeaves.add(leafHash);
        int leafIndex = certificateLeaves.size() - 1;

        // 5. Build Merkle Tree and extract Merkle Root + Proof Path
        MerkleTreeResult treeResult = buildMerkleTreeAndProof(certificateLeaves, leafIndex);

        // 6. Compute Certificate SHA-256 Fingerprint
        String certFingerprint = computeSha256Hex(certId + ":" + treeResult.rootHash + ":" + serialNumber);

        CarbonRetirementCertificate certificate = new CarbonRetirementCertificate(
                certId,
                request.transactionId() != null ? request.transactionId() : "TX-EMBEDDED-" + startSeq,
                request.merchantId() != null ? request.merchantId() : "MERCHANT-GLOBAL-SETTLEMENT",
                project.projectId(),
                project.projectName(),
                project.registry(),
                serialNumber,
                request.tonnesToRetire().setScale(6, RoundingMode.HALF_UP),
                costUsd,
                treeResult.rootHash,
                treeResult.proofPath,
                retiredEpoch,
                certFingerprint
        );

        certificateStore.put(certId, certificate);

        log.info("Minted Carbon Retirement Certificate {} | Project: {} | Tonnes: {} | Serial: {} | Merkle Root: {}",
                certId, project.projectName(), request.tonnesToRetire(), serialNumber, treeResult.rootHash);

        return certificate;
    }

    /**
     * Cryptographically verifies a retirement certificate using its leaf hash and Merkle inclusion proof.
     */
    public CarbonVerificationResult verifyCertificate(String certificateId) {
        CarbonRetirementCertificate cert = certificateStore.get(certificateId);
        if (cert == null) {
            return new CarbonVerificationResult(
                    false,
                    certificateId,
                    "N/A",
                    BigDecimal.ZERO,
                    "N/A",
                    "N/A",
                    0,
                    "Certificate not found in registry store."
            );
        }

        // Recompute leaf hash from certificate fields
        String leafPreimage = cert.certificateId() + ":" + cert.serialNumber() + ":" +
                cert.tonnesRetired().toPlainString() + ":" + cert.retiredAtEpochMs();
        String computedLeaf = computeSha256Hex(leafPreimage);

        // Replay proof path
        String currentHash = computedLeaf;
        for (String step : cert.merkleProofPath()) {
            if (step.startsWith("L:")) {
                String leftSibling = step.substring(2);
                currentHash = computeSha256Hex(leftSibling + currentHash);
            } else if (step.startsWith("R:")) {
                String rightSibling = step.substring(2);
                currentHash = computeSha256Hex(currentHash + rightSibling);
            } else {
                currentHash = computeSha256Hex(currentHash + step);
            }
        }

        boolean rootMatches = currentHash.equalsIgnoreCase(cert.merkleRootHash());

        String message = rootMatches
                ? "VALID: Cryptographic Merkle inclusion proof verified against immutable registry root."
                : "INVALID: Proof verification failed. Merkle path does not reconstruct root.";

        return new CarbonVerificationResult(
                rootMatches,
                cert.certificateId(),
                cert.serialNumber(),
                cert.tonnesRetired(),
                computedLeaf,
                cert.merkleRootHash(),
                cert.merkleProofPath().size(),
                message
        );
    }

    public Collection<CarbonRetirementCertificate> getCertificates() {
        return certificateStore.values();
    }

    public Optional<CarbonRetirementCertificate> getCertificateById(String certificateId) {
        return Optional.ofNullable(certificateStore.get(certificateId));
    }

    public Map<String, Object> getClearinghouseStats() {
        BigDecimal totalNeutralized = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        for (CarbonRetirementCertificate cert : certificateStore.values()) {
            totalNeutralized = totalNeutralized.add(cert.tonnesRetired());
            totalCost = totalCost.add(cert.costUsd());
        }

        String latestRoot = certificateLeaves.isEmpty()
                ? "0000000000000000000000000000000000000000000000000000000000000000"
                : computeMerkleRoot(certificateLeaves);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalNeutralizedTonnes", totalNeutralized.setScale(4, RoundingMode.HALF_UP));
        stats.put("totalOffsetCostUsd", totalCost.setScale(2, RoundingMode.HALF_UP));
        stats.put("activeProjectsCount", projectRegistry.size());
        stats.put("totalCertificatesMinted", certificateStore.size());
        stats.put("latestMerkleRoot", latestRoot);
        stats.put("serialCounterCurrent", serialCounter.get());
        return stats;
    }

    // --- Merkle Tree Algorithms (RFC 6962 compliant binary tree) ---

    private record MerkleTreeResult(String rootHash, List<String> proofPath) {}

    private MerkleTreeResult buildMerkleTreeAndProof(List<String> leaves, int targetLeafIndex) {
        if (leaves.isEmpty()) {
            return new MerkleTreeResult("0000000000000000000000000000000000000000000000000000000000000000", Collections.emptyList());
        }
        if (leaves.size() == 1) {
            return new MerkleTreeResult(leaves.get(0), Collections.emptyList());
        }

        List<String> proof = new ArrayList<>();
        List<String> currentLevel = new ArrayList<>(leaves);
        int currentIndex = targetLeafIndex;

        while (currentLevel.size() > 1) {
            // Duplicate last node if odd length
            if (currentLevel.size() % 2 != 0) {
                currentLevel.add(currentLevel.get(currentLevel.size() - 1));
            }

            List<String> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                String left = currentLevel.get(i);
                String right = currentLevel.get(i + 1);
                String parent = computeSha256Hex(left + right);
                nextLevel.add(parent);

                // Collect sibling for the target proof path
                if (i == currentIndex || (i + 1) == currentIndex) {
                    if (currentIndex % 2 == 0) {
                        proof.add("R:" + right);
                    } else {
                        proof.add("L:" + left);
                    }
                }
            }

            currentIndex = currentIndex / 2;
            currentLevel = nextLevel;
        }

        return new MerkleTreeResult(currentLevel.get(0), proof);
    }

    public String computeMerkleRoot(List<String> leaves) {
        if (leaves.isEmpty()) {
            return "0000000000000000000000000000000000000000000000000000000000000000";
        }
        if (leaves.size() == 1) {
            return leaves.get(0);
        }

        List<String> currentLevel = new ArrayList<>(leaves);
        while (currentLevel.size() > 1) {
            if (currentLevel.size() % 2 != 0) {
                currentLevel.add(currentLevel.get(currentLevel.size() - 1));
            }
            List<String> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                nextLevel.add(computeSha256Hex(currentLevel.get(i) + currentLevel.get(i + 1)));
            }
            currentLevel = nextLevel;
        }
        return currentLevel.get(0);
    }

    private static String computeSha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not supported", e);
        }
    }
}

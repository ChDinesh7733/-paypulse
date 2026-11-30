package com.paypulse.payment.cls;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for the Continuous Linked Settlement (CLS) & PVP Engine.
 */
@RestController
@RequestMapping("/api/v1/cls")
@CrossOrigin(origins = "*")
public class ContinuousLinkedSettlementController {

    private final ContinuousLinkedSettlementService clsService;

    public ContinuousLinkedSettlementController(ContinuousLinkedSettlementService clsService) {
        this.clsService = clsService;
    }

    @GetMapping("/trades")
    public ResponseEntity<Collection<ClsTradeInstruction>> getTrades() {
        return ResponseEntity.ok(clsService.getTrades());
    }

    @PostMapping("/instructions")
    public ResponseEntity<ClsTradeInstruction> submitInstruction(@RequestBody SubmitClsInstructionRequest request) {
        return ResponseEntity.ok(clsService.submitInstruction(request));
    }

    @PostMapping("/match")
    public ResponseEntity<Map<String, Object>> matchInstructions() {
        int count = clsService.matchTradeInstructions();
        return ResponseEntity.ok(Map.of(
                "matchedInstructionsCount", count,
                "status", "MATCHING_CYCLE_COMPLETED"
        ));
    }

    @PostMapping("/compress")
    public ResponseEntity<TradeCompressionResult> compressTrades() {
        return ResponseEntity.ok(clsService.compressTrades());
    }

    @PostMapping("/settle-pvp")
    public ResponseEntity<PvpSettlementBatchResult> settlePvpBatch() {
        return ResponseEntity.ok(clsService.settlePvpBatch());
    }

    @PostMapping("/simulate-herstatt-failure")
    public ResponseEntity<HerstattSimulationReport> simulateHerstattFailure() {
        return ResponseEntity.ok(clsService.simulateHerstattFailure());
    }

    @GetMapping("/net-positions")
    public ResponseEntity<List<ClsNetObligation>> getNetPositions() {
        return ResponseEntity.ok(clsService.calculateNetObligations());
    }

    @GetMapping("/members")
    public ResponseEntity<Collection<ClsSettlementMember>> getMembers() {
        return ResponseEntity.ok(clsService.getMembers());
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(clsService.getClearinghouseStats());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        clsService.reset();
        return ResponseEntity.ok(Map.of("message", "CLS Clearinghouse state reset to initial baseline successfully"));
    }
}

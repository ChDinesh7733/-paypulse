package com.paypulse.payment.microstructure;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API for HFT Market Microstructure & Order Flow Toxicity Engine.
 */
@RestController
@RequestMapping("/api/v1/microstructure")
@CrossOrigin(origins = "*")
public class MarketMicrostructureController {

    private final MarketMicrostructureService microstructureService;

    public MarketMicrostructureController(MarketMicrostructureService microstructureService) {
        this.microstructureService = microstructureService;
    }

    @GetMapping("/metrics/{symbol}")
    public ResponseEntity<MicrostructureMetrics> getMetrics(@PathVariable String symbol) {
        return ResponseEntity.ok(microstructureService.computeMetrics(symbol));
    }

    @GetMapping("/buckets/{symbol}")
    public ResponseEntity<List<VolumeBucketRecord>> getBuckets(@PathVariable String symbol) {
        return ResponseEntity.ok(microstructureService.getVolumeBuckets(symbol));
    }

    @GetMapping("/alerts")
    public ResponseEntity<List<PredatoryAlertRecord>> getAlerts() {
        return ResponseEntity.ok(microstructureService.getAlerts());
    }

    public record IngestTickPayload(
            String symbol,
            double price,
            double volume,
            String side
    ) {}

    @PostMapping("/tick")
    public ResponseEntity<MicrostructureMetrics> ingestTick(@RequestBody IngestTickPayload payload) {
        return ResponseEntity.ok(microstructureService.processTradeTick(
                payload.symbol(),
                payload.price(),
                payload.volume(),
                payload.side()
        ));
    }

    public record SimulatePredatoryPayload(
            String symbol,
            PredatoryHftPatternType patternType,
            String culpritDeskId
    ) {}

    @PostMapping("/simulate-predatory")
    public ResponseEntity<PredatoryAlertRecord> simulatePredatory(@RequestBody SimulatePredatoryPayload payload) {
        return ResponseEntity.ok(microstructureService.simulatePredatoryAttack(
                payload.symbol(),
                payload.patternType(),
                payload.culpritDeskId()
        ));
    }

    public record SimulateToxicSweepPayload(String symbol, String side) {}

    @PostMapping("/simulate-toxic-sweep")
    public ResponseEntity<MicrostructureMetrics> simulateToxicSweep(@RequestBody SimulateToxicSweepPayload payload) {
        return ResponseEntity.ok(microstructureService.simulateInformedToxicSweep(
                payload.symbol(),
                payload.side()
        ));
    }

    @GetMapping("/stats")
    public ResponseEntity<MicrostructureEngineStats> getStats() {
        return ResponseEntity.ok(microstructureService.getStats());
    }

    @PostMapping("/reset")
    public ResponseEntity<MicrostructureEngineStats> reset() {
        microstructureService.seedBaselineMarketState();
        return ResponseEntity.ok(microstructureService.getStats());
    }
}

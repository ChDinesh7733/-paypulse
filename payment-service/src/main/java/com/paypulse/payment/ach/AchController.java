package com.paypulse.payment.ach;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ach")
@CrossOrigin(origins = "*")
public class AchController {

    private final AchClearingService achService;

    public AchController(AchClearingService achService) {
        this.achService = achService;
    }

    @GetMapping("/entries")
    public ResponseEntity<List<AchEntryRecord>> getEntries() {
        return ResponseEntity.ok(achService.getAllEntries());
    }

    @GetMapping("/entries/{entryId}")
    public ResponseEntity<AchEntryRecord> getEntry(@PathVariable String entryId) {
        return achService.getEntryById(entryId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/originate")
    public ResponseEntity<AchEntryRecord> originateEntry(@RequestBody AchDirectDebitRequest request) {
        return ResponseEntity.ok(achService.originateEntry(request));
    }

    @PostMapping("/process-return")
    public ResponseEntity<AchEntryRecord> processReturn(@RequestBody AchReturnNotification notification) {
        return ResponseEntity.ok(achService.processReturn(notification));
    }

    @GetMapping("/files")
    public ResponseEntity<List<AchFileRecord>> getFiles() {
        return ResponseEntity.ok(achService.getAllGeneratedFiles());
    }

    @GetMapping("/files/latest")
    public ResponseEntity<AchFileRecord> getLatestFile() {
        List<AchFileRecord> files = achService.getAllGeneratedFiles();
        if (files.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(files.get(0));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetAch() {
        achService.seedInitialAchBatches();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "ACH Clearinghouse directory reset to baseline"));
    }
}

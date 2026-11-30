package com.paypulse.payment.hsm;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/hsm")
@CrossOrigin(origins = "*")
public class HsmController {

    private final HardwareSecurityModuleService hsmService;

    public HsmController(HardwareSecurityModuleService hsmService) {
        this.hsmService = hsmService;
    }

    @GetMapping("/keys")
    public ResponseEntity<List<HsmKeyRecord>> getKeys() {
        return ResponseEntity.ok(hsmService.getKeyInventory());
    }

    @PostMapping("/encode-pin")
    public ResponseEntity<Map<String, String>> encodePinBlock(@RequestBody Map<String, String> payload) {
        String pin = payload.get("pin");
        String pan = payload.get("pan");
        String zpkId = payload.getOrDefault("zpkId", "ZPK_ACQUIRER_01");

        String encryptedBlock = hsmService.encodeAndEncryptIso0PinBlock(pin, pan, zpkId);
        return ResponseEntity.ok(Map.of(
            "zpkId", zpkId,
            "format", "ISO_FORMAT_0_ANSI_X9_8",
            "encryptedPinBlockHex", encryptedBlock
        ));
    }

    @PostMapping("/translate")
    public ResponseEntity<PinBlockTranslationResult> translatePinBlock(@RequestBody PinBlockTranslationRequest request) {
        PinBlockTranslationResult result = hsmService.translatePinBlock(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/dukpt/derive")
    public ResponseEntity<DukptDerivationResult> deriveDukpt(@RequestBody Map<String, String> payload) {
        String bdkId = payload.getOrDefault("bdkId", "BDK_POS_FLEET_01");
        String pin = payload.getOrDefault("pin", "1234");
        String pan = payload.getOrDefault("pan", "4000123456789010");

        DukptDerivationResult result = hsmService.advanceDukptDerivation(bdkId, pin, pan);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/history")
    public ResponseEntity<List<PinBlockTranslationResult>> getHistory() {
        return ResponseEntity.ok(hsmService.getAuditLog());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetKeys() {
        hsmService.seedInitialKeys();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "HSM key store reset to factory baseline"));
    }
}

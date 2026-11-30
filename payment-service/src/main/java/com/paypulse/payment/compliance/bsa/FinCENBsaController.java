package com.paypulse.payment.compliance.bsa;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for FinCEN BSA Electronic Regulatory Filing Gateway.
 */
@RestController
@RequestMapping("/api/v1/compliance/bsa")
@CrossOrigin(origins = "*")
public class FinCENBsaController {

    private final FinCENBsaService finCENBsaService;

    public FinCENBsaController(FinCENBsaService finCENBsaService) {
        this.finCENBsaService = finCENBsaService;
    }

    @GetMapping("/reports")
    public ResponseEntity<List<BsaReport>> getAllReports() {
        return ResponseEntity.ok(finCENBsaService.getAllReports());
    }

    @GetMapping("/reports/{reportId}")
    public ResponseEntity<BsaReport> getReportById(@PathVariable String reportId) {
        return finCENBsaService.getReportById(reportId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(value = "/reports/{reportId}/xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> getReportXml(@PathVariable String reportId) {
        return finCENBsaService.getReportById(reportId)
                .map(report -> ResponseEntity.ok(report.getXmlPayload() != null 
                        ? report.getXmlPayload() : finCENBsaService.packageXml(reportId)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/reports/{reportId}/transmit")
    public ResponseEntity<Map<String, Object>> transmitToFinCen(@PathVariable String reportId) {
        return ResponseEntity.ok(finCENBsaService.transmitToFinCen(reportId));
    }

    public record SimulateDetectionRequest(
            String legalName,
            String formType,
            double amount1,
            double amount2
    ) {}

    @PostMapping("/simulate-detection")
    public ResponseEntity<BsaReport> simulateDetection(
            @RequestBody(required = false) SimulateDetectionRequest request) {
        String legalName = request != null ? request.legalName() : "Apex Global Capital Partners";
        String formType = request != null ? request.formType() : "SAR";
        double a1 = request != null ? request.amount1() : 0.0;
        double a2 = request != null ? request.amount2() : 0.0;

        BsaReport report = finCENBsaService.simulateDetection(legalName, formType, a1, a2);
        return ResponseEntity.ok(report);
    }
}

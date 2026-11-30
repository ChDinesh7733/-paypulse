package com.paypulse.research.trust.controller;

import com.paypulse.research.trust.model.dto.TrustAuditReportDto;
import com.paypulse.research.trust.model.dto.TrustPropertyDto;
import com.paypulse.research.trust.model.enums.RiskBearer;
import com.paypulse.research.trust.model.enums.TrustCategory;
import com.paypulse.research.trust.model.enums.VerificationType;
import com.paypulse.research.trust.service.TrustRegistryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/research/trust")
@RequiredArgsConstructor
@Tag(name = "Residual Trust Registry", description = "Query, register, and audit residual institutional trust assumptions and cryptographic properties")
public class TrustRegistryController {

    private final TrustRegistryService registryService;

    @GetMapping("/properties")
    @Operation(summary = "List all registered trust properties", description = "Filter by verification type (PROVEN / TRUSTED), risk bearer, or category")
    public ResponseEntity<List<TrustPropertyDto>> getProperties(
            @RequestParam(required = false) VerificationType verificationType,
            @RequestParam(required = false) RiskBearer riskBearer,
            @RequestParam(required = false) TrustCategory category
    ) {
        return ResponseEntity.ok(registryService.getProperties(verificationType, riskBearer, category));
    }

    @GetMapping("/properties/{propertyId}")
    @Operation(summary = "Get trust property details by ID")
    public ResponseEntity<TrustPropertyDto> getPropertyById(@PathVariable String propertyId) {
        return ResponseEntity.ok(registryService.getPropertyById(propertyId));
    }

    @PostMapping("/properties")
    @Operation(summary = "Register or update a trust property / assumption")
    public ResponseEntity<TrustPropertyDto> registerProperty(@Valid @RequestBody TrustPropertyDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(registryService.registerOrUpdateProperty(dto));
    }

    @GetMapping("/audit-report")
    @Operation(summary = "Generate quantitative Residual Trust Audit Report", description = "Calculates total trusted dollar exposure, proof coverage %, and overdue reviews")
    public ResponseEntity<TrustAuditReportDto> getAuditReport() {
        return ResponseEntity.ok(registryService.generateAuditReport());
    }
}

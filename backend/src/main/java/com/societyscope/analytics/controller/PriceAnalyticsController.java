package com.societyscope.analytics.controller;

import com.societyscope.analytics.dto.CreatePriceRecordRequest;
import com.societyscope.analytics.dto.PriceAnalyticsSummaryDto;
import com.societyscope.analytics.dto.PriceRecordDto;
import com.societyscope.analytics.entity.TransactionType;
import com.societyscope.analytics.service.PriceAnalyticsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/analytics")
public class PriceAnalyticsController {

    private final PriceAnalyticsService priceAnalyticsService;

    public PriceAnalyticsController(PriceAnalyticsService priceAnalyticsService) {
        this.priceAnalyticsService = priceAnalyticsService;
    }

    @PostMapping("/price-records")
    @PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
    public ResponseEntity<PriceRecordDto> createPriceRecord(
            @Valid @RequestBody CreatePriceRecordRequest request
    ) {
        PriceRecordDto created = priceAnalyticsService.createPriceRecord(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/localities/{localityCode}/summary")
    public ResponseEntity<PriceAnalyticsSummaryDto> getLocalitySummary(
            @PathVariable String localityCode,
            @RequestParam(defaultValue = "RENT") TransactionType transactionType,
            @RequestParam(required = false) Short bhk
    ) {
        return ResponseEntity.ok(
                priceAnalyticsService.getLocalitySummary(localityCode, transactionType, bhk)
        );
    }

    @GetMapping("/societies/{societyId}/summary")
    public ResponseEntity<PriceAnalyticsSummaryDto> getSocietySummary(
            @PathVariable Long societyId,
            @RequestParam(defaultValue = "RENT") TransactionType transactionType,
            @RequestParam(required = false) Short bhk
    ) {
        return ResponseEntity.ok(
                priceAnalyticsService.getSocietySummary(societyId, transactionType, bhk)
        );
    }
}

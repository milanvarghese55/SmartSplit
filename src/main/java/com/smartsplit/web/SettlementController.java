package com.smartsplit.web;

import com.smartsplit.dto.settlement.CreateSettlementRequest;
import com.smartsplit.dto.settlement.SettlementPlanResponse;
import com.smartsplit.dto.settlement.SettlementResponse;
import com.smartsplit.service.SettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/groups/{groupId}/settlements")
@Tag(name = "Settlements")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @GetMapping("/plan")
    @Operation(summary = "Compute a simplified settlement plan that minimizes transfers")
    public SettlementPlanResponse plan(@PathVariable Long groupId) {
        return settlementService.plan(groupId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Record a settlement transfer between two members")
    public SettlementResponse record(
            @PathVariable Long groupId,
            @Valid @RequestBody CreateSettlementRequest request
    ) {
        return settlementService.record(groupId, request);
    }

    @GetMapping
    @Operation(summary = "List recorded settlements")
    public List<SettlementResponse> list(@PathVariable Long groupId) {
        return settlementService.list(groupId);
    }
}

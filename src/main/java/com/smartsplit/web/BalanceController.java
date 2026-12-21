package com.smartsplit.web;

import com.smartsplit.dto.balance.GroupBalancesResponse;
import com.smartsplit.service.BalanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups/{groupId}/balances")
@Tag(name = "Balances")
public class BalanceController {

    private final BalanceService balanceService;

    public BalanceController(BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @GetMapping
    @Operation(summary = "Return each member's net balance in integer cents")
    public GroupBalancesResponse balances(@PathVariable Long groupId) {
        return balanceService.getBalances(groupId);
    }
}

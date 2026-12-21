package com.smartsplit.dto.balance;

import java.util.List;

public record GroupBalancesResponse(
        Long groupId,
        String currency,
        long totalNetCents,
        List<MemberBalanceResponse> balances
) {
}

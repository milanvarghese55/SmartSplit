package com.smartsplit.dto.balance;

public record MemberBalanceResponse(
        Long userId,
        String displayName,
        long paidCents,
        long owedCents,
        long settlementsPaidCents,
        long settlementsReceivedCents,
        long netBalanceCents
) {
}

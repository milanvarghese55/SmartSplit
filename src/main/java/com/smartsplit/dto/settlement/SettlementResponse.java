package com.smartsplit.dto.settlement;

import java.time.Instant;

public record SettlementResponse(
        Long id,
        Long groupId,
        Long fromUserId,
        String fromDisplayName,
        Long toUserId,
        String toDisplayName,
        long amountCents,
        String note,
        Instant settledAt
) {
}

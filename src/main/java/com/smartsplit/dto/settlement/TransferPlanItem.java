package com.smartsplit.dto.settlement;

public record TransferPlanItem(
        Long fromUserId,
        String fromDisplayName,
        Long toUserId,
        String toDisplayName,
        long amountCents
) {
}

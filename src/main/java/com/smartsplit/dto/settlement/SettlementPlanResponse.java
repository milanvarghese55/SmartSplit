package com.smartsplit.dto.settlement;

import java.util.List;

public record SettlementPlanResponse(
        Long groupId,
        String currency,
        int transferCount,
        List<TransferPlanItem> transfers
) {
}

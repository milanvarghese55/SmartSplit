package com.smartsplit.dto.expense;

import java.math.BigDecimal;

public record SplitResponse(
        Long userId,
        String displayName,
        long amountCents,
        BigDecimal percentage
) {
}

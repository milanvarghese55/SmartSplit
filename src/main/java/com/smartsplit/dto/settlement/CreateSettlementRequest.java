package com.smartsplit.dto.settlement;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSettlementRequest(
        @NotNull Long fromUserId,
        @NotNull Long toUserId,
        @NotNull @Min(1) Long amountCents,
        @Size(max = 255) String note
) {
}

package com.smartsplit.dto.expense;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SplitInput(
        @NotNull Long userId,
        @Min(0) Long amountCents,
        @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal percentage
) {
}

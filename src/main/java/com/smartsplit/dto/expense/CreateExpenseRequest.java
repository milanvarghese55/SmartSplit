package com.smartsplit.dto.expense;

import com.smartsplit.domain.SplitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateExpenseRequest(
        @NotBlank @Size(max = 255) String description,
        @NotNull @Min(1) Long amountCents,
        @NotNull Long paidByUserId,
        @NotNull SplitType splitType,
        LocalDate expenseDate,
        List<Long> participantUserIds,
        List<@Valid SplitInput> splits
) {
}

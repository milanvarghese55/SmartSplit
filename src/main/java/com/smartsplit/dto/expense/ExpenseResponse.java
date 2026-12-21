package com.smartsplit.dto.expense;

import com.smartsplit.domain.SplitType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ExpenseResponse(
        Long id,
        Long groupId,
        Long paidByUserId,
        String paidByDisplayName,
        String description,
        long amountCents,
        SplitType splitType,
        LocalDate expenseDate,
        Instant createdAt,
        List<SplitResponse> splits
) {
}

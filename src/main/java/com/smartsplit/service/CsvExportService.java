package com.smartsplit.service;

import com.smartsplit.domain.Expense;
import com.smartsplit.domain.ExpenseSplit;
import com.smartsplit.domain.User;
import com.smartsplit.repo.ExpenseRepository;
import com.smartsplit.repo.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CsvExportService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final ExpenseService expenseService;
    private final CsvWriter csvWriter;

    public CsvExportService(
            ExpenseRepository expenseRepository,
            UserRepository userRepository,
            ExpenseService expenseService,
            CsvWriter csvWriter
    ) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.expenseService = expenseService;
        this.csvWriter = csvWriter;
    }

    @Transactional(readOnly = true)
    public String exportGroupExpenses(Long groupId) {
        expenseService.requireGroupForExport(groupId);
        List<Expense> expenses = expenseRepository.findByGroupIdWithSplits(groupId);

        Set<Long> userIds = new HashSet<>();
        for (Expense expense : expenses) {
            userIds.add(expense.getPaidBy());
            expense.getSplits().forEach(split -> userIds.add(split.getUserId()));
        }
        Map<Long, User> users = userIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<String> headers = List.of(
                "expense_id",
                "expense_date",
                "description",
                "paid_by_user_id",
                "paid_by_name",
                "amount_cents",
                "split_type",
                "splits",
                "created_at"
        );

        List<List<String>> rows = new ArrayList<>();
        for (Expense expense : expenses) {
            User payer = users.get(expense.getPaidBy());
            rows.add(List.of(
                    String.valueOf(expense.getId()),
                    expense.getExpenseDate().toString(),
                    expense.getDescription(),
                    String.valueOf(expense.getPaidBy()),
                    payer == null ? "" : payer.getDisplayName(),
                    String.valueOf(expense.getAmountCents()),
                    expense.getSplitType().name(),
                    formatSplits(expense.getSplits(), users),
                    expense.getCreatedAt().toString()
            ));
        }
        return csvWriter.write(headers, rows);
    }

    private String formatSplits(List<ExpenseSplit> splits, Map<Long, User> users) {
        return splits.stream()
                .sorted((a, b) -> Long.compare(a.getUserId(), b.getUserId()))
                .map(split -> {
                    User user = users.get(split.getUserId());
                    String name = user == null ? String.valueOf(split.getUserId()) : user.getDisplayName();
                    return name + ":" + split.getAmountCents();
                })
                .collect(Collectors.joining("|"));
    }
}

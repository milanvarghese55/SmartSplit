package com.smartsplit.service;

import com.smartsplit.domain.Expense;
import com.smartsplit.domain.ExpenseGroup;
import com.smartsplit.domain.ExpenseSplit;
import com.smartsplit.domain.GroupMember;
import com.smartsplit.domain.SplitType;
import com.smartsplit.domain.User;
import com.smartsplit.dto.expense.CreateExpenseRequest;
import com.smartsplit.dto.expense.ExpenseResponse;
import com.smartsplit.dto.expense.SplitInput;
import com.smartsplit.dto.expense.SplitResponse;
import com.smartsplit.exception.BadRequestException;
import com.smartsplit.exception.NotFoundException;
import com.smartsplit.repo.ExpenseRepository;
import com.smartsplit.repo.GroupMemberRepository;
import com.smartsplit.repo.UserRepository;
import com.smartsplit.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final GroupAccessService groupAccessService;
    private final CurrentUserService currentUserService;
    private final SplitCalculator splitCalculator;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            GroupMemberRepository memberRepository,
            UserRepository userRepository,
            GroupAccessService groupAccessService,
            CurrentUserService currentUserService,
            SplitCalculator splitCalculator
    ) {
        this.expenseRepository = expenseRepository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.groupAccessService = groupAccessService;
        this.currentUserService = currentUserService;
        this.splitCalculator = splitCalculator;
    }

    @Transactional
    public ExpenseResponse create(Long groupId, CreateExpenseRequest request) {
        Long actorId = currentUserService.requireUserId();
        groupAccessService.requireMember(groupId, actorId);
        groupAccessService.requireMemberUser(groupId, request.paidByUserId(), "Payer");

        Set<Long> memberIds = memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId).stream()
                .map(GroupMember::getUserId)
                .collect(Collectors.toSet());

        List<SplitShare> shares = computeShares(request, memberIds);
        for (SplitShare share : shares) {
            if (!memberIds.contains(share.userId())) {
                throw new BadRequestException("Split participant " + share.userId() + " is not a group member");
            }
        }

        Expense expense = new Expense();
        expense.setGroupId(groupId);
        expense.setPaidBy(request.paidByUserId());
        expense.setDescription(request.description().trim());
        expense.setAmountCents(request.amountCents());
        expense.setSplitType(request.splitType());
        expense.setExpenseDate(request.expenseDate() == null ? LocalDate.now() : request.expenseDate());
        expense.setCreatedAt(Instant.now());

        for (SplitShare share : shares) {
            ExpenseSplit split = new ExpenseSplit();
            split.setUserId(share.userId());
            split.setAmountCents(share.amountCents());
            split.setPercentageBps(share.percentageBps());
            expense.addSplit(split);
        }

        expenseRepository.save(expense);
        return toResponse(expense);
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> list(Long groupId) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        return expenseRepository.findByGroupIdWithSplits(groupId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ExpenseResponse get(Long groupId, Long expenseId) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        Expense expense = expenseRepository.findByIdAndGroupIdWithSplits(expenseId, groupId)
                .orElseThrow(() -> new NotFoundException("Expense " + expenseId + " was not found"));
        return toResponse(expense);
    }

    @Transactional
    public void delete(Long groupId, Long expenseId) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        Expense expense = expenseRepository.findByIdAndGroupIdWithSplits(expenseId, groupId)
                .orElseThrow(() -> new NotFoundException("Expense " + expenseId + " was not found"));
        expenseRepository.delete(expense);
    }

    List<SplitShare> computeShares(CreateExpenseRequest request, Set<Long> memberIds) {
        if (request.amountCents() == null || request.amountCents() <= 0) {
            throw new BadRequestException("amountCents must be greater than zero");
        }
        return switch (request.splitType()) {
            case EQUAL -> {
                List<Long> participants = request.participantUserIds();
                if (participants == null || participants.isEmpty()) {
                    participants = memberIds.stream().sorted().toList();
                }
                yield splitCalculator.equal(request.amountCents(), participants);
            }
            case EXACT -> {
                Map<Long, Long> amounts = new HashMap<>();
                for (SplitInput input : requireSplits(request)) {
                    if (input.amountCents() == null) {
                        throw new BadRequestException("EXACT splits require amountCents for every participant");
                    }
                    amounts.put(input.userId(), input.amountCents());
                }
                yield splitCalculator.exact(request.amountCents(), amounts);
            }
            case PERCENTAGE -> {
                Map<Long, BigDecimal> percentages = new HashMap<>();
                for (SplitInput input : requireSplits(request)) {
                    if (input.percentage() == null) {
                        throw new BadRequestException("PERCENTAGE splits require percentage for every participant");
                    }
                    percentages.put(input.userId(), input.percentage());
                }
                yield splitCalculator.percentage(request.amountCents(), percentages);
            }
        };
    }

    private List<SplitInput> requireSplits(CreateExpenseRequest request) {
        if (request.splits() == null || request.splits().isEmpty()) {
            throw new BadRequestException(request.splitType() + " splits require a splits array");
        }
        Set<Long> seen = new HashSet<>();
        for (SplitInput input : request.splits()) {
            if (input.userId() == null) {
                throw new BadRequestException("Split userId is required");
            }
            if (!seen.add(input.userId())) {
                throw new BadRequestException("Duplicate split userId " + input.userId());
            }
        }
        return request.splits();
    }

    public ExpenseResponse toResponse(Expense expense) {
        Set<Long> userIds = new HashSet<>();
        userIds.add(expense.getPaidBy());
        expense.getSplits().forEach(split -> userIds.add(split.getUserId()));
        Map<Long, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        User payer = users.get(expense.getPaidBy());
        List<SplitResponse> splits = new ArrayList<>();
        expense.getSplits().stream()
                .sorted((a, b) -> Long.compare(a.getUserId(), b.getUserId()))
                .forEach(split -> {
                    User user = users.get(split.getUserId());
                    BigDecimal percentage = split.getPercentageBps() == null
                            ? null
                            : BigDecimal.valueOf(split.getPercentageBps()).movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY);
                    splits.add(new SplitResponse(
                            split.getUserId(),
                            user == null ? null : user.getDisplayName(),
                            split.getAmountCents(),
                            percentage
                    ));
                });

        return new ExpenseResponse(
                expense.getId(),
                expense.getGroupId(),
                expense.getPaidBy(),
                payer == null ? null : payer.getDisplayName(),
                expense.getDescription(),
                expense.getAmountCents(),
                expense.getSplitType(),
                expense.getExpenseDate(),
                expense.getCreatedAt(),
                splits
        );
    }

    public ExpenseGroup requireGroupForExport(Long groupId) {
        return groupAccessService.requireMember(groupId, currentUserService.requireUserId());
    }
}

package com.smartsplit.service;

import com.smartsplit.domain.Expense;
import com.smartsplit.domain.ExpenseGroup;
import com.smartsplit.domain.ExpenseSplit;
import com.smartsplit.domain.GroupMember;
import com.smartsplit.domain.Settlement;
import com.smartsplit.domain.User;
import com.smartsplit.dto.balance.GroupBalancesResponse;
import com.smartsplit.dto.balance.MemberBalanceResponse;
import com.smartsplit.repo.ExpenseRepository;
import com.smartsplit.repo.ExpenseSplitRepository;
import com.smartsplit.repo.GroupMemberRepository;
import com.smartsplit.repo.SettlementRepository;
import com.smartsplit.repo.UserRepository;
import com.smartsplit.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BalanceService {

    private final GroupMemberRepository memberRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository splitRepository;
    private final SettlementRepository settlementRepository;
    private final UserRepository userRepository;
    private final GroupAccessService groupAccessService;
    private final CurrentUserService currentUserService;

    public BalanceService(
            GroupMemberRepository memberRepository,
            ExpenseRepository expenseRepository,
            ExpenseSplitRepository splitRepository,
            SettlementRepository settlementRepository,
            UserRepository userRepository,
            GroupAccessService groupAccessService,
            CurrentUserService currentUserService
    ) {
        this.memberRepository = memberRepository;
        this.expenseRepository = expenseRepository;
        this.splitRepository = splitRepository;
        this.settlementRepository = settlementRepository;
        this.userRepository = userRepository;
        this.groupAccessService = groupAccessService;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public GroupBalancesResponse getBalances(Long groupId) {
        ExpenseGroup group = groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        Map<Long, Long> nets = computeNetBalances(groupId);
        Map<Long, long[]> details = computeDetails(groupId);
        List<GroupMember> members = memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId);
        Map<Long, User> users = userRepository.findAllById(members.stream().map(GroupMember::getUserId).toList())
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        List<MemberBalanceResponse> balances = new ArrayList<>();
        long totalNet = 0L;
        for (GroupMember member : members) {
            long[] row = details.getOrDefault(member.getUserId(), new long[4]);
            long net = nets.getOrDefault(member.getUserId(), 0L);
            totalNet += net;
            User user = users.get(member.getUserId());
            balances.add(new MemberBalanceResponse(
                    member.getUserId(),
                    user.getDisplayName(),
                    row[0],
                    row[1],
                    row[2],
                    row[3],
                    net
            ));
        }
        return new GroupBalancesResponse(groupId, group.getCurrency(), totalNet, balances);
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> computeNetBalances(Long groupId) {
        List<GroupMember> members = memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId);
        Map<Long, Long> nets = new LinkedHashMap<>();
        for (GroupMember member : members) {
            nets.put(member.getUserId(), 0L);
        }

        for (Expense expense : expenseRepository.findByGroupId(groupId)) {
            nets.merge(expense.getPaidBy(), expense.getAmountCents(), Long::sum);
        }
        for (ExpenseSplit split : splitRepository.findByGroupId(groupId)) {
            nets.merge(split.getUserId(), -split.getAmountCents(), Long::sum);
        }
        for (Settlement settlement : settlementRepository.findByGroupIdOrderBySettledAtDesc(groupId)) {
            nets.merge(settlement.getFromUserId(), settlement.getAmountCents(), Long::sum);
            nets.merge(settlement.getToUserId(), -settlement.getAmountCents(), Long::sum);
        }
        return nets;
    }

    private Map<Long, long[]> computeDetails(Long groupId) {
        Map<Long, long[]> details = new LinkedHashMap<>();
        for (GroupMember member : memberRepository.findByGroupIdOrderByJoinedAtAsc(groupId)) {
            details.put(member.getUserId(), new long[4]);
        }
        for (Expense expense : expenseRepository.findByGroupId(groupId)) {
            details.computeIfAbsent(expense.getPaidBy(), id -> new long[4])[0] += expense.getAmountCents();
        }
        for (ExpenseSplit split : splitRepository.findByGroupId(groupId)) {
            details.computeIfAbsent(split.getUserId(), id -> new long[4])[1] += split.getAmountCents();
        }
        for (Settlement settlement : settlementRepository.findByGroupIdOrderBySettledAtDesc(groupId)) {
            details.computeIfAbsent(settlement.getFromUserId(), id -> new long[4])[2] += settlement.getAmountCents();
            details.computeIfAbsent(settlement.getToUserId(), id -> new long[4])[3] += settlement.getAmountCents();
        }
        return details;
    }
}

package com.smartsplit.service;

import com.smartsplit.domain.ExpenseGroup;
import com.smartsplit.domain.Settlement;
import com.smartsplit.domain.User;
import com.smartsplit.dto.settlement.CreateSettlementRequest;
import com.smartsplit.dto.settlement.SettlementPlanResponse;
import com.smartsplit.dto.settlement.SettlementResponse;
import com.smartsplit.dto.settlement.TransferPlanItem;
import com.smartsplit.exception.BadRequestException;
import com.smartsplit.repo.SettlementRepository;
import com.smartsplit.repo.UserRepository;
import com.smartsplit.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final UserRepository userRepository;
    private final GroupAccessService groupAccessService;
    private final CurrentUserService currentUserService;
    private final BalanceService balanceService;
    private final DebtSimplifier debtSimplifier;

    public SettlementService(
            SettlementRepository settlementRepository,
            UserRepository userRepository,
            GroupAccessService groupAccessService,
            CurrentUserService currentUserService,
            BalanceService balanceService,
            DebtSimplifier debtSimplifier
    ) {
        this.settlementRepository = settlementRepository;
        this.userRepository = userRepository;
        this.groupAccessService = groupAccessService;
        this.currentUserService = currentUserService;
        this.balanceService = balanceService;
        this.debtSimplifier = debtSimplifier;
    }

    @Transactional(readOnly = true)
    public SettlementPlanResponse plan(Long groupId) {
        ExpenseGroup group = groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        Map<Long, Long> nets = balanceService.computeNetBalances(groupId);
        List<DebtSimplifier.Transfer> transfers = debtSimplifier.simplify(nets);
        Map<Long, User> users = loadUsers(transfers);
        List<TransferPlanItem> items = transfers.stream()
                .map(transfer -> new TransferPlanItem(
                        transfer.fromUserId(),
                        users.get(transfer.fromUserId()).getDisplayName(),
                        transfer.toUserId(),
                        users.get(transfer.toUserId()).getDisplayName(),
                        transfer.amountCents()
                ))
                .toList();
        return new SettlementPlanResponse(groupId, group.getCurrency(), items.size(), items);
    }

    @Transactional
    public SettlementResponse record(Long groupId, CreateSettlementRequest request) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        if (request.fromUserId().equals(request.toUserId())) {
            throw new BadRequestException("Settlement from and to users must be different");
        }
        groupAccessService.requireMemberUser(groupId, request.fromUserId(), "Payer");
        groupAccessService.requireMemberUser(groupId, request.toUserId(), "Recipient");

        Settlement settlement = new Settlement();
        settlement.setGroupId(groupId);
        settlement.setFromUserId(request.fromUserId());
        settlement.setToUserId(request.toUserId());
        settlement.setAmountCents(request.amountCents());
        settlement.setNote(request.note());
        settlement.setSettledAt(Instant.now());
        settlementRepository.save(settlement);
        return toResponse(settlement);
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> list(Long groupId) {
        groupAccessService.requireMember(groupId, currentUserService.requireUserId());
        return settlementRepository.findByGroupIdOrderBySettledAtDesc(groupId).stream()
                .map(this::toResponse)
                .toList();
    }

    private SettlementResponse toResponse(Settlement settlement) {
        Map<Long, User> users = userRepository.findAllById(List.of(settlement.getFromUserId(), settlement.getToUserId()))
                .stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return new SettlementResponse(
                settlement.getId(),
                settlement.getGroupId(),
                settlement.getFromUserId(),
                users.get(settlement.getFromUserId()).getDisplayName(),
                settlement.getToUserId(),
                users.get(settlement.getToUserId()).getDisplayName(),
                settlement.getAmountCents(),
                settlement.getNote(),
                settlement.getSettledAt()
        );
    }

    private Map<Long, User> loadUsers(List<DebtSimplifier.Transfer> transfers) {
        Set<Long> ids = new HashSet<>();
        for (DebtSimplifier.Transfer transfer : transfers) {
            ids.add(transfer.fromUserId());
            ids.add(transfer.toUserId());
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }
}

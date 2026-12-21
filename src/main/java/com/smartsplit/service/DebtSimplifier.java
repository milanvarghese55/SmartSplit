package com.smartsplit.service;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Greedy min-cash-flow settlement planner.
 *
 * <p>People with a negative net balance are debtors; people with a positive net
 * balance are creditors. The algorithm repeatedly matches the largest debtor
 * with the largest creditor and transfers the smaller of the two magnitudes.
 * The number of transfers is at most {@code n - 1} for a connected group of
 * {@code n} members with non-zero balances, and total debit always equals
 * total credit.
 */
@Component
public class DebtSimplifier {

    public record Transfer(Long fromUserId, Long toUserId, long amountCents) {
    }

    private record Node(Long userId, long amountCents) {
    }

    public List<Transfer> simplify(Map<Long, Long> netBalances) {
        if (netBalances == null || netBalances.isEmpty()) {
            return List.of();
        }

        long checksum = 0L;
        PriorityQueue<Node> debtors = new PriorityQueue<>(
                Comparator.comparingLong(Node::amountCents).thenComparing(Node::userId));
        PriorityQueue<Node> creditors = new PriorityQueue<>(
                Comparator.comparingLong(Node::amountCents).reversed().thenComparing(Node::userId));

        for (Map.Entry<Long, Long> entry : netBalances.entrySet()) {
            long net = entry.getValue() == null ? 0L : entry.getValue();
            checksum += net;
            if (net < 0) {
                debtors.add(new Node(entry.getKey(), net));
            } else if (net > 0) {
                creditors.add(new Node(entry.getKey(), net));
            }
        }

        if (checksum != 0L) {
            throw new IllegalArgumentException("Net balances must sum to zero, but summed to " + checksum);
        }

        List<Transfer> transfers = new ArrayList<>();
        while (!debtors.isEmpty() && !creditors.isEmpty()) {
            Node debtor = debtors.poll();
            Node creditor = creditors.poll();
            long pay = Math.min(-debtor.amountCents(), creditor.amountCents());
            if (pay > 0) {
                transfers.add(new Transfer(debtor.userId(), creditor.userId(), pay));
            }
            long debtorRemaining = debtor.amountCents() + pay;
            long creditorRemaining = creditor.amountCents() - pay;
            if (debtorRemaining < 0) {
                debtors.add(new Node(debtor.userId(), debtorRemaining));
            }
            if (creditorRemaining > 0) {
                creditors.add(new Node(creditor.userId(), creditorRemaining));
            }
        }

        if (!debtors.isEmpty() || !creditors.isEmpty()) {
            throw new IllegalStateException("Debt simplification left unmatched balances");
        }
        return List.copyOf(transfers);
    }
}

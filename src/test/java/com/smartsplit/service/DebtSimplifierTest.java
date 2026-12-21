package com.smartsplit.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DebtSimplifierTest {

    private DebtSimplifier simplifier;

    @BeforeEach
    void setUp() {
        simplifier = new DebtSimplifier();
    }

    @Test
    void cyclicDebtsCancelToZeroTransfers() {
        // A paid for B, B paid for C, C paid for A, each 10.00 — nets are all zero.
        Map<Long, Long> nets = Map.of(1L, 0L, 2L, 0L, 3L, 0L);
        List<DebtSimplifier.Transfer> transfers = simplifier.simplify(nets);
        assertTrue(transfers.isEmpty());
    }

    @Test
    void alreadySettledGroupProducesEmptyPlan() {
        assertTrue(simplifier.simplify(Map.of()).isEmpty());
        assertTrue(simplifier.simplify(Map.of(1L, 0L, 2L, 0L)).isEmpty());
    }

    @Test
    void twoPartyDebtProducesSingleTransfer() {
        List<DebtSimplifier.Transfer> transfers = simplifier.simplify(Map.of(1L, 500L, 2L, -500L));
        assertEquals(1, transfers.size());
        assertEquals(2L, transfers.get(0).fromUserId());
        assertEquals(1L, transfers.get(0).toUserId());
        assertEquals(500L, transfers.get(0).amountCents());
    }

    @Test
    void multiDebtorMultiCreditorGraphPreservesBalances() {
        Map<Long, Long> nets = new HashMap<>();
        nets.put(1L, 700L);   // creditor
        nets.put(2L, 300L);   // creditor
        nets.put(3L, -400L);  // debtor
        nets.put(4L, -600L);  // debtor

        List<DebtSimplifier.Transfer> transfers = simplifier.simplify(nets);
        assertTrue(transfers.size() <= 3);
        assertBalancesCleared(nets, transfers);
        assertEquals(
                transfers.stream().mapToLong(DebtSimplifier.Transfer::amountCents).sum(),
                1000L
        );
    }

    @Test
    void threePersonTripExampleNeedsTwoTransfers() {
        // Alice +5000, Bob -1000, Carol -4000
        Map<Long, Long> nets = Map.of(1L, 5000L, 2L, -1000L, 3L, -4000L);
        List<DebtSimplifier.Transfer> transfers = simplifier.simplify(nets);
        assertEquals(2, transfers.size());
        assertBalancesCleared(nets, transfers);
    }

    @Test
    void rejectsBalancesThatDoNotSumToZero() {
        assertThrows(IllegalArgumentException.class, () -> simplifier.simplify(Map.of(1L, 10L, 2L, -5L)));
    }

    private void assertBalancesCleared(Map<Long, Long> original, List<DebtSimplifier.Transfer> transfers) {
        Map<Long, Long> remaining = new HashMap<>(original);
        for (DebtSimplifier.Transfer transfer : transfers) {
            remaining.merge(transfer.fromUserId(), transfer.amountCents(), Long::sum);
            remaining.merge(transfer.toUserId(), -transfer.amountCents(), Long::sum);
        }
        remaining.values().forEach(value -> assertEquals(0L, value));
        long debit = transfers.stream().mapToLong(DebtSimplifier.Transfer::amountCents).sum();
        long credit = original.values().stream().filter(v -> v > 0).mapToLong(Long::longValue).sum();
        assertEquals(credit, debit);
    }
}

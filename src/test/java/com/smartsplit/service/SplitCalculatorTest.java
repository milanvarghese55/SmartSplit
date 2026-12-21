package com.smartsplit.service;

import com.smartsplit.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SplitCalculatorTest {

    private SplitCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new SplitCalculator();
    }

    @Test
    void equalSplitDistributesRemainderCentsDeterministically() {
        // €10.00 split three ways: 334 + 333 + 333
        List<SplitShare> shares = calculator.equal(1000, List.of(30L, 10L, 20L));

        assertEquals(3, shares.size());
        assertEquals(10L, shares.get(0).userId());
        assertEquals(334, shares.get(0).amountCents());
        assertEquals(20L, shares.get(1).userId());
        assertEquals(333, shares.get(1).amountCents());
        assertEquals(30L, shares.get(2).userId());
        assertEquals(333, shares.get(2).amountCents());
        assertEquals(1000, shares.stream().mapToLong(SplitShare::amountCents).sum());
    }

    @Test
    void equalSplitOfOneCentGivesTheCentToTheLowestUserId() {
        List<SplitShare> shares = calculator.equal(1, List.of(2L, 1L));
        assertEquals(1, shares.get(0).amountCents());
        assertEquals(0, shares.get(1).amountCents());
        assertEquals(1, shares.stream().mapToLong(SplitShare::amountCents).sum());
    }

    @Test
    void equalSplitRejectsZeroAndNegativeAmounts() {
        assertThrows(BadRequestException.class, () -> calculator.equal(0, List.of(1L, 2L)));
        assertThrows(BadRequestException.class, () -> calculator.equal(-5, List.of(1L, 2L)));
    }

    @Test
    void equalSplitRejectsEmptyParticipants() {
        assertThrows(BadRequestException.class, () -> calculator.equal(100, List.of()));
    }

    @Test
    void exactSplitAcceptsAmountsThatSumToTotal() {
        List<SplitShare> shares = calculator.exact(1000, Map.of(1L, 250L, 2L, 750L));
        assertEquals(1000, shares.stream().mapToLong(SplitShare::amountCents).sum());
        assertEquals(250, shares.stream().filter(s -> s.userId() == 1L).findFirst().orElseThrow().amountCents());
    }

    @Test
    void exactSplitRejectsInvalidSums() {
        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> calculator.exact(1000, Map.of(1L, 400L, 2L, 400L))
        );
        assertTrue(ex.getMessage().contains("sum"));
    }

    @Test
    void exactSplitRejectsNegativeShare() {
        assertThrows(BadRequestException.class, () -> calculator.exact(100, Map.of(1L, 150L, 2L, -50L)));
    }

    @Test
    void percentageSplitReconcilesCentsExactly() {
        List<SplitShare> shares = calculator.percentage(
                1000,
                Map.of(
                        1L, new BigDecimal("33.33"),
                        2L, new BigDecimal("33.33"),
                        3L, new BigDecimal("33.34")
                )
        );
        assertEquals(1000, shares.stream().mapToLong(SplitShare::amountCents).sum());
        assertEquals(3333, shares.stream().filter(s -> s.userId() == 1L).findFirst().orElseThrow().percentageBps());
        assertEquals(3334, shares.stream().filter(s -> s.userId() == 3L).findFirst().orElseThrow().percentageBps());
    }

    @Test
    void percentageSplitRejectsTotalsThatAreNotOneHundred() {
        assertThrows(
                BadRequestException.class,
                () -> calculator.percentage(1000, Map.of(1L, new BigDecimal("40.00"), 2L, new BigDecimal("40.00")))
        );
    }

    @Test
    void percentageSplitRejectsMoreThanTwoDecimalPlaces() {
        assertThrows(
                BadRequestException.class,
                () -> calculator.percentage(
                        1000,
                        Map.of(1L, new BigDecimal("33.333"), 2L, new BigDecimal("66.667"))
                )
        );
    }

    @Test
    void duplicateParticipantsAreRejected() {
        assertThrows(BadRequestException.class, () -> calculator.equal(100, List.of(1L, 1L)));
    }
}

package com.smartsplit.service;

import com.smartsplit.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Exact integer-cent split math. All methods guarantee that the returned shares
 * sum to {@code amountCents}.
 */
@Component
public class SplitCalculator {

    public static final int BPS_TOTAL = 10_000;

    public List<SplitShare> equal(long amountCents, List<Long> participantUserIds) {
        requirePositiveAmount(amountCents);
        List<Long> participants = normalizeParticipants(participantUserIds);
        int n = participants.size();
        long base = amountCents / n;
        long remainder = amountCents % n;

        List<SplitShare> shares = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            long share = base + (i < remainder ? 1 : 0);
            shares.add(new SplitShare(participants.get(i), share, null));
        }
        assertSumsTo(amountCents, shares);
        return shares;
    }

    public List<SplitShare> exact(long amountCents, Map<Long, Long> amountsByUser) {
        requirePositiveAmount(amountCents);
        if (amountsByUser == null || amountsByUser.isEmpty()) {
            throw new BadRequestException("EXACT splits require at least one participant");
        }
        List<Long> participants = normalizeParticipants(new ArrayList<>(amountsByUser.keySet()));
        long sum = 0L;
        List<SplitShare> shares = new ArrayList<>(participants.size());
        for (Long userId : participants) {
            Long share = amountsByUser.get(userId);
            if (share == null) {
                throw new BadRequestException("Missing exact amount for user " + userId);
            }
            if (share < 0) {
                throw new BadRequestException("Split amounts cannot be negative");
            }
            sum += share;
            shares.add(new SplitShare(userId, share, null));
        }
        if (sum != amountCents) {
            throw new BadRequestException(
                    "EXACT split amounts must sum to " + amountCents + " cents but summed to " + sum);
        }
        return shares;
    }

    public List<SplitShare> percentage(long amountCents, Map<Long, BigDecimal> percentagesByUser) {
        requirePositiveAmount(amountCents);
        if (percentagesByUser == null || percentagesByUser.isEmpty()) {
            throw new BadRequestException("PERCENTAGE splits require at least one participant");
        }

        List<Long> participants = normalizeParticipants(new ArrayList<>(percentagesByUser.keySet()));
        Map<Long, Integer> bpsByUser = new LinkedHashMap<>();
        int bpsSum = 0;
        for (Long userId : participants) {
            int bps = toBasisPoints(percentagesByUser.get(userId), userId);
            bpsByUser.put(userId, bps);
            bpsSum += bps;
        }
        if (bpsSum != BPS_TOTAL) {
            throw new BadRequestException(
                    "PERCENTAGE splits must sum to 100.00% (10000 basis points) but summed to " + bpsSum);
        }

        record Candidate(Long userId, long floorCents, long remainder, int bps) {
        }

        List<Candidate> candidates = new ArrayList<>();
        long allocated = 0L;
        for (Long userId : participants) {
            int bps = bpsByUser.get(userId);
            long product = Math.multiplyExact(amountCents, (long) bps);
            long floor = product / BPS_TOTAL;
            long remainder = product % BPS_TOTAL;
            allocated += floor;
            candidates.add(new Candidate(userId, floor, remainder, bps));
        }

        long leftover = amountCents - allocated;
        candidates.sort(Comparator
                .comparingLong(Candidate::remainder).reversed()
                .thenComparing(Candidate::userId));

        Map<Long, Long> centsByUser = new LinkedHashMap<>();
        for (Candidate candidate : candidates) {
            centsByUser.put(candidate.userId(), candidate.floorCents());
        }
        for (int i = 0; i < leftover; i++) {
            Long userId = candidates.get(i).userId();
            centsByUser.put(userId, centsByUser.get(userId) + 1);
        }

        List<SplitShare> shares = new ArrayList<>(participants.size());
        for (Long userId : participants) {
            shares.add(new SplitShare(userId, centsByUser.get(userId), bpsByUser.get(userId)));
        }
        assertSumsTo(amountCents, shares);
        return shares;
    }

    public int toBasisPoints(BigDecimal percentage, Long userId) {
        if (percentage == null) {
            throw new BadRequestException("Missing percentage for user " + userId);
        }
        if (percentage.compareTo(BigDecimal.ZERO) < 0 || percentage.compareTo(new BigDecimal("100.00")) > 0) {
            throw new BadRequestException("Percentage for user " + userId + " must be between 0.00 and 100.00");
        }
        try {
            BigDecimal scaled = percentage.setScale(2, RoundingMode.UNNECESSARY);
            return scaled.movePointRight(2).intValueExact();
        } catch (ArithmeticException ex) {
            throw new BadRequestException(
                    "Percentage for user " + userId + " must have at most 2 decimal places");
        }
    }

    private void requirePositiveAmount(long amountCents) {
        if (amountCents <= 0) {
            throw new BadRequestException("amountCents must be greater than zero");
        }
    }

    private List<Long> normalizeParticipants(List<Long> participantUserIds) {
        if (participantUserIds == null || participantUserIds.isEmpty()) {
            throw new BadRequestException("At least one split participant is required");
        }
        Set<Long> unique = new HashSet<>();
        for (Long userId : participantUserIds) {
            if (userId == null) {
                throw new BadRequestException("Participant userId cannot be null");
            }
            if (!unique.add(userId)) {
                throw new BadRequestException("Duplicate participant userId " + userId);
            }
        }
        return unique.stream().sorted().toList();
    }

    private void assertSumsTo(long amountCents, List<SplitShare> shares) {
        long sum = shares.stream().mapToLong(SplitShare::amountCents).sum();
        if (sum != amountCents) {
            throw new IllegalStateException("Split invariant violated: shares summed to " + sum);
        }
    }
}

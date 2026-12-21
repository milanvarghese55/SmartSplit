package com.smartsplit.service;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BalanceServiceMathTest {

    @Test
    void netsAlwaysSumToZeroForAClosedLedger() {
        Map<Long, Long> nets = new LinkedHashMap<>();
        nets.put(1L, 0L);
        nets.put(2L, 0L);
        nets.put(3L, 0L);

        // Alice paid 1000, split equally 334/333/333
        nets.merge(1L, 1000L, Long::sum);
        nets.merge(1L, -334L, Long::sum);
        nets.merge(2L, -333L, Long::sum);
        nets.merge(3L, -333L, Long::sum);

        // Bob paid 300, split equally 100 each
        nets.merge(2L, 300L, Long::sum);
        nets.merge(1L, -100L, Long::sum);
        nets.merge(2L, -100L, Long::sum);
        nets.merge(3L, -100L, Long::sum);

        assertEquals(0L, nets.values().stream().mapToLong(Long::longValue).sum());
        assertEquals(566L, nets.get(1L));
        assertEquals(-133L, nets.get(2L));
        assertEquals(-433L, nets.get(3L));
    }
}

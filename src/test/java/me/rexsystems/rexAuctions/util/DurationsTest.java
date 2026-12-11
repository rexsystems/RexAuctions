package me.rexsystems.rexAuctions.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DurationsTest {

    @Test
    void parsesUnits() {
        assertEquals(172800L, Durations.parseSeconds("48h", 0));
        assertEquals(216000L, Durations.parseSeconds("2d 12h", 0));
        assertEquals(5400L, Durations.parseSeconds("90m", 0));
        assertEquals(30L, Durations.parseSeconds("30", 0));
    }

    @Test
    void fallsBackOnNonsense() {
        assertEquals(7L, Durations.parseSeconds("soon", 7L));
        assertEquals(7L, Durations.parseSeconds("", 7L));
    }

    @Test
    void formatsTwoLargestUnits() {
        assertEquals("1d 4h", Durations.format(100800L));
        assertEquals("2h", Durations.format(7200L));
        assertEquals("12m 5s", Durations.format(725L));
        assertEquals("0s", Durations.format(0L));
    }
}

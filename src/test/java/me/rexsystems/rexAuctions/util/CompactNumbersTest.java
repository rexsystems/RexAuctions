package me.rexsystems.rexAuctions.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CompactNumbersTest {

    @Test
    void parsesPlainNumbers() {
        assertEquals(0, new BigDecimal("2500").compareTo(CompactNumbers.parse("2500")));
        assertEquals(0, new BigDecimal("12.5").compareTo(CompactNumbers.parse("12.5")));
        assertEquals(0, new BigDecimal("1000000").compareTo(CompactNumbers.parse("1,000,000")));
    }

    @Test
    void parsesSuffixes() {
        assertEquals(0, new BigDecimal("2500").compareTo(CompactNumbers.parse("2.5k")));
        assertEquals(0, new BigDecimal("1000000").compareTo(CompactNumbers.parse("1M")));
        assertEquals(0, new BigDecimal("3000000000").compareTo(CompactNumbers.parse("3b")));
    }

    @Test
    void rejectsText() {
        assertNull(CompactNumbers.parse("abc"));
        assertNull(CompactNumbers.parse(""));
        assertNull(CompactNumbers.parse("k"));
    }

    @Test
    void formatsShortAndFull() {
        assertEquals("1.5K", CompactNumbers.format(new BigDecimal("1500"), "short"));
        assertEquals("2M", CompactNumbers.format(new BigDecimal("2000000"), "short"));
        assertEquals("1500", CompactNumbers.format(new BigDecimal("1500"), "full"));
    }
}

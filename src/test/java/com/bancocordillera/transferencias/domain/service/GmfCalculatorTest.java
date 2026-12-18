package com.bancocordillera.transferencias.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GmfCalculatorTest {

    private final GmfCalculator calculator = new GmfCalculator();

    @Test
    void shouldCalculateForNonExemptAccount() {
        long gmf = calculator.calcular(1_000_000L, false, 0L);
        assertEquals(4_000L, gmf);
    }

    @Test
    void shouldReturnZeroForExemptWhenLimitNotExceeded() {
        long gmf = calculator.calcular(1_000_000L, true, 10_000_000L);
        assertEquals(0L, gmf);
    }

    @Test
    void shouldReturnZeroWhenLimitExactlyReached() {
        long gmf = calculator.calcular(500_000L, true, 17_000_000L);
        assertEquals(0L, gmf);
    }

    @Test
    void shouldCalculateWhenPartiallyExceeded() {
        long gmf = calculator.calcular(1_000_000L, true, 17_000_000L);
        assertEquals(2_000L, gmf);
    }

    @Test
    void shouldCalculateWhenLimitFullyExceeded() {
        long gmf = calculator.calcular(1_000_000L, true, 20_000_000L);
        assertEquals(4_000L, gmf);
    }

    @Test
    void shouldRoundHalfUp() {
        long gmf = calculator.calcular(125L, false, 0L);
        assertEquals(1L, gmf);
    }
}

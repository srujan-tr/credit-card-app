package com.zbank.creditcheck.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class CreditScoreCalculatorTest {

    private final CreditScoreCalculator calculator = new CreditScoreCalculator();

    @Test
    void returnsExternalBureauScoreVerbatimWhenAvailable() {
        var result = calculator.evaluate(
                Optional.of(725),
                new CreditScoreCalculator.ApplicantProfile(BigDecimal.valueOf(30_000), 0));

        assertThat(result.score()).isEqualTo(725);
        assertThat(result.source()).isEqualTo("EXTERNAL_BUREAU");
    }

    @Test
    void calculates300WhenCustomerAlreadyHoldsTwoOrMoreCards() {
        var result = calculator.evaluate(
                Optional.empty(),
                new CreditScoreCalculator.ApplicantProfile(BigDecimal.valueOf(350_000), 2));

        assertThat(result.score()).isEqualTo(300);
        assertThat(result.source()).isEqualTo("CALCULATED");
    }

    @Test
    void calculates500WhenSalaryAbove200000AndFewerThanTwoCards() {
        var result = calculator.evaluate(
                Optional.empty(),
                new CreditScoreCalculator.ApplicantProfile(BigDecimal.valueOf(250_000), 1));

        assertThat(result.score()).isEqualTo(500);
        assertThat(result.source()).isEqualTo("CALCULATED");
    }

    @Test
    void calculates150WhenSalaryBetween50000And200000() {
        var result = calculator.evaluate(
                Optional.empty(),
                new CreditScoreCalculator.ApplicantProfile(BigDecimal.valueOf(75_000), 1));

        assertThat(result.score()).isEqualTo(150);
        assertThat(result.source()).isEqualTo("CALCULATED");
    }

    @Test
    void calculates50WhenSalaryBelowOrEqual50000() {
        var result = calculator.evaluate(
                Optional.empty(),
                new CreditScoreCalculator.ApplicantProfile(BigDecimal.valueOf(45_000), 0));

        assertThat(result.score()).isEqualTo(50);
        assertThat(result.source()).isEqualTo("CALCULATED");
    }
}

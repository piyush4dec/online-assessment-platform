package com.chalknboard.result.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ScoreTest {

    @Test
    void computesThePercentageRoundedToTwoDecimals() {
        Score score = Score.compute(new BigDecimal("1"), new BigDecimal("3"));

        assertThat(score.percentage()).isEqualByComparingTo("33.33");
    }

    @Test
    void fullMarksIsOneHundredPercent() {
        Score score = Score.compute(new BigDecimal("10"), new BigDecimal("10"));

        assertThat(score.percentage()).isEqualByComparingTo("100.00");
    }

    @Test
    void aZeroMaximumDoesNotDivideByZero() {
        Score score = Score.compute(new BigDecimal("0"), BigDecimal.ZERO);

        assertThat(score.percentage()).isEqualByComparingTo("0");
    }

    @Test
    void nullInputsAreTreatedAsZero() {
        Score score = Score.compute(null, null);

        assertThat(score.total()).isEqualByComparingTo("0");
        assertThat(score.maxPossible()).isEqualByComparingTo("0");
        assertThat(score.percentage()).isEqualByComparingTo("0");
    }
}

package com.kechang.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GradeServiceTest {

    @Test
    void normalizedExamScoreIsCappedAtHundred() {
        // 30 分试卷即使异常地记录为 100 分，也必须折算为 100 而不是 333.3
        assertThat(GradeService.toScoreOutOf100(100.0, 30.0)).isEqualTo(100.0);
        assertThat(GradeService.toScoreOutOf100(30.0, 30.0)).isEqualTo(100.0);
        assertThat(GradeService.toScoreOutOf100(15.0, 30.0)).isEqualTo(50.0);
    }

    @Test
    void normalizedScoreNeverNegativeAndFallsBackForInvalidFullScore() {
        assertThat(GradeService.toScoreOutOf100(-5.0, 100.0)).isEqualTo(0.0);
        assertThat(GradeService.toScoreOutOf100(80.0, 0.0)).isEqualTo(80.0);
    }

    @Test
    void totalScoreIsClampedIntoZeroToHundred() {
        assertThat(GradeService.calculateTotal(120.0, 120.0)).isEqualTo(100.0);
        assertThat(GradeService.calculateTotal(-10.0, null)).isEqualTo(0.0);
        assertThat(GradeService.calculateTotal(80.0, 90.0)).isEqualTo(84.0);
        assertThat(GradeService.calculateTotal(null, null)).isNull();
    }
}

package com.kechang.service;

import com.kechang.dto.CodeRunResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CodeExecutionServiceTest {

    private CodeRunResult.CaseResult caseResult(String status) {
        return CodeRunResult.CaseResult.builder().passed("AC".equals(status)).status(status).build();
    }

    @Test
    void compilerWarningOnlyIsNotTreatedAsCompileError() {
        CodeExecutionService.CompileOutcome outcome =
                CodeExecutionService.buildCompileOutcome(0, true, "main.c:5: warning: unused variable");
        assertThat(outcome.failed()).isFalse();
        assertThat(outcome.message()).isNull();
        assertThat(outcome.warning()).contains("warning: unused variable");
    }

    @Test
    void nonZeroExitOrMissingProgramIsCompileError() {
        CodeExecutionService.CompileOutcome error =
                CodeExecutionService.buildCompileOutcome(1, false, "main.c:3: error: expected ';'");
        assertThat(error.failed()).isTrue();
        assertThat(error.message()).contains("expected ';'");
        assertThat(error.warning()).isNull();

        CodeExecutionService.CompileOutcome missingProgram =
                CodeExecutionService.buildCompileOutcome(0, false, "");
        assertThat(missingProgram.failed()).isTrue();
        assertThat(missingProgram.message()).contains("编译失败");
    }

    @Test
    void cleanCompileHasNoWarning() {
        CodeExecutionService.CompileOutcome outcome = CodeExecutionService.buildCompileOutcome(0, true, "  ");
        assertThat(outcome.failed()).isFalse();
        assertThat(outcome.warning()).isNull();
    }

    @Test
    void aggregateStatusPrefersTleThenReThenWa() {
        assertThat(CodeExecutionService.aggregateStatus(
                List.of(caseResult("AC"), caseResult("AC")), 2, 2)).isEqualTo("AC");
        assertThat(CodeExecutionService.aggregateStatus(
                List.of(caseResult("AC"), caseResult("WA")), 1, 2)).isEqualTo("WA");
        assertThat(CodeExecutionService.aggregateStatus(
                List.of(caseResult("RE"), caseResult("TLE")), 0, 2)).isEqualTo("TLE");
        assertThat(CodeExecutionService.aggregateStatus(
                List.of(caseResult("WA"), caseResult("RE")), 0, 2)).isEqualTo("RE");
    }
}

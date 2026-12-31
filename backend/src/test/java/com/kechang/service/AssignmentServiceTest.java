package com.kechang.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AssignmentServiceTest {

    @Test
    void blankHtmlIsNotMeaningfulContent() {
        assertThat(AssignmentService.hasMeaningfulContent(null)).isFalse();
        assertThat(AssignmentService.hasMeaningfulContent("   \n\t")).isFalse();
        assertThat(AssignmentService.hasMeaningfulContent("<p><br></p>")).isFalse();
        assertThat(AssignmentService.hasMeaningfulContent("<p>&nbsp; </p>")).isFalse();
    }

    @Test
    void realTextOrRichTextIsMeaningfulContent() {
        assertThat(AssignmentService.hasMeaningfulContent("实验报告")).isTrue();
        assertThat(AssignmentService.hasMeaningfulContent("<p>实验报告</p>")).isTrue();
        assertThat(AssignmentService.hasMeaningfulContent("a < b && b > c")).isTrue();
    }
}

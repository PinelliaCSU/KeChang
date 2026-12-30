package com.kechang.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Data
public class ExamSubmitDTO {

    private List<AnswerItem> answers;
    private Integer cheatCount;

    @Data
    public static class AnswerItem {

        @NotNull(message = "题目ID不能为空")
        private Long questionId;
        private Object answer;
    }
}

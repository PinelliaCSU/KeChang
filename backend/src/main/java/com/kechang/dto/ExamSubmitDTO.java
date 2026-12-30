package com.kechang.dto;

import lombok.Data;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;

import java.util.List;

@Data
public class ExamSubmitDTO {

    private List<AnswerItem> answers;
    @Min(value = 0, message = "切屏次数不能小于0")
    @Max(value = 1000, message = "切屏次数异常")
    private Integer cheatCount;

    @Data
    public static class AnswerItem {

        @NotNull(message = "题目ID不能为空")
        private Long questionId;
        private Object answer;
    }
}

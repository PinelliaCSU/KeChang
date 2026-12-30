package com.kechang.dto;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import java.util.List;

/**
 * 手动组卷 DTO
 */
@Data
public class PaperCreateDTO {

    @NotBlank(message = "试卷名称不能为空")
    private String paperName;

    @NotNull(message = "课程不能为空")
    private Long courseId;
    @DecimalMin(value = "0.01", message = "试卷总分必须大于0")
    @DecimalMax(value = "100", message = "试卷总分不能超过100")
    private Double totalScore;
    @Positive(message = "考试时长必须大于0")
    private Integer duration;
    @DecimalMin(value = "0", message = "及格分不能小于0")
    private Double passScore;

    @NotEmpty(message = "试卷至少需要一道题")
    private List<PaperQuestionItem> questions;

    @Data
    public static class PaperQuestionItem {

        @NotNull(message = "题目不能为空")
        private Long questionId;
        @NotNull(message = "题目分值不能为空")
        @DecimalMin(value = "0", message = "题目分值不能小于0")
        @DecimalMax(value = "100", message = "题目分值不能超过100")
        private Double questionScore;
        private Integer sortOrder;
    }
}

package com.kechang.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Data
public class CourseKnowledgeAskDTO {

    @NotNull(message = "课程ID不能为空")
    private Long courseId;

    @NotBlank(message = "问题不能为空")
    private String question;

    @Min(value = 1, message = "检索数量至少为1")
    @Max(value = 10, message = "检索数量最多为10")
    private Integer topK;
}
